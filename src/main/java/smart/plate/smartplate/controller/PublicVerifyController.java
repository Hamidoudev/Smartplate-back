package smart.plate.smartplate.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import smart.plate.smartplate.dto.PlateDtos;
import smart.plate.smartplate.service.VerificationService;

/**
 * Vérification publique (page ouverte en scannant le QR) : statut et description minimale du véhicule.
 * La signature du jeton empêche d'énumérer des plaques. À prévoir avant une mise en production : limitation de débit.
 */
@RestController
@RequestMapping("/api/public/verify")
@RequiredArgsConstructor
public class PublicVerifyController {

    private final VerificationService verificationService;

    @GetMapping("/{token}")
    public PlateDtos.PublicResult verify(@PathVariable String token) {
        return verificationService.verifyPublic(token);
    }
}
