package smart.plate.smartplate.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import smart.plate.smartplate.entity.VehicleCertificate;
import smart.plate.smartplate.enums.CertificateType;

public interface VehicleCertificateRepository extends JpaRepository<VehicleCertificate, UUID> {

    List<VehicleCertificate> findByVehicleIdOrderByCreatedAtDesc(UUID vehicleId);

    List<VehicleCertificate> findByVehicleIdIn(Collection<UUID> vehicleIds);

    boolean existsByVehicleIdAndType(UUID vehicleId, CertificateType type);

    /** Documents non révoqués dont l'échéance est atteinte ou passée à la date limite (y compris des documents déjà renouvelés : filtrés ensuite). */
    @Query("select c from VehicleCertificate c where c.revokedAt is null and c.validUntil is not null and c.validUntil <= :limit")
    List<VehicleCertificate> findExpiringUntil(@Param("limit") LocalDate limit);
}
