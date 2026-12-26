package smart.plate.smartplate.controller;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import smart.plate.smartplate.dto.PlateDtos;
import smart.plate.smartplate.service.PlateService;

/** Plaques du propriétaire connecté. */
@RestController
@RequestMapping("/api/plates")
@RequiredArgsConstructor
public class PlateController {

    private final PlateService plateService;

    @GetMapping("/mine")
    public List<PlateDtos.Response> mine(Authentication auth) {
        return plateService.listMine(auth.getName());
    }

    @GetMapping("/{id}/qr.png")
    public ResponseEntity<byte[]> qr(@PathVariable UUID id, Authentication auth) {
        return png(plateService.qrAsOwner(id, auth.getName()));
    }

    @PostMapping("/{id}/report-lost")
    public PlateDtos.Response reportLost(@PathVariable UUID id, Authentication auth) {
        return plateService.reportLost(id, auth.getName());
    }

    static ResponseEntity<byte[]> png(byte[] bytes) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(bytes);
    }
}
