package smart.plate.smartplate.controller;

import smart.plate.smartplate.dto.AccessDtos;
import smart.plate.smartplate.dto.TrackingDtos;
import smart.plate.smartplate.enums.AccessRequestStatus;
import smart.plate.smartplate.service.AccessRequestService;
import smart.plate.smartplate.service.GpsSimulatorService;
import smart.plate.smartplate.service.TrackingService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Supervision de la géolocalisation : réservée au rôle ADMIN (voir SecurityConfig). */
@RestController
@RequestMapping("/api/admin/tracking")
@RequiredArgsConstructor
public class AdminTrackingController {

    private final TrackingService trackingService;
    private final AccessRequestService accessRequestService;
    private final GpsSimulatorService simulator;

    // ----- carte -----

    @GetMapping("/fleet")
    public List<TrackingDtos.PositionDto> fleet(Authentication auth) {
        return trackingService.adminFleet(auth.getName());
    }

    @GetMapping("/nearby")
    public List<TrackingDtos.PositionDto> nearby(@RequestParam double lat, @RequestParam double lon,
                                                 @RequestParam(defaultValue = "5000") double radiusMeters) {
        return trackingService.nearby(lat, lon, radiusMeters);
    }

    // ----- demandes et autorisations -----

    @GetMapping("/requests")
    public List<AccessDtos.RequestResponse> requests(@RequestParam(required = false) AccessRequestStatus status) {
        return accessRequestService.list(status);
    }

    @PostMapping("/requests/{id}/approve")
    public AccessDtos.RequestResponse approve(@PathVariable UUID id,
                                              @RequestBody(required = false) AccessDtos.DecisionRequest req,
                                              Authentication auth) {
        return accessRequestService.approve(auth.getName(), id, req);
    }

    @PostMapping("/requests/{id}/reject")
    public AccessDtos.RequestResponse reject(@PathVariable UUID id, @Valid @RequestBody AccessDtos.RejectRequest req,
                                             Authentication auth) {
        return accessRequestService.reject(auth.getName(), id, req.note());
    }

    @GetMapping("/grants")
    public List<AccessDtos.GrantResponse> grants() {
        return accessRequestService.listGrants();
    }

    @PostMapping("/grants/{id}/revoke")
    public AccessDtos.GrantResponse revoke(@PathVariable UUID id, @Valid @RequestBody AccessDtos.RevokeRequest req,
                                           Authentication auth) {
        return accessRequestService.revoke(auth.getName(), id, req.reason());
    }

    @GetMapping("/access-log")
    public List<AccessDtos.LogEntry> accessLog() {
        return trackingService.adminAccessLog();
    }

    // ----- simulateur -----

    @GetMapping("/simulator")
    public TrackingDtos.SimulatorStatus simulator() {
        return simulator.status();
    }

    @PostMapping("/simulator/start")
    public TrackingDtos.SimulatorStatus start(Authentication auth) {
        return simulator.start(auth.getName());
    }

    @PostMapping("/simulator/stop")
    public TrackingDtos.SimulatorStatus stop(Authentication auth) {
        return simulator.stop(auth.getName());
    }

    @PostMapping("/simulator/provision")
    public TrackingDtos.ProvisionResult provision(@Valid @RequestBody TrackingDtos.ProvisionRequest req,
                                                  Authentication auth) {
        return simulator.provision(auth.getName(), req.count());
    }
}
