package smart.plate.smartplate.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.AnomalyDtos;
import smart.plate.smartplate.entity.AnomalyReport;
import smart.plate.smartplate.entity.Plate;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.enums.AnomalyStatus;
import smart.plate.smartplate.repository.AnomalyRepository;
import smart.plate.smartplate.repository.PlateRepository;
import smart.plate.smartplate.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class AnomalyService {

    private final AnomalyRepository anomalyRepository;
    private final PlateRepository plateRepository;
    private final UserRepository userRepository;
    private final AuditService audit;

    @Transactional
    public AnomalyDtos.Response report(String agentEmail, AnomalyDtos.ReportRequest req) {
        UserAccount agent = userByEmail(agentEmail);

        AnomalyReport r = new AnomalyReport();
        r.setReportedBy(agent.getId());
        r.setType(req.type());
        r.setNote(req.note());
        if (req.plateId() != null) {
            Plate p = plateRepository.findById(req.plateId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plaque introuvable"));
            Vehicle v = p.getVehicle();
            r.setPlateId(p.getId());
            r.setPlateNumber(p.getPlateNumber());
            r.setVehicleLabel(v.getBrand() + " " + v.getModel());
        }
        anomalyRepository.save(r);
        audit.record(agent.getId(), "ANOMALY_REPORTED", "ANOMALY", r.getId().toString(), "SUCCESS", "type=" + req.type());
        return view(r, Map.of(agent.getId(), agent.getFullName()));
    }

    @Transactional(readOnly = true)
    public List<AnomalyDtos.Response> mine(String agentEmail) {
        UserAccount agent = userByEmail(agentEmail);
        return views(anomalyRepository.findByReportedByOrderByCreatedAtDesc(agent.getId()));
    }

    @Transactional(readOnly = true)
    public List<AnomalyDtos.Response> list(AnomalyStatus status) {
        return views(status == null ? anomalyRepository.findTop200ByOrderByCreatedAtDesc()
                : anomalyRepository.findByStatusOrderByCreatedAtDesc(status));
    }

    @Transactional
    public AnomalyDtos.Response close(UUID id, String adminEmail) {
        AnomalyReport r = anomalyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Signalement introuvable"));
        if (r.getStatus() == AnomalyStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Signalement déjà clôturé");
        }
        UserAccount admin = userByEmail(adminEmail);
        r.setStatus(AnomalyStatus.CLOSED);
        r.setClosedAt(java.time.Instant.now());
        r.setClosedBy(admin.getId());
        audit.record(admin.getId(), "ANOMALY_CLOSED", "ANOMALY", r.getId().toString(), "SUCCESS", null);
        return views(List.of(r)).get(0);
    }

    private List<AnomalyDtos.Response> views(List<AnomalyReport> reports) {
        Set<UUID> ids = reports.stream().map(AnomalyReport::getReportedBy).collect(Collectors.toSet());
        Map<UUID, String> names = userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getFullName));
        return reports.stream().map(r -> view(r, names)).toList();
    }

    private AnomalyDtos.Response view(AnomalyReport r, Map<UUID, String> names) {
        return new AnomalyDtos.Response(r.getId(), r.getPlateNumber(), r.getVehicleLabel(),
                names.getOrDefault(r.getReportedBy(), "—"), r.getType(), r.getNote(), r.getStatus(),
                r.getCreatedAt(), r.getClosedAt());
    }

    private UserAccount userByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
}
