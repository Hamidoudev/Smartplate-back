package smart.plate.smartplate.service;

import static smart.plate.smartplate.enums.RegistrationStatus.*;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import smart.plate.smartplate.dto.StatsResponse;
import smart.plate.smartplate.enums.PrevalidationResult;
import smart.plate.smartplate.enums.RegistrationStatus;
import smart.plate.smartplate.enums.VehicleStatus;
import smart.plate.smartplate.repository.RegistrationRepository;
import smart.plate.smartplate.repository.VehicleRepository;

@Service
@RequiredArgsConstructor
public class StatsService {

    private static final Set<RegistrationStatus> TERMINAL = EnumSet.of(APPROVED, REJECTED, CANCELLED);

    private final RegistrationRepository registrationRepository;
    private final VehicleRepository vehicleRepository;

    @Transactional(readOnly = true)
    public StatsResponse compute() {
        Map<RegistrationStatus, Long> byStatus = new EnumMap<>(RegistrationStatus.class);
        for (RegistrationStatus s : RegistrationStatus.values()) {
            byStatus.put(s, registrationRepository.countByStatus(s));
        }
        return new StatsResponse(
                vehicleRepository.countByStatus(VehicleStatus.REGISTERED),
                registrationRepository.countByStatusNotIn(TERMINAL),
                registrationRepository.countByPrevalidationResult(PrevalidationResult.COMPLETE),
                byStatus.get(APPROVED),
                byStatus);
    }
}
