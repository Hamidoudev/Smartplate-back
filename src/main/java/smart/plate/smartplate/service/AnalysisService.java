package smart.plate.smartplate.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import smart.plate.smartplate.dto.AiDtos;
import smart.plate.smartplate.entity.AiAnalysis;
import smart.plate.smartplate.repository.AiAnalysisRepository;

@Service
@RequiredArgsConstructor
public class AnalysisService {


    private final AiAnalysisRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void save(UUID registrationId, AiDtos.RawAnalysis analysis) {
        AiAnalysis entity = new AiAnalysis();
        entity.setRegistrationId(registrationId);
        entity.setResult(analysis.parsed().result());
        entity.setEngineVersion(analysis.parsed().engineVersion());
        entity.setProcessingMs(analysis.parsed().processingMs());
        entity.setDetails(analysis.raw());
        repository.save(entity);
    }

    @Transactional(readOnly = true)
    public Optional<AiDtos.AnalysisView> latest(UUID registrationId) {
        return repository.findFirstByRegistrationIdOrderByCreatedAtDesc(registrationId).map(a -> {
            try {
                return new AiDtos.AnalysisView(a.getId(), a.getCreatedAt(),
                        objectMapper.readValue(a.getDetails(), AiDtos.AnalysisResponse.class));
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Analyse archivée illisible", e);
            }
        });
    }
}
