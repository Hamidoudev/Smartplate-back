package smart.plate.smartplate.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.NotificationDtos;
import smart.plate.smartplate.entity.Notification;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.entity.VehicleCertificate;
import smart.plate.smartplate.enums.CertificateType;
import smart.plate.smartplate.enums.EmailStatus;
import smart.plate.smartplate.repository.NotificationRepository;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.util.CertificateRules;
import smart.plate.smartplate.util.ReminderRules;

/**
 * Rappels d'échéance : pour chaque document en cours qui franchit un seuil (30, 15, 7, 1 jours, expiré), une notification est créée
 * dans l'application et un e-mail part par le serveur SMTP. Un e-mail non parti (SMTP absent ou en panne) est retenté aux contrôles suivants.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private static final DateTimeFormatter FR_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Map<CertificateType, String> TYPE_FR = Map.of(
            CertificateType.REGISTRATION_CERTIFICATE, "Carte grise",
            CertificateType.INSURANCE, "Assurance",
            CertificateType.TECHNICAL_INSPECTION, "Visite technique",
            CertificateType.ANNUAL_TAX, "Vignette",
            CertificateType.TRANSPORT_LICENSE, "Licence de transport",
            CertificateType.CUSTOMS_CLEARANCE, "Quitus douanier");

    private final NotificationRepository repository;
    private final CertificateService certificateService;
    private final UserRepository userRepository;
    private final MailService mail;

    @Value("${smartplate.public-url}")
    private String publicUrl;

    private volatile NotificationDtos.RunSummary lastRun;

    private static LocalDate today() {
        return LocalDate.now(ZoneOffset.UTC);
    }

    // ------------------------------------------------------------------ contrôle périodique

    @Transactional
    public NotificationDtos.RunSummary runReminders() {
        LocalDate today = today();
        Set<UUID> createdNow = new HashSet<>();
        int created = 0;

        for (VehicleCertificate c : certificateService.currentExpiringCertificates(30)) {
            long days = CertificateRules.daysLeft(c.getValidUntil(), today);
            Integer threshold = ReminderRules.thresholdFor(days);
            if (threshold == null || repository.existsByCertificateIdAndThresholdDays(c.getId(), threshold)) {
                continue;
            }
            Vehicle v = c.getVehicle();
            UserAccount user = v.getOwner().getUser();
            if (user == null) {
                continue;   // propriétaire créé au guichet, sans compte : pas de destinataire
            }
            Notification n = new Notification();
            n.setUserId(user.getId());
            n.setVehicleId(v.getId());
            n.setCertificateId(c.getId());
            n.setKind(threshold == ReminderRules.EXPIRED ? "CERTIFICATE_EXPIRED" : "CERTIFICATE_EXPIRING");
            n.setThresholdDays(threshold);
            n.setCertificateType(c.getType());
            n.setVehicleLabel(label(v));
            n.setValidUntil(c.getValidUntil());
            repository.save(n);
            deliver(n, user, days);
            createdNow.add(n.getId());
            created++;
        }

        // reprise des e-mails qui n'ont pas pu partir (7 derniers jours), seulement si le SMTP est configuré
        if (mail.isConfigured()) {
            for (Notification n : repository.findByEmailStatusInAndCreatedAtAfter(
                    List.of(EmailStatus.FAILED, EmailStatus.NOT_CONFIGURED), Instant.now().minus(7, ChronoUnit.DAYS))) {
                if (createdNow.contains(n.getId())) {
                    continue;
                }
                userRepository.findById(n.getUserId()).ifPresent(u -> deliver(n, u, CertificateRules.daysLeft(n.getValidUntil(), today)));
            }
        }

        int sent = 0;
        int failed = 0;
        int notConfigured = 0;
        for (UUID id : createdNow) {
            EmailStatus s = repository.findById(id).map(Notification::getEmailStatus).orElse(EmailStatus.FAILED);
            if (s == EmailStatus.SENT) sent++;
            else if (s == EmailStatus.FAILED) failed++;
            else notConfigured++;
        }
        NotificationDtos.RunSummary summary = new NotificationDtos.RunSummary(Instant.now(), created, sent, failed, notConfigured);
        lastRun = summary;
        return summary;
    }

    private void deliver(Notification n, UserAccount user, long daysLeft) {
        MailService.Result r = mail.send(user.getEmail(), subject(n, daysLeft), body(n, user.getFullName(), daysLeft));
        n.setEmailStatus(r.status());
        n.setEmailError(r.error());
        n.setEmailSentAt(r.status() == EmailStatus.SENT ? Instant.now() : null);
    }

    // ------------------------------------------------------------------ consultation par l'utilisateur

    @Transactional(readOnly = true)
    public List<NotificationDtos.Item> mine(String email) {
        LocalDate today = today();
        List<NotificationDtos.Item> out = new ArrayList<>();
        for (Notification n : repository.findTop50ByUserIdOrderByCreatedAtDesc(userId(email))) {
            out.add(new NotificationDtos.Item(n.getId(), n.getKind(), n.getThresholdDays(), n.getCertificateType(), n.getVehicleId(),
                    n.getVehicleLabel(), n.getValidUntil(), CertificateRules.daysLeft(n.getValidUntil(), today), n.getCreatedAt(),
                    n.getReadAt(), n.getEmailStatus()));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public long unread(String email) {
        return repository.countByUserIdAndReadAtIsNull(userId(email));
    }

    @Transactional
    public void markRead(String email, UUID id) {
        Notification n = repository.findById(id).filter(x -> x.getUserId().equals(userId(email)))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification introuvable"));
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
        }
    }

    @Transactional
    public int markAllRead(String email) {
        return repository.markAllRead(userId(email), Instant.now());
    }

    // ------------------------------------------------------------------ administration

    public NotificationDtos.MailStatus mailStatus() {
        return new NotificationDtos.MailStatus(mail.isConfigured(), mail.host(), mail.port(), mail.from(), lastRun);
    }

    /** Envoi réel d'un e-mail de test : renvoie le résultat exact (accepté par le serveur SMTP, refusé, ou serveur non configuré). */
    public NotificationDtos.TestEmailResult testEmail(String to) {
        MailService.Result r = mail.send(to, "Mali SmartPlate : e-mail de test",
                "Bonjour,\n\nCeci est un e-mail de test envoyé par Mali SmartPlate. S'il vous parvient, le serveur SMTP est correctement configuré.\n\n— Mali SmartPlate");
        return new NotificationDtos.TestEmailResult(r.status(), r.error());
    }

    // ------------------------------------------------------------------ messages (français)

    private static String label(Vehicle v) {
        return v.getBrand() + " " + v.getModel() + (v.getManufactureYear() == null ? "" : " " + v.getManufactureYear());
    }

    private static String when(long daysLeft, LocalDate validUntil) {
        String date = validUntil.format(FR_DATE);
        if (daysLeft < 0) return "a expiré le " + date;
        if (daysLeft == 0) return "expire aujourd'hui (" + date + ")";
        if (daysLeft == 1) return "expire demain (" + date + ")";
        return "expire le " + date + " (dans " + daysLeft + " jours)";
    }

    private static String subject(Notification n, long daysLeft) {
        String type = TYPE_FR.getOrDefault(n.getCertificateType(), n.getCertificateType().name());
        return "[Mali SmartPlate] " + type + " de votre " + n.getVehicleLabel() + " : " + (daysLeft < 0 ? "expiré" : "échéance proche");
    }

    private String body(Notification n, String fullName, long daysLeft) {
        String type = TYPE_FR.getOrDefault(n.getCertificateType(), n.getCertificateType().name());
        return "Bonjour " + fullName + ",\n\n"
                + "Le document « " + type + " » de votre véhicule " + n.getVehicleLabel() + " " + when(daysLeft, n.getValidUntil()) + ".\n\n"
                + "Pensez à le renouveler, puis à le faire enregistrer auprès d'un agent pour que votre véhicule reste en règle lors des contrôles.\n\n"
                + "Consulter vos documents : " + publicUrl.replaceAll("/+$", "") + "/vehicles\n\n"
                + "— Mali SmartPlate\n";
    }

    private UUID userId(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
    }
}
