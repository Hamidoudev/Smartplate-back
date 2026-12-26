package smart.plate.smartplate.service;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import smart.plate.smartplate.entity.AuditLog;
import smart.plate.smartplate.repository.AuditLogRepository;

/** Enregistre les opérations sensibles (qui, quoi, quand, résultat). */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository repository;

    public void record(UUID actorId, String action, String entityType, String entityId,
                       String outcome, String details) {
        AuditLog log = new AuditLog();
        log.setActorId(actorId);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setOutcome(outcome);
        log.setDetails(details);
        repository.save(log);
    }
}
