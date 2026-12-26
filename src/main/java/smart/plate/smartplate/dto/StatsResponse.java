package smart.plate.smartplate.dto;

import java.util.Map;
import smart.plate.smartplate.enums.RegistrationStatus;

public record StatsResponse(
        long registeredVehicles,
        long pendingRegistrations,
        long prevalidated,
        long approved,
        Map<RegistrationStatus, Long> byStatus) {}
