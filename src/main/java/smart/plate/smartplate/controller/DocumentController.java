package smart.plate.smartplate.controller;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import smart.plate.smartplate.dto.DocumentDtos;
import smart.plate.smartplate.enums.DocumentType;
import smart.plate.smartplate.service.DocumentService;

/** Documents d'un dossier : espace propriétaire. */
@RestController
@RequestMapping("/api/registrations/{registrationId}/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDtos.Response upload(@PathVariable UUID registrationId,
                                        @RequestParam(defaultValue = "OTHER") DocumentType type,
                                        @RequestParam("file") MultipartFile file,
                                        Authentication auth) {
        return documentService.uploadAsOwner(registrationId, auth.getName(), type, file);
    }

    @GetMapping
    public List<DocumentDtos.Response> list(@PathVariable UUID registrationId, Authentication auth) {
        return documentService.listAsOwner(registrationId, auth.getName());
    }

    @GetMapping("/{documentId}/content")
    public ResponseEntity<byte[]> content(@PathVariable UUID registrationId, @PathVariable UUID documentId,
                                          Authentication auth) {
        return asResponse(documentService.contentAsOwner(registrationId, documentId, auth.getName()));
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID registrationId, @PathVariable UUID documentId, Authentication auth) {
        documentService.deleteAsOwner(registrationId, documentId, auth.getName());
    }

    static ResponseEntity<byte[]> asResponse(DocumentDtos.Content c) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(c.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(c.filename(), java.nio.charset.StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(c.bytes());
    }
}
