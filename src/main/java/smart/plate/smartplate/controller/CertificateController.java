package smart.plate.smartplate.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import smart.plate.smartplate.dto.CertificateDtos;
import smart.plate.smartplate.enums.CertificateType;
import smart.plate.smartplate.service.CertificateService;

/**
 * Documents administratifs des véhicules. Les droits sont posés dans SecurityConfig :
 * /api/vehicles/** pour le propriétaire (lecture de ses véhicules), /api/admin/** pour les agents et administrateurs.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CertificateController {

    private final CertificateService certificateService;

    @GetMapping("/vehicles/{vehicleId}/certificates")
    public CertificateDtos.VehicleFile mine(@PathVariable UUID vehicleId, Authentication auth) {
        return certificateService.fileForOwner(auth.getName(), vehicleId);
    }

    @GetMapping("/admin/vehicles/{vehicleId}/certificates")
    public CertificateDtos.VehicleFile forAgent(@PathVariable UUID vehicleId) {
        return certificateService.fileForAgent(vehicleId);
    }

    @PostMapping("/admin/vehicles/{vehicleId}/certificates")
    @ResponseStatus(HttpStatus.CREATED)
    public CertificateDtos.Item record(@PathVariable UUID vehicleId, @Valid @RequestBody CertificateDtos.Request req,
                                       Authentication auth) {
        return certificateService.record(auth.getName(), vehicleId, req);
    }

    @PostMapping("/admin/certificates/{id}/revoke")
    public CertificateDtos.Item revoke(@PathVariable UUID id, @Valid @RequestBody CertificateDtos.RevokeRequest req,
                                       Authentication auth) {
        return certificateService.revoke(auth.getName(), id, req.reason());
    }

    @GetMapping("/admin/certificates/expiring")
    public List<CertificateDtos.ExpiringItem> expiring(@RequestParam(defaultValue = "30") int days) {
        return certificateService.expiring(days);
    }

    /** Dépose une pièce scannée et propose les champs lus par l'IA ; l'enregistrement se fait ensuite par le POST ci-dessus avec l'uploadId reçu. */
    @PostMapping(value = "/admin/vehicles/{vehicleId}/certificates/scan", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CertificateDtos.ScanResult scan(@PathVariable UUID vehicleId, @RequestParam("file") MultipartFile file,
                                           @RequestParam(value = "type", required = false) CertificateType type,
                                           Authentication auth) {
        return certificateService.scan(auth.getName(), vehicleId, file, type);
    }

    @GetMapping("/admin/certificates/{id}/file")
    public ResponseEntity<byte[]> agentFile(@PathVariable UUID id) {
        return DocumentController.asResponse(certificateService.attachmentForAgent(id));
    }

    @GetMapping("/vehicles/{vehicleId}/certificates/{id}/file")
    public ResponseEntity<byte[]> ownerFile(@PathVariable UUID vehicleId, @PathVariable UUID id, Authentication auth) {
        return DocumentController.asResponse(certificateService.attachmentForOwner(auth.getName(), vehicleId, id));
    }
}
