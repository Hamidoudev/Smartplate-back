package smart.plate.smartplate.config;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import smart.plate.smartplate.service.CertificateFileService;

/** Supprime les pièces scannées déposées mais jamais rattachées à un document (plus de 24 h). */
@Component
@RequiredArgsConstructor
@Slf4j
public class CertificateFileCleanup {

    private final CertificateFileService files;

    @Scheduled(initialDelay = 300_000, fixedDelay = 6 * 3_600_000L)
    public void purge() {
        int n = files.purgePending(Duration.ofHours(24));
        if (n > 0) {
            log.info("{} pièce(s) en attente purgée(s)", n);
        }
    }
}
