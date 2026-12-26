package smart.plate.smartplate.controller;

import smart.plate.smartplate.dto.AccessDtos;
import smart.plate.smartplate.dto.TrackingDtos;
import smart.plate.smartplate.service.TrackingService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Géolocalisation de ses propres véhicules (rôle OWNER). */
@RestController
@RequestMapping("/api/tracking")
@RequiredArgsConstructor
public class TrackingController {

    private final TrackingService trackingService;

    @GetMapping("/mine")
    public List<TrackingDtos.PositionDto> mine(Authentication auth) {
        return trackingService.ownerFleet(auth.getName());
    }

    @GetMapping("/vehicles/{vehicleId}/history")
    public TrackingDtos.HistoryResponse history(@PathVariable UUID vehicleId,
                                                @RequestParam(defaultValue = "60") int minutes,
                                                Authentication auth) {
        return trackingService.ownerHistory(auth.getName(), vehicleId, minutes);
    }

    /** Qui a consulté les positions de mes véhicules. */
    @GetMapping("/access-log")
    public List<AccessDtos.LogEntry> accessLog(Authentication auth) {
        return trackingService.ownerAccessLog(auth.getName());
    }
}
