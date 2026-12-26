package smart.plate.smartplate.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import smart.plate.smartplate.entity.AiAnalysis;

public interface AiAnalysisRepository extends JpaRepository<AiAnalysis, UUID> {
    Optional<AiAnalysis> findFirstByRegistrationIdOrderByCreatedAtDesc(UUID registrationId);
}
