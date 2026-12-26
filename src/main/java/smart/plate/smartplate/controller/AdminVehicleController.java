package smart.plate.smartplate.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import smart.plate.smartplate.dto.VehicleDtos;
import smart.plate.smartplate.service.VehicleService;

@RestController
@RequestMapping("/api/admin/vehicles")
@RequiredArgsConstructor
public class AdminVehicleController {

    private final VehicleService vehicleService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleDtos.Response create(@Valid @RequestBody VehicleDtos.Request req, Authentication auth) {
        return vehicleService.createForOwner(auth.getName(), req);
    }

    @GetMapping
    public List<VehicleDtos.Response> search(@RequestParam(required = false) String q) {
        return vehicleService.search(q);
    }

    @PutMapping("/{id}")
    public VehicleDtos.Response update(@PathVariable UUID id, @Valid @RequestBody VehicleDtos.Request req,
                                       Authentication auth) {
        return vehicleService.updateAsAgent(auth.getName(), id, req);
    }
}
