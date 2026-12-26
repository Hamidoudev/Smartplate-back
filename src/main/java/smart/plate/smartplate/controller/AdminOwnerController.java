package smart.plate.smartplate.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import smart.plate.smartplate.dto.OwnerDtos;
import smart.plate.smartplate.service.OwnerService;

@RestController
@RequestMapping("/api/admin/owners")
@RequiredArgsConstructor
public class AdminOwnerController {

    private final OwnerService ownerService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OwnerDtos.Response create(@Valid @RequestBody OwnerDtos.CreateRequest req, Authentication auth) {
        return ownerService.createAtCounter(auth.getName(), req);
    }

    @GetMapping
    public List<OwnerDtos.Response> search(@RequestParam(required = false) String q) {
        return ownerService.search(q);
    }
}
