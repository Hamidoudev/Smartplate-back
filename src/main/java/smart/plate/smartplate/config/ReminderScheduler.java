package smart.plate.smartplate.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import smart.plate.smartplate.service.NotificationService;

/** Lance le contrôle des échéances : une minute après le démarrage, puis toutes les 6 heures (réglable). Relançable sans danger. */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReminderScheduler {

    private final NotificationService notificationService;

    @Scheduled(initialDelayString = "${smartplate.notifications.initial-delay-ms:60000}",
            fixedDelayString = "${smartplate.notifications.interval-ms:21600000}")
    public void run() {
        try {
            var s = notificationService.runReminders();
            log.info("Contrôle des échéances : {} notification(s), {} e-mail(s) envoyé(s), {} échec(s), {} non configuré(s)",
                    s.created(), s.sent(), s.failed(), s.notConfigured());
        } catch (Exception e) {
            log.warn("Contrôle des échéances impossible", e);
        }
    }
}
