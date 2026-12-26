package smart.plate.smartplate.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import smart.plate.smartplate.dto.StatsResponse;
import smart.plate.smartplate.service.StatsService;

@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class AdminStatsController {

    private final StatsService statsService;

    @GetMapping
    public StatsResponse stats() {
        return statsService.compute();
    }
}
