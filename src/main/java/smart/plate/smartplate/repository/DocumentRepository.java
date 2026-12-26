package smart.plate.smartplate.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import smart.plate.smartplate.entity.Document;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findByRegistration_IdOrderByUploadedAtAsc(UUID registrationId);

    long countByRegistration_Id(UUID registrationId);

    boolean existsByRegistration_IdAndSha256(UUID registrationId, String sha256);
}
