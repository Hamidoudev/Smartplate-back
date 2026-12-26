package smart.plate.smartplate.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.enums.VehicleStatus;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    boolean existsByVinIgnoreCase(String vin);

    List<Vehicle> findByOwner_User_EmailIgnoreCaseOrderByCreatedAtDesc(String email);

    List<Vehicle> findTop100ByOrderByCreatedAtDesc();

    long countByStatus(VehicleStatus status);

    @Query("select v from Vehicle v where v.status = smart.plate.smartplate.enums.VehicleStatus.REGISTERED "
            + "and not exists (select d.id from TrackingDevice d where d.vehicle = v) order by v.createdAt")
    List<Vehicle> registeredWithoutDevice(Pageable pageable);

    @Query("""
            select v from Vehicle v join v.owner o
            where lower(v.vin) like lower(concat('%', :q, '%'))
               or lower(v.brand) like lower(concat('%', :q, '%'))
               or lower(v.model) like lower(concat('%', :q, '%'))
               or lower(concat(o.firstName, ' ', o.lastName)) like lower(concat('%', :q, '%'))
            order by v.createdAt desc
            """)
    List<Vehicle> search(@Param("q") String q, Pageable pageable);
}
