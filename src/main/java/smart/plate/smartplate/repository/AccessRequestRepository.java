package smart.plate.smartplate.repository;

import smart.plate.smartplate.entity.AccessRequest;
import smart.plate.smartplate.enums.AccessRequestStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccessRequestRepository extends JpaRepository<AccessRequest, UUID> {

    List<AccessRequest> findByRequesterIdOrderByCreatedAtDesc(UUID requesterId);

    List<AccessRequest> findByStatusOrderByCreatedAtAsc(AccessRequestStatus status);

    List<AccessRequest> findTop200ByOrderByCreatedAtDesc();

    boolean existsByRequesterIdAndVehicle_IdAndStatus(UUID requesterId, UUID vehicleId, AccessRequestStatus status);
}
