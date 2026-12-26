package smart.plate.smartplate.repository;

import smart.plate.smartplate.entity.AccessLog;
import smart.plate.smartplate.enums.AccessAction;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccessLogRepository extends JpaRepository<AccessLog, UUID> {

    List<AccessLog> findByOrderByCreatedAtDesc(Pageable pageable);

    boolean existsByUserIdAndVehicleIdAndActionAndCreatedAtAfter(UUID userId, UUID vehicleId, AccessAction action, Instant since);

    /** Consultations des positions des véhicules d'un propriétaire (transparence pour le propriétaire). */
    @Query("""
            select l from AccessLog l
            where l.vehicleId in (select v.id from Vehicle v where v.owner.user.email = :email)
            order by l.createdAt desc
            """)
    List<AccessLog> findForOwner(@Param("email") String email, Pageable pageable);
}
