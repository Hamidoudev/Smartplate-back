package smart.plate.smartplate.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import smart.plate.smartplate.enums.EmailStatus;

/**
 * Envoi d'e-mails par un VRAI serveur SMTP (spring.mail.*). Rien n'est simulé : sans serveur configuré, l'envoi est refusé
 * avec un statut explicite (NOT_CONFIGURED) et peut être retenté plus tard.
 */
@Service
@Slf4j
public class MailService {

    public record Result(EmailStatus status, String error) {}

    private final ObjectProvider<JavaMailSender> senderProvider;
    private final String host;
    private final int port;
    private final String from;

    public MailService(ObjectProvider<JavaMailSender> senderProvider,
                       @Value("${spring.mail.host:}") String host,
                       @Value("${spring.mail.port:587}") int port,
                       @Value("${smartplate.mail.from}") String from) {
        this.senderProvider = senderProvider;
        this.host = host == null ? "" : host.trim();
        this.port = port;
        this.from = from;
    }

    public boolean isConfigured() {
        return !host.isBlank() && senderProvider.getIfAvailable() != null;
    }

    public String host() {
        return host;
    }

    public int port() {
        return port;
    }

    public String from() {
        return from;
    }

    public Result send(String to, String subject, String body) {
        JavaMailSender sender = senderProvider.getIfAvailable();
        if (host.isBlank() || sender == null) {
            return new Result(EmailStatus.NOT_CONFIGURED, "Serveur SMTP non configuré (MAIL_HOST, MAIL_USERNAME, MAIL_PASSWORD)");
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, false);
            sender.send(message);
            log.info("E-mail envoyé à {} : {}", to, subject);
            return new Result(EmailStatus.SENT, null);
        } catch (Exception e) {
            log.warn("Échec d'envoi de l'e-mail à {} : {}", to, e.toString());
            return new Result(EmailStatus.FAILED, shorten(describe(e)));
        }
    }

    private static String describe(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String msg = e.getClass().getSimpleName() + " : " + (e.getMessage() == null ? "" : e.getMessage());
        return root == e ? msg : msg + " (cause : " + root.getClass().getSimpleName() + " : " + root.getMessage() + ")";
    }

    private static String shorten(String s) {
        return s.length() > 390 ? s.substring(0, 390) : s;
    }
}
