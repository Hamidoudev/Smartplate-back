package smart.plate.smartplate.service;

import static smart.plate.smartplate.enums.ActorRole.ADMIN_AGENT;
import static smart.plate.smartplate.enums.ActorRole.OWNER;
import static smart.plate.smartplate.enums.ActorRole.SYSTEM;
import static smart.plate.smartplate.enums.RegistrationEvent.*;
import static smart.plate.smartplate.enums.RegistrationStatus.*;

import java.time.Instant;
import java.time.Year;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.AiDtos;
import smart.plate.smartplate.dto.RegistrationDtos;
import smart.plate.smartplate.entity.Registration;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.enums.ActorRole;
import smart.plate.smartplate.enums.PrevalidationResult;
import smart.plate.smartplate.enums.RegistrationChannel;
import smart.plate.smartplate.enums.RegistrationEvent;
import smart.plate.smartplate.enums.RegistrationStatus;
import smart.plate.smartplate.enums.RegistrationType;
import smart.plate.smartplate.enums.VehicleStatus;
import smart.plate.smartplate.repository.RegistrationRepository;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.repository.VehicleRepository;
import smart.plate.smartplate.workflow.RegistrationWorkflow;

/**
 * Règles métier des dossiers. Chaque changement de statut passe par RegistrationWorkflow,
 * qui est la seule source de vérité sur les transitions autorisées.
 */
@Service
@RequiredArgsConstructor
public class RegistrationService {

    /** Un véhicule ne peut avoir qu'un dossier en cours : ceux-ci sont "clos". */
    private static final Set<RegistrationStatus> CLOSED = EnumSet.of(CANCELLED, REJECTED, APPROVED);

    private final RegistrationRepository registrationRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final PlateService plateService;
    private final AuditService audit;

    @Value("${smartplate.registration.number-prefix:ML}")
    private String numberPrefix;

    // ------------------------------------------------------------------ création

    /** Dépôt en ligne par le propriétaire. */
    @Transactional
    public RegistrationDtos.Response createAsOwner(String ownerEmail, UUID vehicleId, RegistrationType type) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId).orElseThrow(this::notFound);
        assertOwnedBy(vehicle, ownerEmail);
        return create(vehicle, type, RegistrationChannel.ONLINE, userByEmail(ownerEmail).getId());
    }

    /** Dossier créé par un agent au guichet, pour n'importe quel propriétaire. */
    @Transactional
    public RegistrationDtos.Response createAtCounter(String agentEmail, UUID vehicleId, RegistrationType type) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId).orElseThrow(this::notFound);
        return create(vehicle, type, RegistrationChannel.COUNTER, userByEmail(agentEmail).getId());
    }

    private RegistrationDtos.Response create(Vehicle vehicle, RegistrationType requested,
                                             RegistrationChannel channel, UUID actorId) {
        RegistrationType type = requested == null ? RegistrationType.FIRST_REGISTRATION : requested;
        boolean registered = vehicle.getStatus() == VehicleStatus.REGISTERED;

        if (type == RegistrationType.FIRST_REGISTRATION && registered) {
            throw conflict("Ce véhicule est déjà immatriculé");
        }
        if (type != RegistrationType.FIRST_REGISTRATION && !registered) {
            throw conflict("Ce type de démarche exige un véhicule déjà immatriculé");
        }
        if (registrationRepository.existsByVehicle_IdAndStatusNotIn(vehicle.getId(), CLOSED)) {
            throw conflict("Ce véhicule a déjà un dossier en cours");
        }

        Registration r = new Registration();
        r.setVehicle(vehicle);
        r.setType(type);
        r.setChannel(channel);
        r.setCreatedBy(actorId);
        r.setStatus(DRAFT);
        registrationRepository.save(r);

        audit.record(actorId, "REGISTRATION_CREATED", "REGISTRATION", r.getId().toString(), "SUCCESS",
                "channel=" + channel + " type=" + type);
        return toResponse(r);
    }

    // ------------------------------------------------------------------ lecture propriétaire

    @Transactional(readOnly = true)
    public List<RegistrationDtos.Response> listMine(String ownerEmail) {
        return registrationRepository.findByVehicle_Owner_User_EmailIgnoreCaseOrderByCreatedAtDesc(ownerEmail)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public RegistrationDtos.Response getMine(UUID id, String ownerEmail) {
        return toResponse(loadOwned(id, ownerEmail));
    }

    // ------------------------------------------------------------------ soumission / annulation

    @Transactional
    public RegistrationDtos.Response submitAsOwner(UUID id, String ownerEmail) {
        Registration r = loadOwned(id, ownerEmail);
        return doSubmit(r, OWNER, userByEmail(ownerEmail).getId());
    }

    @Transactional
    public RegistrationDtos.Response submitAsAgent(UUID id, String agentEmail) {
        Registration r = registrationRepository.findById(id).orElseThrow(this::notFound);
        return doSubmit(r, ADMIN_AGENT, userByEmail(agentEmail).getId());
    }

    private RegistrationDtos.Response doSubmit(Registration r, ActorRole role, UUID actorId) {
        r.setStatus(RegistrationWorkflow.next(r.getStatus(), SUBMIT, role));
        r.setSubmittedAt(Instant.now());
        r.setPrevalidationResult(null);
        r.setDecisionReason(null);
        audit.record(actorId, "REGISTRATION_SUBMITTED", "REGISTRATION", r.getId().toString(), "SUCCESS",
                "by=" + role);
        return toResponse(r);
    }

    @Transactional
    public RegistrationDtos.Response cancelAsOwner(UUID id, String ownerEmail) {
        Registration r = loadOwned(id, ownerEmail);
        return doCancel(r, OWNER, userByEmail(ownerEmail).getId());
    }

    @Transactional
    public RegistrationDtos.Response cancelAsAgent(UUID id, String agentEmail) {
        Registration r = registrationRepository.findById(id).orElseThrow(this::notFound);
        return doCancel(r, ADMIN_AGENT, userByEmail(agentEmail).getId());
    }

    private RegistrationDtos.Response doCancel(Registration r, ActorRole role, UUID actorId) {
        r.setStatus(RegistrationWorkflow.next(r.getStatus(), CANCEL, role));
        audit.record(actorId, "REGISTRATION_CANCELLED", "REGISTRATION", r.getId().toString(), "SUCCESS",
                "by=" + role);
        return toResponse(r);
    }

    // ------------------------------------------------------------------ système / IA

    @Transactional
    public RegistrationDtos.Response applySystemEvent(UUID id, RegistrationEvent event, PrevalidationResult result) {
        Registration r = registrationRepository.findById(id).orElseThrow(this::notFound);
        r.setStatus(RegistrationWorkflow.next(r.getStatus(), event, SYSTEM));
        if (result != null) {
            r.setPrevalidationResult(result);
        }
        audit.record(null, "REGISTRATION_" + event.name(), "REGISTRATION", r.getId().toString(), "SUCCESS",
                result == null ? null : "prevalidation=" + result);
        return toResponse(r);
    }

    /** Données du dossier envoyées au service IA (sans les documents, ajoutés par l'orchestrateur). */
    @Transactional(readOnly = true)
    public AiDtos.AnalysisMetadata analysisMetadata(UUID id, List<AiDtos.DocumentMeta> documents) {
        Registration r = registrationRepository.findById(id).orElseThrow(this::notFound);
        Vehicle v = r.getVehicle();
        return new AiDtos.AnalysisMetadata(r.getId(), r.getType().name(), v.getVin(), v.getBrand(), v.getModel(),
                v.getManufactureYear(), v.getCategory(), v.getOwner().fullName(), documents);
    }

    // ------------------------------------------------------------------ agent administratif

    @Transactional(readOnly = true)
    public List<RegistrationDtos.Response> listAll() {
        return registrationRepository.findTop200ByOrderByCreatedAtDesc()
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<RegistrationDtos.Response> listByStatus(RegistrationStatus status) {
        return registrationRepository.findByStatusOrderByCreatedAtAsc(status)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public RegistrationDtos.Response getForAgent(UUID id) {
        return toResponse(registrationRepository.findById(id).orElseThrow(this::notFound));
    }

    @Transactional
    public RegistrationDtos.Response approve(UUID id, String agentEmail) {
        return decide(id, agentEmail, APPROVE, null);
    }

    @Transactional
    public RegistrationDtos.Response reject(UUID id, String agentEmail, String reason) {
        return decide(id, agentEmail, REJECT, reason);
    }

    @Transactional
    public RegistrationDtos.Response requestCorrection(UUID id, String agentEmail, String reason) {
        return decide(id, agentEmail, REQUEST_CORRECTION, reason);
    }

    private RegistrationDtos.Response decide(UUID id, String agentEmail, RegistrationEvent event, String reason) {
        UserAccount agent = userByEmail(agentEmail);
        Registration r = registrationRepository.findById(id).orElseThrow(this::notFound);

        r.setStatus(RegistrationWorkflow.next(r.getStatus(), event, ADMIN_AGENT));
        r.setDecidedBy(agent.getId());
        r.setDecisionReason(reason);

        if (event == APPROVE || event == REJECT) {
            r.setDecidedAt(Instant.now());
        }
        if (event == APPROVE) {
            if (r.getType() == RegistrationType.FIRST_REGISTRATION) {
                r.setRegistrationNumber(nextRegistrationNumber());
                r.getVehicle().setStatus(VehicleStatus.REGISTERED);
                plateService.issueFor(r.getVehicle(), r, r.getRegistrationNumber(), agent.getId());
            }
            // Mutation, duplicata, renouvellement... : logique spécifique à ajouter ici
        }

        audit.record(agent.getId(), "REGISTRATION_" + event.name(), "REGISTRATION", r.getId().toString(),
                "SUCCESS", reason);
        return toResponse(r);
    }

    // ------------------------------------------------------------------ utilitaires

    private String nextRegistrationNumber() {
        return String.format("%s-%d-%06d", numberPrefix, Year.now().getValue(),
                registrationRepository.nextRegistrationSequence());
    }

    private Registration loadOwned(UUID id, String ownerEmail) {
        Registration r = registrationRepository.findById(id).orElseThrow(this::notFound);
        assertOwnedBy(r.getVehicle(), ownerEmail);
        return r;
    }

    /** 404 plutôt que 403 : on ne révèle pas l'existence des dossiers d'autrui. */
    private void assertOwnedBy(Vehicle vehicle, String ownerEmail) {
        UserAccount account = vehicle.getOwner().getUser();   // null pour un propriétaire sans compte
        if (account == null || !account.getEmail().equalsIgnoreCase(ownerEmail)) {
            throw notFound();
        }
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

    private RegistrationDtos.Response toResponse(Registration r) {
        Vehicle v = r.getVehicle();
        return new RegistrationDtos.Response(
                r.getId(), v.getId(), v.getVin(), v.getBrand(), v.getModel(),
                v.getOwner().fullName(), r.getType(), r.getChannel(), r.getStatus(),
                r.getPrevalidationResult(), r.getRegistrationNumber(), r.getDecisionReason(),
                r.getSubmittedAt(), r.getDecidedAt(), r.getCreatedAt());
    }
}
