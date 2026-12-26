package smart.plate.smartplate.entity;

import smart.plate.smartplate.enums.PositionSource;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Position GPS. La colonne PostGIS "geom" est calculée par la base et n'est pas mappée ici. */
@Entity
@Table(name = "vehicle_positions")
@Getter
@Setter
@NoArgsConstructor
public class VehiclePosition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(name = "speed_kmh")
    private Double speedKmh;

    private Double heading;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PositionSource source = PositionSource.SIMULATED;
}
