package smart.plate.smartplate.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import smart.plate.smartplate.entity.Plate;

public interface PlateRepository extends JpaRepository<Plate, UUID> {

    Optional<Plate> findByTokenId(String tokenId);

    Optional<Plate> findByNfcReference(String nfcReference);

    List<Plate> findByPlateNumberIgnoreCaseOrderByIssuedAtDesc(String plateNumber);

    List<Plate> findByVehicle_Owner_User_EmailIgnoreCaseOrderByIssuedAtDesc(String email);

    List<Plate> findTop100ByOrderByIssuedAtDesc();

    List<Plate> findByVehicle_IdInAndStatus(Collection<UUID> vehicleIds, smart.plate.smartplate.enums.PlateStatus status);

    @Query("""
            select p from Plate p join p.vehicle v join v.owner o
            where lower(p.plateNumber) like lower(concat('%', :q, '%'))
               or lower(v.vin) like lower(concat('%', :q, '%'))
               or lower(v.brand) like lower(concat('%', :q, '%'))
               or lower(v.model) like lower(concat('%', :q, '%'))
               or lower(concat(o.firstName, ' ', o.lastName)) like lower(concat('%', :q, '%'))
            order by p.issuedAt desc
            """)
    List<Plate> search(@Param("q") String q, Pageable pageable);
}
