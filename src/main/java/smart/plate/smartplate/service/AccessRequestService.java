package smart.plate.smartplate.service;

import smart.plate.smartplate.dto.AccessDtos;
import smart.plate.smartplate.entity.AccessGrant;
import smart.plate.smartplate.entity.AccessRequest;
import smart.plate.smartplate.entity.Plate;
import smart.plate.smartplate.entity.Role;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.enums.AccessRequestStatus;
import smart.plate.smartplate.enums.PlateStatus;
import smart.plate.smartplate.repository.AccessGrantRepository;
import smart.plate.smartplate.repository.AccessRequestRepository;
import smart.plate.smartplate.repository.PlateRepository;
import smart.plate.smartplate.repository.TrackingDeviceRepository;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.util.AccessPolicy;
import smart.plate.smartplate.util.GrantRules;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Demandes d'accès à la géolocalisation : motif et durée obligatoires, décision d'un administrateur
 * (jamais le demandeur lui-même), autorisation limitée dans le temps et révocable.
 */
@Service
@RequiredArgsConstructor
public class AccessRequestService {

    private final AccessRequestRepository requestRepository;
    private final AccessGrantRepository grantRepository;
    private final PlateRepository plateRepository;
    private final TrackingDeviceRepository deviceRepository;
    private final UserRepository userRepository;
    private final AuditService audit;

    @Value("${smartplate.tracking.max-grant-hours:72}")
    private int maxHours;

    // ------------------------------------------------------------------ agent

    @Transactional
    public AccessDtos.RequestResponse create(String requesterEmail, AccessDtos.CreateRequest req) {
        UserAccount requester = userByEmail(requesterEmail);
        if (AccessPolicy.hasDirectTrackingAccess(requester.getRoles().stream().map(Role::getName).toList())) {
            throw conflict("Votre rôle donne déjà accès à la géolocalisation : aucune demande n'est nécessaire");
        }

        List<Plate> plates = plateRepository.findByPlateNumberIgnoreCaseOrderByIssuedAtDesc(req.plateNumber().trim());
        Plate plate = plates.stream().filter(p -> p.getStatus() == PlateStatus.ACTIVE).findFirst()
                .or(() -> plates.stream().findFirst())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plaque inconnue"));
        Vehicle vehicle = plate.getVehicle();

        if (!deviceRepository.existsByVehicle_IdAndActiveTrue(vehicle.getId())) {
            throw conflict("Ce véhicule n'est pas équipé d'un dispositif de géolocalisation");
        }
        if (requestRepository.existsByRequesterIdAndVehicle_IdAndStatus(requester.getId(), vehicle.getId(),
                AccessRequestStatus.PENDING)) {
            throw conflict("Une demande est déjà en attente pour ce véhicule");
        }
        if (!grantRepository.findActive(requester.getId(), vehicle.getId(), Instant.now()).isEmpty()) {
            throw conflict("Vous avez déjà une autorisation active pour ce véhicule");
        }

        AccessRequest r = new AccessRequest();
        r.setRequesterId(requester.getId());
        r.setVehicle(vehicle);
        r.setPurpose(req.purpose().trim());
        r.setRequestedMinutes(GrantRules.clampMinutes(req.durationMinutes(), maxHours));
        requestRepository.save(r);

        audit.record(requester.getId(), "ACCESS_REQUESTED", "VEHICLE", vehicle.getId().toString(), "SUCCESS",
                "minutes=" + r.getRequestedMinutes());
        return responses(List.of(r)).get(0);
    }

    @Transactional(readOnly = true)
    public List<AccessDtos.RequestResponse> mine(String requesterEmail) {
        return responses(requestRepository.findByRequesterIdOrderByCreatedAtDesc(userByEmail(requesterEmail).getId()));
    }

    @Transactional
    public AccessDtos.RequestResponse cancel(String requesterEmail, UUID id) {
        UserAccount requester = userByEmail(requesterEmail);
        AccessRequest r = requestRepository.findById(id).orElseThrow(this::notFound);
        if (!r.getRequesterId().equals(requester.getId())) {
            throw notFound();
        }
        if (r.getStatus() != AccessRequestStatus.PENDING) {
            throw conflict("Seule une demande en attente peut être annulée");
        }
        r.setStatus(AccessRequestStatus.CANCELLED);
        r.setDecidedAt(Instant.now());
        audit.record(requester.getId(), "ACCESS_REQUEST_CANCELLED", "ACCESS_REQUEST", id.toString(), "SUCCESS", null);
        return responses(List.of(r)).get(0);
    }

    /** Autorisations de l'agent encore en cours (non révoquées, non expirées). */
    @Transactional(readOnly = true)
    public List<AccessDtos.GrantResponse> myGrants(String requesterEmail) {
        UserAccount user = userByEmail(requesterEmail);
        return grantResponses(grantRepository.findCurrentOf(user.getId(), Instant.now()));
    }

    // ------------------------------------------------------------------ administrateur

    @Transactional(readOnly = true)
    public List<AccessDtos.RequestResponse> list(AccessRequestStatus status) {
        return responses(status == null ? requestRepository.findTop200ByOrderByCreatedAtDesc()
                : requestRepository.findByStatusOrderByCreatedAtAsc(status));
    }

    @Transactional
    public AccessDtos.RequestResponse approve(String adminEmail, UUID id, AccessDtos.DecisionRequest decision) {
        UserAccount admin = userByEmail(adminEmail);
        AccessRequest r = pending(id);
        if (r.getRequesterId().equals(admin.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Vous ne pouvez pas approuver votre propre demande");
        }

        int minutes = GrantRules.clampMinutes(
                decision != null && decision.durationMinutes() != null ? decision.durationMinutes() : r.getRequestedMinutes(),
                maxHours);
        Instant now = Instant.now();

        AccessGrant g = new AccessGrant();
        g.setRequestId(r.getId());
        g.setVehicle(r.getVehicle());
        g.setGranteeId(r.getRequesterId());
        g.setValidFrom(now);
        g.setValidUntil(now.plus(minutes, ChronoUnit.MINUTES));
        grantRepository.save(g);

        r.setStatus(AccessRequestStatus.APPROVED);
        r.setDecidedBy(admin.getId());
        r.setDecidedAt(now);
        r.setDecisionNote(decision == null ? null : decision.note());
        audit.record(admin.getId(), "ACCESS_APPROVED", "ACCESS_REQUEST", id.toString(), "SUCCESS", "minutes=" + minutes);
        return responses(List.of(r)).get(0);
    }

    @Transactional
    public AccessDtos.RequestResponse reject(String adminEmail, UUID id, String note) {
        UserAccount admin = userByEmail(adminEmail);
        AccessRequest r = pending(id);
        r.setStatus(AccessRequestStatus.REJECTED);
        r.setDecidedBy(admin.getId());
        r.setDecidedAt(Instant.now());
        r.setDecisionNote(note);
        audit.record(admin.getId(), "ACCESS_REJECTED", "ACCESS_REQUEST", id.toString(), "SUCCESS", note);
        return responses(List.of(r)).get(0);
    }

    @Transactional(readOnly = true)
    public List<AccessDtos.GrantResponse> listGrants() {
        return grantResponses(grantRepository.findRecent(PageRequest.of(0, 200)));
    }

    @Transactional
    public AccessDtos.GrantResponse revoke(String adminEmail, UUID grantId, String reason) {
        UserAccount admin = userByEmail(adminEmail);
        AccessGrant g = grantRepository.findById(grantId).orElseThrow(this::notFound);
        if (g.getRevokedAt() != null) {
            throw conflict("Autorisation déjà révoquée");
        }
        g.setRevokedAt(Instant.now());
        g.setRevokedBy(admin.getId());
        g.setRevokeReason(reason);
        audit.record(admin.getId(), "ACCESS_REVOKED", "ACCESS_GRANT", grantId.toString(), "SUCCESS", reason);
        return grantResponses(List.of(g)).get(0);
    }

    // ------------------------------------------------------------------ interne

    private AccessRequest pending(UUID id) {
        AccessRequest r = requestRepository.findById(id).orElseThrow(this::notFound);
        if (r.getStatus() != AccessRequestStatus.PENDING) {
            throw conflict("Cette demande a déjà été traitée");
        }
        return r;
    }

    private List<AccessDtos.RequestResponse> responses(List<AccessRequest> requests) {
        if (requests.isEmpty()) {
            return List.of();
        }
        Set<UUID> userIds = requests.stream().flatMap(r -> java.util.stream.Stream.of(r.getRequesterId(), r.getDecidedBy()))
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> names = names(userIds);
        Map<UUID, String> plates = plates(requests.stream().map(r -> r.getVehicle().getId()).collect(Collectors.toSet()));
        Map<UUID, AccessGrant> grants = grantRepository
                .findByRequestIdIn(requests.stream().map(AccessRequest::getId).toList()).stream()
                .collect(Collectors.toMap(AccessGrant::getRequestId, g -> g));

        return requests.stream().map(r -> {
            Vehicle v = r.getVehicle();
            AccessGrant g = grants.get(r.getId());
            return new AccessDtos.RequestResponse(r.getId(), v.getId(), plates.get(v.getId()),
                    v.getBrand() + " " + v.getModel(), names.getOrDefault(r.getRequesterId(), "—"), r.getPurpose(),
                    r.getRequestedMinutes(), r.getStatus(), r.getDecisionNote(),
                    r.getDecidedBy() == null ? null : names.get(r.getDecidedBy()), r.getCreatedAt(), r.getDecidedAt(),
                    g == null ? null : g.getValidUntil());
        }).toList();
    }

    private List<AccessDtos.GrantResponse> grantResponses(List<AccessGrant> grants) {
        if (grants.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> names = names(grants.stream().map(AccessGrant::getGranteeId).collect(Collectors.toSet()));
        Map<UUID, String> plates = plates(grants.stream().map(g -> g.getVehicle().getId()).collect(Collectors.toSet()));
        Instant now = Instant.now();
        return grants.stream().map(g -> {
            Vehicle v = g.getVehicle();
            return new AccessDtos.GrantResponse(g.getId(), v.getId(), plates.get(v.getId()),
                    v.getBrand() + " " + v.getModel(), names.getOrDefault(g.getGranteeId(), "—"), g.getValidFrom(),
                    g.getValidUntil(), g.getRevokedAt(), g.getRevokeReason(),
                    GrantRules.isActive(g.getValidFrom(), g.getValidUntil(), g.getRevokedAt(), now));
        }).toList();
    }

    private Map<UUID, String> names(Collection<UUID> ids) {
        Map<UUID, String> map = new HashMap<>();
        userRepository.findAllById(ids).forEach(u -> map.put(u.getId(), u.getFullName()));
        return map;
    }

    private Map<UUID, String> plates(Collection<UUID> vehicleIds) {
        Map<UUID, String> map = new HashMap<>();
        for (Plate p : plateRepository.findByVehicle_IdInAndStatus(vehicleIds, PlateStatus.ACTIVE)) {
            map.put(p.getVehicle().getId(), p.getPlateNumber());
        }
        return map;
    }

    private UserAccount userByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ressource introuvable");
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
