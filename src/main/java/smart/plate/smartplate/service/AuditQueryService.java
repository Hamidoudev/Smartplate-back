package smart.plate.smartplate.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import smart.plate.smartplate.dto.AuditDtos;
import smart.plate.smartplate.entity.AuditLog;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.repository.AuditLogRepository;
import smart.plate.smartplate.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class AuditQueryService {

    private final AuditLogRepository repository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<AuditDtos.Entry> latest() {
        List<AuditLog> logs = repository.findTop200ByOrderByCreatedAtDesc();

        Set<UUID> actorIds = logs.stream().map(AuditLog::getActorId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> names = userRepository.findAllById(actorIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getFullName));

        return logs.stream()
                .map(l -> new AuditDtos.Entry(l.getId(), l.getCreatedAt(),
                        l.getActorId() == null ? "Système" : names.getOrDefault(l.getActorId(), l.getActorId().toString()),
                        l.getAction(), l.getEntityType(), l.getEntityId(), l.getOutcome(), l.getDetails()))
                .toList();
    }
}
