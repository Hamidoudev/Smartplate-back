package smart.plate.smartplate.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import smart.plate.smartplate.dto.AuditDtos;
import smart.plate.smartplate.service.AuditQueryService;

/** Réservé au rôle ADMIN (voir SecurityConfig). */
@RestController
@RequestMapping("/api/admin/audit")
@RequiredArgsConstructor
public class AdminAuditController {

    private final AuditQueryService auditQueryService;

    @GetMapping
    public List<AuditDtos.Entry> latest() {
        return auditQueryService.latest();
    }
}
