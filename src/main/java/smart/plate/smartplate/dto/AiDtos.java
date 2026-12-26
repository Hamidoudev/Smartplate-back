package smart.plate.smartplate.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import smart.plate.smartplate.enums.PrevalidationResult;

/** Contrat JSON avec le service IA (camelCase des deux côtés). */
public final class AiDtos {

    private AiDtos() {}

    public record DocumentMeta(UUID id, String type, String filename) {}

    public record AnalysisMetadata(
            UUID registrationId,
            String registrationType,
            String vin,
            String brand,
            String model,
            Integer manufactureYear,
            String category,
            String ownerName,
            List<DocumentMeta> documents) {}

    public record FieldResult(String name, String value, double confidence) {}

    public record DocumentResult(
            UUID documentId,
            String declaredType,
            String detectedType,
            double typeScore,
            String language,
            int textLength,
            double avgConfidence,
            boolean readable,
            String source,
            List<FieldResult> fields,
            String note) {}

    public record CheckResult(String code, String status, String message, UUID documentId) {}

    public record AnalysisResponse(
            PrevalidationResult result,
            String engineVersion,
            long processingMs,
            List<DocumentResult> documents,
            List<CheckResult> checks) {}

    /** Analyse telle que renvoyée à l'interface. */
    public record AnalysisView(UUID id, Instant createdAt, AnalysisResponse analysis) {}

    /** Réponse brute (pour archivage) et version décodée. */
    public record RawAnalysis(String raw, AnalysisResponse parsed) {}

    /** Lecture d'une pièce administrative par le service IA : une PROPOSITION, à vérifier par l'agent. */
    public record CertificateReading(String detectedType, String certificateType, Double typeScore, String language,
                                     Boolean readable, Double avgConfidence, String source, Suggestion suggestion,
                                     List<String> warnings) {}

    public record Suggestion(String type, String number, String issuer, LocalDate issuedOn, LocalDate validFrom,
                             LocalDate validUntil, Long amountXof) {}
}
