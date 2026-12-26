package smart.plate.smartplate.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import smart.plate.smartplate.entity.Registration;
import smart.plate.smartplate.enums.PrevalidationResult;
import smart.plate.smartplate.enums.RegistrationStatus;

public interface RegistrationRepository extends JpaRepository<Registration, UUID> {

    List<Registration> findByVehicle_Owner_User_EmailIgnoreCaseOrderByCreatedAtDesc(String email);

    List<Registration> findByStatusOrderByCreatedAtAsc(RegistrationStatus status);

    List<Registration> findTop200ByOrderByCreatedAtDesc();

    boolean existsByVehicle_IdAndStatusNotIn(UUID vehicleId, Collection<RegistrationStatus> statuses);

    boolean existsByVehicle_IdAndStatusIn(UUID vehicleId, Collection<RegistrationStatus> statuses);

    long countByStatus(RegistrationStatus status);

    long countByStatusNotIn(Collection<RegistrationStatus> statuses);

    long countByPrevalidationResult(PrevalidationResult result);

    @Query(value = "SELECT nextval('registration_number_seq')", nativeQuery = true)
    Long nextRegistrationSequence();
}
