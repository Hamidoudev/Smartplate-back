package smart.plate.smartplate.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import smart.plate.smartplate.enums.CertificateType;
import smart.plate.smartplate.enums.EmailStatus;

/** Alerte d'échéance destinée à un propriétaire (affichée dans l'application et envoyée par e-mail). */
@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "certificate_id", nullable = false)
    private UUID certificateId;

    /** CERTIFICATE_EXPIRING ou CERTIFICATE_EXPIRED. */
    @Column(nullable = false)
    private String kind;

    /** Seuil franchi : 30, 15, 7, 1 jours avant l'échéance, ou -1 pour un document expiré. */
    @Column(name = "threshold_days", nullable = false)
    private int thresholdDays;

    @Enumerated(EnumType.STRING)
    @Column(name = "certificate_type", nullable = false)
    private CertificateType certificateType;

    @Column(name = "vehicle_label", nullable = false)
    private String vehicleLabel;

    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "read_at")
    private Instant readAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "email_status", nullable = false)
    private EmailStatus emailStatus = EmailStatus.NOT_CONFIGURED;

    @Column(name = "email_error")
    private String emailError;

    @Column(name = "email_sent_at")
    private Instant emailSentAt;
}
