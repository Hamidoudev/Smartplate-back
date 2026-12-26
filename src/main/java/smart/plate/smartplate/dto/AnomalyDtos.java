package smart.plate.smartplate.dto;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import smart.plate.smartplate.enums.AnomalyStatus;
import smart.plate.smartplate.enums.AnomalyType;

public final class AnomalyDtos {

    private AnomalyDtos() {}

    public record ReportRequest(UUID plateId, @NotNull AnomalyType type, String note) {}

    public record Response(UUID id, String plateNumber, String vehicleLabel, String reportedBy,
                           AnomalyType type, String note, AnomalyStatus status,
                           Instant createdAt, Instant closedAt) {}
}
