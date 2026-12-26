package smart.plate.smartplate.service;

import smart.plate.smartplate.dto.TrackingDtos;
import smart.plate.smartplate.entity.Owner;
import smart.plate.smartplate.entity.TrackingDevice;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.enums.VehicleStatus;
import smart.plate.smartplate.repository.OwnerRepository;
import smart.plate.smartplate.repository.PlateRepository;
import smart.plate.smartplate.repository.TrackingDeviceRepository;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.repository.VehicleRepository;
import smart.plate.smartplate.util.GpsMotion;
import jakarta.annotation.PostConstruct;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Simulateur de positions GPS du prototype : fait circuler les véhicules équipés d'un dispositif simulé autour de
 * Bamako et simule des coupures de connexion. Les positions sont écrites par lots (JDBC) pour tenir plusieurs
 * centaines de véhicules.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GpsSimulatorService {

    private static final String[] BRANDS = {"Toyota", "Peugeot", "Renault", "Hyundai", "Nissan", "Kia", "Suzuki"};
    private static final String[] MODELS = {"Corolla", "208", "Duster", "Accent", "Sunny", "Rio", "Swift"};
    private static final String[] COLORS = {"Blanc", "Noir", "Gris", "Bleu", "Rouge", "Vert"};

    private final TrackingDeviceRepository deviceRepository;
    private final VehicleRepository vehicleRepository;
    private final OwnerRepository ownerRepository;
    private final PlateRepository plateRepository;
    private final UserRepository userRepository;
    private final PlateService plateService;
    private final JdbcTemplate jdbc;
    private final AuditService audit;

    @Value("${smartplate.tracking.simulator.interval-ms:10000}")
    private long intervalMs;

    @Value("${smartplate.tracking.simulator.autostart:false}")
    private boolean autostart;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Map<UUID, GpsMotion.State> states = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> offlineTicks = new ConcurrentHashMap<>();
    private final Random random = new Random();

    @PostConstruct
    void init() {
        running.set(autostart);
    }

    // ------------------------------------------------------------------ contrôle

    public TrackingDtos.SimulatorStatus status() {
        return new TrackingDtos.SimulatorStatus(running.get(), deviceRepository.countByActiveTrue(), intervalMs);
    }

    public TrackingDtos.SimulatorStatus start(String adminEmail) {
        running.set(true);
        record(adminEmail, "SIMULATOR_STARTED");
        return status();
    }

    public TrackingDtos.SimulatorStatus stop(String adminEmail) {
        running.set(false);
        record(adminEmail, "SIMULATOR_STOPPED");
        return status();
    }

    // ------------------------------------------------------------------ une étape de simulation

    @Scheduled(fixedDelayString = "${smartplate.tracking.simulator.interval-ms:10000}")
    public void tick() {
        if (!running.get()) {
            return;
        }
        try {
            List<UUID> ids = deviceRepository.activeSimulatedVehicleIds();
            if (ids.isEmpty()) {
                return;
            }
            double seconds = intervalMs / 1000.0;
            Timestamp now = Timestamp.from(Instant.now());
            List<Object[]> rows = new ArrayList<>(ids.size());

            for (UUID id : ids) {
                int off = offlineTicks.getOrDefault(id, 0);
                if (off > 0) {                       // dispositif hors connexion : pas de position ce tour-ci
                    offlineTicks.put(id, off - 1);
                    continue;
                }
                if (random.nextDouble() < 0.01) {    // 1 % de chances de perdre la connexion 3 à 8 tours
                    offlineTicks.put(id, 3 + random.nextInt(6));
                    continue;
                }
                GpsMotion.State next = GpsMotion.step(
                        states.computeIfAbsent(id, k -> GpsMotion.randomStart(random)), seconds, random);
                states.put(id, next);
                rows.add(new Object[] {id, now, next.lat(), next.lon(), next.speedKmh(), next.heading()});
            }

            jdbc.batchUpdate("""
                    INSERT INTO vehicle_positions (vehicle_id, recorded_at, latitude, longitude, speed_kmh, heading, source)
                    VALUES (?, ?, ?, ?, ?, ?, 'SIMULATED')
                    """, rows);
        } catch (RuntimeException ex) {
            log.warn("Étape de simulation GPS en échec : {}", ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ équipement des véhicules

    /**
     * Équipe jusqu'à `count` véhicules d'un dispositif simulé : d'abord les véhicules immatriculés qui n'en ont pas,
     * puis des véhicules fictifs (propriétaire « Simulation », plaque SIM-xxxxxx) pour atteindre le nombre demandé.
     */
    @Transactional
    public TrackingDtos.ProvisionResult provision(String adminEmail, int count) {
        UserAccount admin = userRepository.findByEmailIgnoreCase(adminEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        List<Vehicle> candidates = vehicleRepository.registeredWithoutDevice(PageRequest.of(0, count));
        for (Vehicle v : candidates) {
            addDevice(v);
        }

        int synthetic = count - candidates.size();
        for (int i = 0; i < synthetic; i++) {
            addDevice(createSyntheticVehicle(admin.getId()));
        }

        audit.record(admin.getId(), "SIMULATOR_PROVISIONED", "TRACKING", null, "SUCCESS",
                "existing=" + candidates.size() + " synthetic=" + synthetic);
        return new TrackingDtos.ProvisionResult(candidates.size(), synthetic, deviceRepository.countByActiveTrue());
    }

    private void addDevice(Vehicle v) {
        TrackingDevice d = new TrackingDevice();
        d.setVehicle(v);
        d.setDeviceIdentifier("SIMDEV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        d.setSimulated(true);
        deviceRepository.save(d);
    }

    private Vehicle createSyntheticVehicle(UUID actorId) {
        Owner owner = new Owner();
        owner.setFirstName("Simulation");
        owner.setLastName("N°" + (1000 + random.nextInt(9000)));
        ownerRepository.save(owner);

        String vin;
        do {
            vin = "SIM" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase();
        } while (vehicleRepository.existsByVinIgnoreCase(vin));

        int k = random.nextInt(BRANDS.length);
        Vehicle v = new Vehicle();
        v.setOwner(owner);
        v.setBrand(BRANDS[k]);
        v.setModel(MODELS[k]);
        v.setColor(COLORS[random.nextInt(COLORS.length)]);
        v.setCategory("Voiture particulière");
        v.setManufactureYear(2015 + random.nextInt(10));
        v.setVin(vin);
        v.setStatus(VehicleStatus.REGISTERED);
        vehicleRepository.save(v);

        String plate;
        do {
            plate = "SIM-" + String.format("%06d", random.nextInt(1_000_000));
        } while (!plateRepository.findByPlateNumberIgnoreCaseOrderByIssuedAtDesc(plate).isEmpty());
        plateService.issueFor(v, null, plate, actorId);
        return v;
    }

    private void record(String adminEmail, String action) {
        userRepository.findByEmailIgnoreCase(adminEmail)
                .ifPresent(u -> audit.record(u.getId(), action, "TRACKING", null, "SUCCESS", null));
    }
}
