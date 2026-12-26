package smart.plate.smartplate.repository;

import smart.plate.smartplate.entity.VehiclePosition;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VehiclePositionRepository extends JpaRepository<VehiclePosition, Long> {

    Optional<VehiclePosition> findFirstByVehicleIdOrderByRecordedAtDesc(UUID vehicleId);

    List<VehiclePosition> findByVehicleIdAndRecordedAtGreaterThanEqualOrderByRecordedAtDesc(
            UUID vehicleId, Instant since, Pageable pageable);

    /** Dernière position de chacun des véhicules demandés (une seule requête, grâce à DISTINCT ON de PostgreSQL). */
    @Query(value = """
            SELECT DISTINCT ON (vehicle_id) id, vehicle_id, recorded_at, latitude, longitude, speed_kmh, heading, source
            FROM vehicle_positions
            WHERE vehicle_id IN (:ids)
            ORDER BY vehicle_id, recorded_at DESC
            """, nativeQuery = true)
    List<VehiclePosition> latestFor(@Param("ids") Collection<UUID> ids);

    /** Dernière position de tous les véhicules équipés. */
    @Query(value = """
            SELECT DISTINCT ON (vehicle_id) id, vehicle_id, recorded_at, latitude, longitude, speed_kmh, heading, source
            FROM vehicle_positions
            ORDER BY vehicle_id, recorded_at DESC
            """, nativeQuery = true)
    List<VehiclePosition> latestOfAll();

    /** Requête spatiale PostGIS : véhicules dont la dernière position est à moins de :radius mètres du point donné. */
    @Query(value = """
            SELECT id, vehicle_id, recorded_at, latitude, longitude, speed_kmh, heading, source
            FROM (
                SELECT DISTINCT ON (vehicle_id) id, vehicle_id, recorded_at, latitude, longitude, speed_kmh, heading, source, geom
                FROM vehicle_positions
                ORDER BY vehicle_id, recorded_at DESC
            ) last
            WHERE ST_DWithin(CAST(last.geom AS geography), CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography), :radius)
            """, nativeQuery = true)
    List<VehiclePosition> latestWithin(@Param("lat") double lat, @Param("lon") double lon, @Param("radius") double radiusMeters);

    /** Même recherche sans PostGIS : distance de Haversine calculée sur latitude/longitude (repli automatique). */
    @Query(value = """
            SELECT id, vehicle_id, recorded_at, latitude, longitude, speed_kmh, heading, source
            FROM (
                SELECT DISTINCT ON (vehicle_id) id, vehicle_id, recorded_at, latitude, longitude, speed_kmh, heading, source
                FROM vehicle_positions
                ORDER BY vehicle_id, recorded_at DESC
            ) last
            WHERE 6371000 * 2 * ASIN(SQRT(
                    POWER(SIN(RADIANS(last.latitude - :lat) / 2), 2)
                  + COS(RADIANS(:lat)) * COS(RADIANS(last.latitude)) * POWER(SIN(RADIANS(last.longitude - :lon) / 2), 2)
                )) <= :radius
            """, nativeQuery = true)
    List<VehiclePosition> latestWithinHaversine(@Param("lat") double lat, @Param("lon") double lon,
                                                @Param("radius") double radiusMeters);

    @Modifying
    @Query("delete from VehiclePosition p where p.recordedAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
