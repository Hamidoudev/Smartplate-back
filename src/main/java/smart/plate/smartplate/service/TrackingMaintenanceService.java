package smart.plate.smartplate.service;

import smart.plate.smartplate.repository.VehiclePositionRepository;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Règle de conservation : les positions plus anciennes que la durée configurée sont supprimées chaque nuit. */
@Service
@RequiredArgsConstructor
@Slf4j
public class TrackingMaintenanceService {

    private final VehiclePositionRepository positionRepository;

    @Value("${smartplate.tracking.retention-days:7}")
    private int retentionDays;

    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public void purgeOldPositions() {
        int deleted = positionRepository.deleteOlderThan(Instant.now().minus(Duration.ofDays(retentionDays)));
        log.info("Purge des positions GPS de plus de {} jours : {} lignes supprimées", retentionDays, deleted);
    }
}
