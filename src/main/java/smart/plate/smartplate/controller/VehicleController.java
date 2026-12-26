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
@RequestMapping("/api/vehicles")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleService vehicleService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleDtos.Response create(@Valid @RequestBody VehicleDtos.Request req, Authentication auth) {
        return vehicleService.create(auth.getName(), req);
    }

    @GetMapping
    public List<VehicleDtos.Response> mine(Authentication auth) {
        return vehicleService.listMine(auth.getName());
    }

    @PutMapping("/{id}")
    public VehicleDtos.Response update(@PathVariable UUID id, @Valid @RequestBody VehicleDtos.Request req,
                                       Authentication auth) {
        return vehicleService.update(auth.getName(), id, req);
    }
}
