package smart.plate.smartplate.repository;

import smart.plate.smartplate.entity.TrackingDevice;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrackingDeviceRepository extends JpaRepository<TrackingDevice, UUID> {

    boolean existsByVehicle_IdAndActiveTrue(UUID vehicleId);

    long countByActiveTrue();

    /** Véhicules équipés d'un dispositif simulé actif : cibles du simulateur. */
    @Query("select d.vehicle.id from TrackingDevice d where d.active = true and d.simulated = true")
    List<UUID> activeSimulatedVehicleIds();

    @Query("select d from TrackingDevice d join fetch d.vehicle v join fetch v.owner o where d.active = true and o.user.email = :email")
    List<TrackingDevice> activeForOwner(@Param("email") String email);

    @Query("select d from TrackingDevice d join fetch d.vehicle v join fetch v.owner where d.active = true")
    List<TrackingDevice> allActive();

    @Query("select d.vehicle.id from TrackingDevice d where d.vehicle.id in :ids")
    List<UUID> vehicleIdsWithDevice(@Param("ids") Collection<UUID> ids);
}
