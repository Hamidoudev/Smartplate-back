package smart.plate.smartplate.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import smart.plate.smartplate.enums.PlateStatus;

@Entity
@Table(name = "plates")
@Getter
@Setter
@NoArgsConstructor
public class Plate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registration_id")
    private Registration registration;

    @Column(name = "plate_number", nullable = false)
    private String plateNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PlateStatus status = PlateStatus.ACTIVE;

    @Column(name = "token_id", nullable = false, unique = true)
    private String tokenId;

    @Column(name = "nfc_reference", nullable = false, unique = true)
    private String nfcReference;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt = Instant.now();

    @Column(name = "status_reason", columnDefinition = "text")
    private String statusReason;

    @Column(name = "status_changed_at")
    private Instant statusChangedAt;

    @Column(name = "status_changed_by")
    private UUID statusChangedBy;
}
