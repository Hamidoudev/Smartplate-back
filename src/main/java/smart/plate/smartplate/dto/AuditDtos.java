package smart.plate.smartplate.dto;

import java.time.Instant;
import java.util.UUID;

public final class AuditDtos {

    private AuditDtos() {}

    public record Entry(UUID id, Instant createdAt, String actor, String action,
                        String entityType, String entityId, String outcome, String details) {}
}
