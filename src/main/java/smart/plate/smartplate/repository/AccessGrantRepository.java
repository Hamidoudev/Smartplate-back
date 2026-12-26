package smart.plate.smartplate.repository;

import smart.plate.smartplate.entity.AccessGrant;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccessGrantRepository extends JpaRepository<AccessGrant, UUID> {

    @Query("""
            select g from AccessGrant g
            where g.granteeId = :user and g.vehicle.id = :vehicle and g.revokedAt is null
              and g.validFrom <= :now and g.validUntil > :now
            order by g.validUntil desc
            """)
    List<AccessGrant> findActive(@Param("user") UUID granteeId, @Param("vehicle") UUID vehicleId, @Param("now") Instant now);

    @Query("""
            select g from AccessGrant g join fetch g.vehicle
            where g.granteeId = :user and g.revokedAt is null and g.validUntil > :now
            order by g.validUntil asc
            """)
    List<AccessGrant> findCurrentOf(@Param("user") UUID granteeId, @Param("now") Instant now);

    @Query("select g from AccessGrant g join fetch g.vehicle order by g.createdAt desc")
    List<AccessGrant> findRecent(org.springframework.data.domain.Pageable pageable);

    List<AccessGrant> findByRequestIdIn(java.util.Collection<UUID> requestIds);
}
