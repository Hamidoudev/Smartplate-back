package smart.plate.smartplate.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import smart.plate.smartplate.dto.NotificationDtos;
import smart.plate.smartplate.service.NotificationService;

/** Notifications de l'utilisateur connecté (/api/notifications/**) et réglages d'envoi réservés à l'administrateur (/api/admin/notifications/**). */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/notifications")
    public List<NotificationDtos.Item> mine(Authentication auth) {
        return notificationService.mine(auth.getName());
    }

    @GetMapping("/notifications/unread-count")
    public NotificationDtos.UnreadCount unread(Authentication auth) {
        return new NotificationDtos.UnreadCount(notificationService.unread(auth.getName()));
    }

    @PostMapping("/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable UUID id, Authentication auth) {
        notificationService.markRead(auth.getName(), id);
    }

    @PostMapping("/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(Authentication auth) {
        notificationService.markAllRead(auth.getName());
    }

    @GetMapping("/admin/notifications/status")
    public NotificationDtos.MailStatus status() {
        return notificationService.mailStatus();
    }

    @PostMapping("/admin/notifications/run")
    public NotificationDtos.RunSummary run() {
        return notificationService.runReminders();
    }

    @PostMapping("/admin/notifications/test-email")
    public NotificationDtos.TestEmailResult testEmail(@Valid @RequestBody NotificationDtos.TestEmailRequest req) {
        return notificationService.testEmail(req.to());
    }
}
