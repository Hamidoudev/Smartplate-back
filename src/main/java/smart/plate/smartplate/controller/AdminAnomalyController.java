package smart.plate.smartplate.controller;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import smart.plate.smartplate.dto.AnomalyDtos;
import smart.plate.smartplate.enums.AnomalyStatus;
import smart.plate.smartplate.service.AnomalyService;

@RestController
@RequestMapping("/api/admin/anomalies")
@RequiredArgsConstructor
public class AdminAnomalyController {

    private final AnomalyService anomalyService;

    @GetMapping
    public List<AnomalyDtos.Response> list(@RequestParam(required = false) AnomalyStatus status) {
        return anomalyService.list(status);
    }

    @PostMapping("/{id}/close")
    public AnomalyDtos.Response close(@PathVariable UUID id, Authentication auth) {
        return anomalyService.close(id, auth.getName());
    }
}
