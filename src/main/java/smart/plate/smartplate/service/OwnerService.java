package smart.plate.smartplate.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.OwnerDtos;
import smart.plate.smartplate.entity.Owner;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.repository.OwnerRepository;
import smart.plate.smartplate.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class OwnerService {

    private final OwnerRepository ownerRepository;
    private final UserRepository userRepository;
    private final AuditService audit;

    /** Crée un propriétaire sans compte en ligne (enregistrement au guichet). */
    @Transactional
    public OwnerDtos.Response createAtCounter(String agentEmail, OwnerDtos.CreateRequest req) {
        UserAccount agent = userRepository.findByEmailIgnoreCase(agentEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        Owner owner = new Owner();
        owner.setFirstName(req.firstName().trim());
        owner.setLastName(req.lastName().trim());
        owner.setPhone(req.phone());
        owner.setAddress(req.address());
        ownerRepository.save(owner);

        audit.record(agent.getId(), "OWNER_CREATED_AT_COUNTER", "OWNER", owner.getId().toString(), "SUCCESS", null);
        return OwnerDtos.Response.from(owner);
    }

    @Transactional(readOnly = true)
    public List<OwnerDtos.Response> search(String q) {
        List<Owner> owners = (q == null || q.isBlank())
                ? ownerRepository.findTop50ByOrderByCreatedAtDesc()
                : ownerRepository.search(q.trim(), PageRequest.of(0, 50));
        return owners.stream().map(OwnerDtos.Response::from).toList();
    }
}
