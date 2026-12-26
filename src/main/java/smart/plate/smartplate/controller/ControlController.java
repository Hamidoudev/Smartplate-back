package smart.plate.smartplate.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import smart.plate.smartplate.dto.AnomalyDtos;
import smart.plate.smartplate.dto.PlateDtos;
import smart.plate.smartplate.service.AnomalyService;
import smart.plate.smartplate.service.VerificationService;

/** Espace de l'agent de contrôle (rôles CONTROL_AGENT, ADMIN_AGENT, ADMIN : voir SecurityConfig). */
@RestController
@RequestMapping("/api/control")
@RequiredArgsConstructor
public class ControlController {

    private final VerificationService verificationService;
    private final AnomalyService anomalyService;

    @PostMapping("/verify")
    public PlateDtos.AgentResult verify(@Valid @RequestBody PlateDtos.VerifyRequest req, Authentication auth) {
        return verificationService.verifyAsAgent(auth.getName(), req.method(), req.value());
    }

    @PostMapping("/anomalies")
    @ResponseStatus(HttpStatus.CREATED)
    public AnomalyDtos.Response report(@Valid @RequestBody AnomalyDtos.ReportRequest req, Authentication auth) {
        return anomalyService.report(auth.getName(), req);
    }

    @GetMapping("/anomalies/mine")
    public List<AnomalyDtos.Response> mine(Authentication auth) {
        return anomalyService.mine(auth.getName());
    }
}
