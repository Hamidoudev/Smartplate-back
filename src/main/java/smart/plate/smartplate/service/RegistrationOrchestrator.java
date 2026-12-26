package smart.plate.smartplate.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import smart.plate.smartplate.client.AiServiceClient;
import smart.plate.smartplate.dto.AiDtos;
import smart.plate.smartplate.dto.DocumentDtos;
import smart.plate.smartplate.dto.RegistrationDtos;
import smart.plate.smartplate.enums.PrevalidationResult;
import smart.plate.smartplate.enums.RegistrationEvent;

/**
 * Enchaîne soumission -> analyse IA des documents -> résultat. Volontairement non transactionnel :
 * chaque étape est validée en base avant l'appel HTTP (long) au service IA.
 * Version synchrone pour le prototype ; elle pourra devenir asynchrone (file de tâches) pour de gros volumes.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RegistrationOrchestrator {

    private final RegistrationService registrationService;
    private final DocumentService documentService;
    private final AnalysisService analysisService;
    private final AiServiceClient aiClient;
    private final ObjectMapper objectMapper;

    public RegistrationDtos.Response submitAsOwner(UUID registrationId, String ownerEmail) {
        registrationService.submitAsOwner(registrationId, ownerEmail);
        return analyse(registrationId);
    }

    public RegistrationDtos.Response submitAsAgent(UUID registrationId, String agentEmail) {
        registrationService.submitAsAgent(registrationId, agentEmail);
        return analyse(registrationId);
    }

    private RegistrationDtos.Response analyse(UUID registrationId) {
        registrationService.applySystemEvent(registrationId, RegistrationEvent.START_AI_ANALYSIS, null);

        PrevalidationResult result;
        try {
            List<DocumentDtos.StoredFile> files = documentService.filesFor(registrationId);
            List<AiDtos.DocumentMeta> metas = files.stream()
                    .map(f -> new AiDtos.DocumentMeta(f.id(), f.type().name(), f.filename()))
                    .toList();

            AiDtos.RawAnalysis analysis = aiClient.analyze(registrationService.analysisMetadata(registrationId, metas), files);
            analysisService.save(registrationId, analysis);
            result = analysis.parsed().result();
        } catch (RuntimeException ex) {
            log.warn("Analyse IA impossible pour le dossier {} : {}", registrationId, ex.toString(), ex);
            recordFailure(registrationId, ex);   // la cause exacte est archivée et visible dans le panneau d'analyse
            return registrationService.applySystemEvent(
                    registrationId, RegistrationEvent.AI_ERROR_ESCALATE, PrevalidationResult.PROCESSING_ERROR);
        }

        RegistrationEvent event = switch (result) {
            case COMPLETE -> RegistrationEvent.AI_COMPLETE;
            case INCOMPLETE -> RegistrationEvent.AI_INCOMPLETE;
            case REVIEW_REQUIRED -> RegistrationEvent.AI_REVIEW_REQUIRED;
            case PROCESSING_ERROR -> RegistrationEvent.AI_ERROR_ESCALATE;
        };
        return registrationService.applySystemEvent(registrationId, event, result);
    }

    /** Archive l'échec comme une analyse « erreur de traitement » portant le message technique (visible dans l'interface). */
    private void recordFailure(UUID registrationId, RuntimeException ex) {
        try {
            AiDtos.AnalysisResponse parsed = new AiDtos.AnalysisResponse(
                    PrevalidationResult.PROCESSING_ERROR, "backend", 0L, List.of(),
                    List.of(new AiDtos.CheckResult("AI_SERVICE_ERROR", "FAIL", describe(ex), null)));
            analysisService.save(registrationId, new AiDtos.RawAnalysis(objectMapper.writeValueAsString(parsed), parsed));
        } catch (Exception e) {
            log.warn("Impossible d'archiver l'erreur d'analyse du dossier {}", registrationId, e);
        }
    }

    private static String describe(Throwable ex) {
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = ex.getClass().getSimpleName() + " : " + (ex.getMessage() == null ? "" : ex.getMessage());
        if (root != ex) {
            message += " (cause : " + root.getClass().getSimpleName() + " : " + root.getMessage() + ")";
        }
        return message.length() > 600 ? message.substring(0, 600) : message;
    }
}
