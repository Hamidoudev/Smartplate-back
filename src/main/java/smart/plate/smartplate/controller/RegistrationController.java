package smart.plate.smartplate.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import smart.plate.smartplate.dto.AiDtos;
import smart.plate.smartplate.dto.RegistrationDtos;
import smart.plate.smartplate.service.AnalysisService;
import smart.plate.smartplate.service.RegistrationOrchestrator;
import smart.plate.smartplate.service.RegistrationService;

/** Endpoints du propriétaire. */
@RestController
@RequestMapping("/api/registrations")
@RequiredArgsConstructor
public class RegistrationController {

    private final RegistrationService registrationService;
    private final RegistrationOrchestrator orchestrator;
    private final AnalysisService analysisService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationDtos.Response create(@Valid @RequestBody RegistrationDtos.CreateRequest req,
                                            Authentication auth) {
        return registrationService.createAsOwner(auth.getName(), req.vehicleId(), req.type());
    }

    @GetMapping("/mine")
    public List<RegistrationDtos.Response> mine(Authentication auth) {
        return registrationService.listMine(auth.getName());
    }

    @GetMapping("/{id}")
    public RegistrationDtos.Response get(@PathVariable UUID id, Authentication auth) {
        return registrationService.getMine(id, auth.getName());
    }

    @PostMapping("/{id}/submit")
    public RegistrationDtos.Response submit(@PathVariable UUID id, Authentication auth) {
        return orchestrator.submitAsOwner(id, auth.getName());
    }

    @PostMapping("/{id}/cancel")
    public RegistrationDtos.Response cancel(@PathVariable UUID id, Authentication auth) {
        return registrationService.cancelAsOwner(id, auth.getName());
    }

    /** Dernier résultat de prévalidation IA (204 si le dossier n'a pas encore été analysé). */
    @GetMapping("/{id}/analysis")
    public ResponseEntity<AiDtos.AnalysisView> analysis(@PathVariable UUID id, Authentication auth) {
        registrationService.getMine(id, auth.getName());   // 404 si le dossier n'est pas le sien
        return analysisService.latest(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
