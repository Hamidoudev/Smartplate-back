package smart.plate.smartplate.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import smart.plate.smartplate.dto.AiDtos;
import smart.plate.smartplate.dto.DocumentDtos;

/** Client HTTP du service IA Python (FastAPI) : envoie les métadonnées du dossier et ses documents. */
@Component
public class AiServiceClient {

    private final RestClient client;
    private final ObjectMapper objectMapper;

    public AiServiceClient(@Value("${smartplate.ai-service.base-url}") String baseUrl, ObjectMapper objectMapper) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3_000);
        factory.setReadTimeout(180_000);   // l'OCR de plusieurs pages peut prendre du temps
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.objectMapper = objectMapper;
    }

    public AiDtos.RawAnalysis analyze(AiDtos.AnalysisMetadata metadata, List<DocumentDtos.StoredFile> files) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        try {
            body.add("metadata", objectMapper.writeValueAsString(metadata));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        for (DocumentDtos.StoredFile f : files) {
            body.add("files", new ByteArrayResource(f.bytes()) {
                @Override
                public String getFilename() {
                    return f.id() + "-" + f.filename();   // le nom exact importe peu : l'ordre suit les métadonnées
                }
            });
        }

        String raw = client.post()
                .uri("/api/v1/analyze")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(String.class);

        try {
            return new AiDtos.RawAnalysis(raw, objectMapper.readValue(raw, AiDtos.AnalysisResponse.class));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Réponse du service IA illisible", e);
        }
    }

    /** Fait lire une pièce administrative (assurance, visite technique, vignette…) : renvoie les champs proposés et des avertissements. */
    public AiDtos.CertificateReading readCertificate(byte[] bytes, String filename, String expectedVin, String expectedType) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        });
        if (expectedVin != null && !expectedVin.isBlank()) {
            body.add("expected_vin", expectedVin);
        }
        if (expectedType != null) {
            body.add("expected_type", expectedType);
        }
        String raw = client.post()
                .uri("/api/v1/read-certificate")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(String.class);
        try {
            return objectMapper.readValue(raw, AiDtos.CertificateReading.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Réponse du service IA illisible", e);
        }
    }
}
