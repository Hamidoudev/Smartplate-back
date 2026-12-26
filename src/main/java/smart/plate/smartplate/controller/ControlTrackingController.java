package smart.plate.smartplate.controller;

import smart.plate.smartplate.dto.AccessDtos;
import smart.plate.smartplate.dto.TrackingDtos;
import smart.plate.smartplate.service.AccessRequestService;
import smart.plate.smartplate.service.TrackingService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Demandes d'accès et consultation autorisée (CONTROL_AGENT, ADMIN_AGENT, ADMIN : voir SecurityConfig). */
@RestController
@RequestMapping("/api/control/tracking")
@RequiredArgsConstructor
public class ControlTrackingController {

    private final AccessRequestService accessRequestService;
    private final TrackingService trackingService;

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public AccessDtos.RequestResponse request(@Valid @RequestBody AccessDtos.CreateRequest req, Authentication auth) {
        return accessRequestService.create(auth.getName(), req);
    }

    @GetMapping("/requests/mine")
    public List<AccessDtos.RequestResponse> myRequests(Authentication auth) {
        return accessRequestService.mine(auth.getName());
    }

    @PostMapping("/requests/{id}/cancel")
    public AccessDtos.RequestResponse cancel(@PathVariable UUID id, Authentication auth) {
        return accessRequestService.cancel(auth.getName(), id);
    }

    @GetMapping("/grants/mine")
    public List<AccessDtos.GrantResponse> myGrants(Authentication auth) {
        return accessRequestService.myGrants(auth.getName());
    }

    /** Trajet récent d'un véhicule : exige une autorisation active (403 sinon). */
    @GetMapping("/vehicles/{vehicleId}/history")
    public TrackingDtos.HistoryResponse history(@PathVariable UUID vehicleId,
                                                @RequestParam(defaultValue = "60") int minutes,
                                                Authentication auth) {
        return trackingService.agentHistory(auth.getName(), vehicleId, minutes);
    }
}
