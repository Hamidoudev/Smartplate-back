package smart.plate.smartplate.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import smart.plate.smartplate.entity.AnomalyReport;
import smart.plate.smartplate.enums.AnomalyStatus;

public interface AnomalyRepository extends JpaRepository<AnomalyReport, UUID> {

    List<AnomalyReport> findTop200ByOrderByCreatedAtDesc();

    List<AnomalyReport> findByStatusOrderByCreatedAtDesc(AnomalyStatus status);

    List<AnomalyReport> findByReportedByOrderByCreatedAtDesc(UUID reportedBy);
}
