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
import smart.plate.smartplate.enums.RegistrationStatus;
import smart.plate.smartplate.service.AnalysisService;
import smart.plate.smartplate.service.RegistrationOrchestrator;
import smart.plate.smartplate.service.RegistrationService;

/** Endpoints de l'agent administratif (rôles ADMIN_AGENT ou ADMIN), y compris le guichet. */
@RestController
@RequestMapping("/api/admin/registrations")
@RequiredArgsConstructor
public class AdminRegistrationController {

    private final RegistrationService registrationService;
    private final RegistrationOrchestrator orchestrator;
    private final AnalysisService analysisService;

    /** Sans filtre : les 200 dossiers les plus récents. */
    @GetMapping
    public List<RegistrationDtos.Response> list(@RequestParam(required = false) RegistrationStatus status) {
        return status == null ? registrationService.listAll() : registrationService.listByStatus(status);
    }

    @GetMapping("/{id}")
    public RegistrationDtos.Response get(@PathVariable UUID id) {
        return registrationService.getForAgent(id);
    }

    /** Guichet : crée un dossier pour un véhicule, quel que soit son propriétaire. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationDtos.Response create(@Valid @RequestBody RegistrationDtos.CreateRequest req,
                                            Authentication auth) {
        return registrationService.createAtCounter(auth.getName(), req.vehicleId(), req.type());
    }

    /** Guichet : soumet le dossier au nom du propriétaire (déclenche la prévalidation IA). */
    @PostMapping("/{id}/submit")
    public RegistrationDtos.Response submit(@PathVariable UUID id, Authentication auth) {
        return orchestrator.submitAsAgent(id, auth.getName());
    }

    @PostMapping("/{id}/cancel")
    public RegistrationDtos.Response cancel(@PathVariable UUID id, Authentication auth) {
        return registrationService.cancelAsAgent(id, auth.getName());
    }

    @PostMapping("/{id}/approve")
    public RegistrationDtos.Response approve(@PathVariable UUID id, Authentication auth) {
        return registrationService.approve(id, auth.getName());
    }

    @PostMapping("/{id}/reject")
    public RegistrationDtos.Response reject(@PathVariable UUID id,
                                            @Valid @RequestBody RegistrationDtos.ReasonRequest req,
                                            Authentication auth) {
        return registrationService.reject(id, auth.getName(), req.reason());
    }

    @PostMapping("/{id}/request-correction")
    public RegistrationDtos.Response requestCorrection(@PathVariable UUID id,
                                                       @Valid @RequestBody RegistrationDtos.ReasonRequest req,
                                                       Authentication auth) {
        return registrationService.requestCorrection(id, auth.getName(), req.reason());
    }

    @GetMapping("/{id}/analysis")
    public ResponseEntity<AiDtos.AnalysisView> analysis(@PathVariable UUID id) {
        registrationService.getForAgent(id);   // 404 si le dossier n'existe pas
        return analysisService.latest(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
