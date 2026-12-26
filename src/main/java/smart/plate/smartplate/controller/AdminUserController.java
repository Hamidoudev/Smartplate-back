package smart.plate.smartplate.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import smart.plate.smartplate.dto.UserAdminDtos;
import smart.plate.smartplate.service.UserAdminService;

/** Réservé au rôle ADMIN (voir SecurityConfig). */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserAdminService userAdminService;

    @GetMapping
    public List<UserAdminDtos.Response> list() {
        return userAdminService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserAdminDtos.Response create(@Valid @RequestBody UserAdminDtos.CreateStaffRequest req,
                                         Authentication auth) {
        return userAdminService.createStaff(auth.getName(), req);
    }

    @PatchMapping("/{id}/enabled")
    public UserAdminDtos.Response setEnabled(@PathVariable UUID id,
                                             @RequestBody UserAdminDtos.EnabledRequest req,
                                             Authentication auth) {
        return userAdminService.setEnabled(auth.getName(), id, req.enabled());
    }
}
