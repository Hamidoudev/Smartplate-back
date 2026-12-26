package smart.plate.smartplate.dto;

import java.time.Instant;
import java.util.UUID;
import smart.plate.smartplate.entity.Document;
import smart.plate.smartplate.enums.DocumentType;

public final class DocumentDtos {

    private DocumentDtos() {}

    public record Response(UUID id, DocumentType type, String filename, String contentType,
                           long sizeBytes, Instant uploadedAt) {

        public static Response from(Document d) {
            return new Response(d.getId(), d.getType(), d.getOriginalFilename(), d.getContentType(),
                    d.getSizeBytes(), d.getUploadedAt());
        }
    }

    /** Contenu d'un document, pour le téléchargement. */
    public record Content(String filename, String contentType, byte[] bytes) {}

    /** Fichier prêt à être envoyé au service IA. */
    public record StoredFile(UUID id, DocumentType type, String filename, byte[] bytes) {}
}
