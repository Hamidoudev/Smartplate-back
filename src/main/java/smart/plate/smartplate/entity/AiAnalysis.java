package smart.plate.smartplate.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import smart.plate.smartplate.enums.PrevalidationResult;

@Entity
@Table(name = "ai_analyses")
@Getter
@Setter
@NoArgsConstructor
public class AiAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "registration_id", nullable = false)
    private UUID registrationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PrevalidationResult result;

    @Column(name = "engine_version")
    private String engineVersion;

    @Column(name = "processing_ms")
    private Long processingMs;

    /** Réponse complète du service IA (JSON). */
    @Column(nullable = false, columnDefinition = "text")
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
