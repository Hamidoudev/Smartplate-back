package smart.plate.smartplate.service;

import smart.plate.smartplate.dto.AccessDtos;
import smart.plate.smartplate.dto.TrackingDtos;
import smart.plate.smartplate.entity.AccessGrant;
import smart.plate.smartplate.entity.AccessLog;
import smart.plate.smartplate.entity.Plate;
import smart.plate.smartplate.entity.Role;
import smart.plate.smartplate.entity.TrackingDevice;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.entity.VehiclePosition;
import smart.plate.smartplate.enums.AccessAction;
import smart.plate.smartplate.enums.PlateStatus;
import smart.plate.smartplate.enums.PositionSource;
import smart.plate.smartplate.repository.AccessGrantRepository;
import smart.plate.smartplate.repository.AccessLogRepository;
import smart.plate.smartplate.repository.PlateRepository;
import smart.plate.smartplate.repository.TrackingDeviceRepository;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.repository.VehiclePositionRepository;
import smart.plate.smartplate.repository.VehicleRepository;
import smart.plate.smartplate.util.AccessPolicy;
import smart.plate.smartplate.util.GrantRules;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Consultation des positions. Règles d'accès :
 * - le propriétaire voit ses propres véhicules ;
 * - un agent ne voit un véhicule que pendant une autorisation active, et seulement les positions postérieures
 *   au début de l'autorisation ;
 * - l'administrateur a une vue d'ensemble, journalisée ;
 * - chaque consultation est enregistrée (une entrée par session de consultation : 5 minutes de regroupement).
 */
@Service
@RequiredArgsConstructor
public class TrackingService {

    private static final int MAX_POINTS = 1000;
    private static final Duration LOG_WINDOW = Duration.ofMinutes(5);

    private final TrackingDeviceRepository deviceRepository;
    private final VehiclePositionRepository positionRepository;
    private final VehicleRepository vehicleRepository;
    private final PlateRepository plateRepository;
    private final AccessGrantRepository grantRepository;
    private final AccessLogRepository accessLogRepository;
    private final UserRepository userRepository;
    private final AuditService audit;
    private final PostgisSupport postgis;

    @Value("${smartplate.tracking.simulator.interval-ms:10000}")
    private long intervalMs;

    /** Dernière consultation de la vue d'ensemble par administrateur (pour regrouper les entrées d'audit). */
    private final Map<UUID, Instant> lastFleetAudit = new ConcurrentHashMap<>();

    // ------------------------------------------------------------------ propriétaire

    @Transactional(readOnly = true)
    public List<TrackingDtos.PositionDto> ownerFleet(String ownerEmail) {
        List<UUID> vehicleIds = deviceRepository.activeForOwner(ownerEmail).stream()
                .map(d -> d.getVehicle().getId()).toList();
        if (vehicleIds.isEmpty()) {
            return List.of();
        }
        return toDtos(positionRepository.latestFor(vehicleIds));
    }

    @Transactional(readOnly = true)
    public TrackingDtos.HistoryResponse ownerHistory(String ownerEmail, UUID vehicleId, int minutes) {
        Vehicle v = vehicleRepository.findById(vehicleId).orElseThrow(this::notFound);
        UserAccount account = v.getOwner().getUser();
        if (account == null || !account.getEmail().equalsIgnoreCase(ownerEmail)) {
            throw notFound();
        }
        return history(v, Instant.now().minus(clamp(minutes), ChronoUnit.MINUTES));
    }

    @Transactional(readOnly = true)
    public List<AccessDtos.LogEntry> ownerAccessLog(String ownerEmail) {
        return toLogEntries(accessLogRepository.findForOwner(ownerEmail, PageRequest.of(0, 100)));
    }

    // ------------------------------------------------------------------ agent (avec autorisation)

    /**
     * Trajet récent d'un véhicule.
     * - ADMIN et ADMIN_AGENT : accès direct, sans autorisation (la consultation est journalisée) ;
     * - CONTROL_AGENT : une autorisation active, accordée par un administrateur, est obligatoire.
     */
    @Transactional
    public TrackingDtos.HistoryResponse agentHistory(String agentEmail, UUID vehicleId, int minutes) {
        UserAccount agent = userByEmail(agentEmail);
        Instant now = Instant.now();
        Instant since = now.minus(clamp(minutes), ChronoUnit.MINUTES);

        if (AccessPolicy.hasDirectTrackingAccess(agent.getRoles().stream().map(Role::getName).toList())) {
            Vehicle vehicle = vehicleRepository.findById(vehicleId).orElseThrow(this::notFound);
            recordAccess(null, agent.getId(), vehicleId, AccessAction.VIEW_HISTORY);
            return history(vehicle, since);
        }

        AccessGrant grant = grantRepository.findActive(agent.getId(), vehicleId, now).stream().findFirst()
                .filter(g -> GrantRules.isActive(g.getValidFrom(), g.getValidUntil(), g.getRevokedAt(), now))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Aucune autorisation active pour ce véhicule"));

        recordAccess(grant.getId(), agent.getId(), vehicleId, AccessAction.VIEW_HISTORY);

        if (since.isBefore(grant.getValidFrom())) {
            since = grant.getValidFrom();   // pas d'accès aux positions antérieures à l'autorisation
        }
        return history(grant.getVehicle(), since);
    }

    // ------------------------------------------------------------------ administrateur

    @Transactional
    public List<TrackingDtos.PositionDto> adminFleet(String adminEmail) {
        UserAccount admin = userByEmail(adminEmail);
        Instant now = Instant.now();
        Instant last = lastFleetAudit.get(admin.getId());
        if (last == null || last.plus(LOG_WINDOW).isBefore(now)) {
            lastFleetAudit.put(admin.getId(), now);
            audit.record(admin.getId(), "TRACKING_FLEET_VIEWED", "TRACKING", null, "SUCCESS", null);
        }
        return toDtos(positionRepository.latestOfAll());
    }

    /** Requête spatiale PostGIS : véhicules à moins de radiusMeters d'un point. */
    @Transactional(readOnly = true)
    public List<TrackingDtos.PositionDto> nearby(double lat, double lon, double radiusMeters) {
        if (radiusMeters <= 0 || radiusMeters > 100_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rayon invalide (1 m à 100 km)");
        }
        return toDtos(postgis.isAvailable()
                ? positionRepository.latestWithin(lat, lon, radiusMeters)            // PostGIS : ST_DWithin sur l'index spatial
                : positionRepository.latestWithinHaversine(lat, lon, radiusMeters));  // repli sans PostGIS
    }

    @Transactional(readOnly = true)
    public List<AccessDtos.LogEntry> adminAccessLog() {
        return toLogEntries(accessLogRepository.findByOrderByCreatedAtDesc(PageRequest.of(0, 200)));
    }

    // ------------------------------------------------------------------ interne

    private void recordAccess(UUID grantId, UUID userId, UUID vehicleId, AccessAction action) {
        Instant since = Instant.now().minus(LOG_WINDOW);
        boolean recent = accessLogRepository.existsByUserIdAndVehicleIdAndActionAndCreatedAtAfter(userId, vehicleId, action, since);
        if (recent) {
            return;
        }
        AccessLog log = new AccessLog();
        log.setGrantId(grantId);
        log.setUserId(userId);
        log.setVehicleId(vehicleId);
        log.setAction(action);
        accessLogRepository.save(log);
        audit.record(userId, "TRACKING_VIEWED", "VEHICLE", vehicleId.toString(), "SUCCESS", action.name());
    }

    private TrackingDtos.HistoryResponse history(Vehicle v, Instant since) {
        List<VehiclePosition> latestFirst = positionRepository
                .findByVehicleIdAndRecordedAtGreaterThanEqualOrderByRecordedAtDesc(v.getId(), since, PageRequest.of(0, MAX_POINTS));
        List<VehiclePosition> ordered = new ArrayList<>(latestFirst);
        Collections.reverse(ordered);   // du plus ancien au plus récent, pour tracer le trajet
        List<TrackingDtos.TrackPoint> points = ordered.stream()
                .map(p -> new TrackingDtos.TrackPoint(p.getLatitude(), p.getLongitude(), p.getSpeedKmh(), p.getRecordedAt()))
                .toList();
        return new TrackingDtos.HistoryResponse(v.getId(), plateNumbers(List.of(v.getId())).get(v.getId()),
                label(v), points);
    }

    private List<TrackingDtos.PositionDto> toDtos(List<VehiclePosition> positions) {
        if (positions.isEmpty()) {
            return List.of();
        }
        Set<UUID> ids = positions.stream().map(VehiclePosition::getVehicleId).collect(Collectors.toSet());
        Map<UUID, Vehicle> vehicles = vehicleRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Vehicle::getId, v -> v));
        Map<UUID, String> plates = plateNumbers(ids);
        Instant now = Instant.now();
        long onlineWindowMs = Math.max(30_000, intervalMs * 3);

        List<TrackingDtos.PositionDto> out = new ArrayList<>();
        for (VehiclePosition p : positions) {
            Vehicle v = vehicles.get(p.getVehicleId());
            if (v == null) continue;
            boolean online = Duration.between(p.getRecordedAt(), now).toMillis() < onlineWindowMs;
            out.add(new TrackingDtos.PositionDto(p.getVehicleId(), plates.get(p.getVehicleId()), label(v),
                    p.getLatitude(), p.getLongitude(), p.getSpeedKmh(), p.getHeading(), p.getRecordedAt(), online,
                    p.getSource() == PositionSource.SIMULATED));
        }
        return out;
    }

    private List<AccessDtos.LogEntry> toLogEntries(List<AccessLog> logs) {
        if (logs.isEmpty()) {
            return List.of();
        }
        Set<UUID> userIds = logs.stream().map(AccessLog::getUserId).collect(Collectors.toSet());
        Set<UUID> vehicleIds = logs.stream().map(AccessLog::getVehicleId).collect(Collectors.toSet());
        Map<UUID, String> names = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getFullName));
        Map<UUID, Vehicle> vehicles = vehicleRepository.findAllById(vehicleIds).stream()
                .collect(Collectors.toMap(Vehicle::getId, v -> v));
        Map<UUID, String> plates = plateNumbers(vehicleIds);

        return logs.stream().map(l -> new AccessDtos.LogEntry(l.getId(), l.getCreatedAt(),
                names.getOrDefault(l.getUserId(), "—"), l.getAction(), plates.get(l.getVehicleId()),
                vehicles.containsKey(l.getVehicleId()) ? label(vehicles.get(l.getVehicleId())) : null,
                l.getGrantId() != null)).toList();
    }

    private Map<UUID, String> plateNumbers(Collection<UUID> vehicleIds) {
        Map<UUID, String> map = new HashMap<>();
        for (Plate p : plateRepository.findByVehicle_IdInAndStatus(vehicleIds, PlateStatus.ACTIVE)) {
            map.put(p.getVehicle().getId(), p.getPlateNumber());
        }
        return map;
    }

    private static String label(Vehicle v) {
        return v.getBrand() + " " + v.getModel();
    }

    private static int clamp(int minutes) {
        return Math.max(1, Math.min(1440, minutes));
    }

    private UserAccount userByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ressource introuvable");
    }
}
