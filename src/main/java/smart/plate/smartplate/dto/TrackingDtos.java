package smart.plate.smartplate.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class TrackingDtos {

    private TrackingDtos() {}

    public record PositionDto(
            UUID vehicleId,
            String plateNumber,
            String label,
            double latitude,
            double longitude,
            Double speedKmh,
            Double heading,
            Instant recordedAt,
            boolean online,
            boolean simulated) {}

    public record TrackPoint(double latitude, double longitude, Double speedKmh, Instant recordedAt) {}

    public record HistoryResponse(UUID vehicleId, String plateNumber, String label, List<TrackPoint> points) {}

    public record SimulatorStatus(boolean running, long devices, long intervalMs) {}

    public record ProvisionRequest(@Min(1) @Max(1000) int count) {}

    public record ProvisionResult(int equippedExisting, int createdSynthetic, long totalDevices) {}
}
