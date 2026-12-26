package smart.plate.smartplate.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import smart.plate.smartplate.dto.PlateDtos;
import smart.plate.smartplate.service.PlateService;

@RestController
@RequestMapping("/api/admin/plates")
@RequiredArgsConstructor
public class AdminPlateController {

    private final PlateService plateService;

    @GetMapping
    public List<PlateDtos.Response> search(@RequestParam(required = false) String q) {
        return plateService.search(q);
    }

    @GetMapping("/{id}/qr.png")
    public ResponseEntity<byte[]> qr(@PathVariable UUID id) {
        return PlateController.png(plateService.qrAsAgent(id));
    }

    @PostMapping("/{id}/revoke")
    public PlateDtos.Response revoke(@PathVariable UUID id, @Valid @RequestBody PlateDtos.ReasonRequest req,
                                     Authentication auth) {
        return plateService.revoke(id, auth.getName(), req.reason());
    }

    @PostMapping("/{id}/reissue")
    public PlateDtos.Response reissue(@PathVariable UUID id, @RequestBody(required = false) PlateDtos.ReasonRequest req,
                                      Authentication auth) {
        return plateService.reissue(id, auth.getName(), req == null ? null : req.reason());
    }
}
