package smart.plate.smartplate.controller;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import smart.plate.smartplate.dto.DocumentDtos;
import smart.plate.smartplate.enums.DocumentType;
import smart.plate.smartplate.service.DocumentService;

/** Documents d'un dossier : agent administratif (guichet et examen). */
@RestController
@RequestMapping("/api/admin/registrations/{registrationId}/documents")
@RequiredArgsConstructor
public class AdminDocumentController {

    private final DocumentService documentService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDtos.Response upload(@PathVariable UUID registrationId,
                                        @RequestParam(defaultValue = "OTHER") DocumentType type,
                                        @RequestParam("file") MultipartFile file,
                                        Authentication auth) {
        return documentService.uploadAsAgent(registrationId, auth.getName(), type, file);
    }

    @GetMapping
    public List<DocumentDtos.Response> list(@PathVariable UUID registrationId) {
        return documentService.listAsAgent(registrationId);
    }

    @GetMapping("/{documentId}/content")
    public ResponseEntity<byte[]> content(@PathVariable UUID registrationId, @PathVariable UUID documentId,
                                          Authentication auth) {
        return DocumentController.asResponse(documentService.contentAsAgent(registrationId, documentId, auth.getName()));
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID registrationId, @PathVariable UUID documentId, Authentication auth) {
        documentService.deleteAsAgent(registrationId, documentId, auth.getName());
    }
}
