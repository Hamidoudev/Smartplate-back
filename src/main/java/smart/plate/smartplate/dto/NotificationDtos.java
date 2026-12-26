package smart.plate.smartplate.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import smart.plate.smartplate.enums.CertificateType;
import smart.plate.smartplate.enums.EmailStatus;

public final class NotificationDtos {

    private NotificationDtos() {}

    /** Le texte est composé par l'interface (dans la langue de l'utilisateur) à partir de ces champs. */
    public record Item(UUID id, String kind, int thresholdDays, CertificateType certificateType, UUID vehicleId,
                       String vehicleLabel, LocalDate validUntil, Long daysLeft, Instant createdAt, Instant readAt,
                       EmailStatus emailStatus) {}

    public record UnreadCount(long count) {}

    public record RunSummary(Instant at, int created, int sent, int failed, int notConfigured) {}

    public record MailStatus(boolean configured, String host, int port, String from, RunSummary lastRun) {}

    public record TestEmailRequest(@NotBlank @Email String to) {}

    public record TestEmailResult(EmailStatus status, String error) {}
}
