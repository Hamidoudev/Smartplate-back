package smart.plate.smartplate.service;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import smart.plate.smartplate.dto.VehicleDtos;
import smart.plate.smartplate.entity.Owner;
import smart.plate.smartplate.entity.UserAccount;
import smart.plate.smartplate.entity.Vehicle;
import smart.plate.smartplate.enums.RegistrationStatus;
import smart.plate.smartplate.enums.VehicleStatus;
import smart.plate.smartplate.repository.OwnerRepository;
import smart.plate.smartplate.repository.RegistrationRepository;
import smart.plate.smartplate.repository.UserRepository;
import smart.plate.smartplate.repository.VehicleRepository;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final OwnerRepository ownerRepository;
    private final UserRepository userRepository;
    private final RegistrationRepository registrationRepository;
    private final AuditService audit;

    /** Un propriétaire ajoute un véhicule à son propre compte. */
    @Transactional
    public VehicleDtos.Response create(String ownerEmail, VehicleDtos.Request req) {
        Owner owner = ownerRepository.findByUser_EmailIgnoreCase(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Profil propriétaire introuvable"));
        return save(owner, req, owner.getUser().getId());
    }

    /** Un agent au guichet ajoute un véhicule pour un propriétaire donné. */
    @Transactional
    public VehicleDtos.Response createForOwner(String agentEmail, VehicleDtos.Request req) {
        if (req.ownerId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ownerId est obligatoire");
        }
        Owner owner = ownerRepository.findById(req.ownerId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Propriétaire introuvable"));
        UserAccount agent = userRepository.findByEmailIgnoreCase(agentEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return save(owner, req, agent.getId());
    }

    private VehicleDtos.Response save(Owner owner, VehicleDtos.Request req, UUID actorId) {
        String vin = req.vin().trim().toUpperCase();
        if (vehicleRepository.existsByVinIgnoreCase(vin)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un véhicule avec ce VIN existe déjà");
        }

        Vehicle v = new Vehicle();
        v.setOwner(owner);
        v.setBrand(req.brand().trim());
        v.setModel(req.model().trim());
        v.setCategory(req.category());
        v.setColor(req.color());
        v.setManufactureYear(req.manufactureYear());
        v.setVin(vin);
        vehicleRepository.save(v);

        audit.record(actorId, "VEHICLE_CREATED", "VEHICLE", v.getId().toString(), "SUCCESS", null);
        return VehicleDtos.Response.from(v);
    }

    /** Un propriétaire corrige son véhicule (tant qu'il n'est pas immatriculé ni en cours d'examen). */
    @Transactional
    public VehicleDtos.Response update(String ownerEmail, UUID id, VehicleDtos.Request req) {
        Vehicle v = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ressource introuvable"));
        UserAccount account = v.getOwner().getUser();
        if (account == null || !account.getEmail().equalsIgnoreCase(ownerEmail)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ressource introuvable");
        }
        return apply(v, req, account.getId());
    }

    /** Un agent corrige un véhicule au guichet. */
    @Transactional
    public VehicleDtos.Response updateAsAgent(String agentEmail, UUID id, VehicleDtos.Request req) {
        Vehicle v = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ressource introuvable"));
        UserAccount agent = userRepository.findByEmailIgnoreCase(agentEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return apply(v, req, agent.getId());
    }

    private VehicleDtos.Response apply(Vehicle v, VehicleDtos.Request req, UUID actorId) {
        if (v.getStatus() != VehicleStatus.PENDING_REGISTRATION) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un véhicule immatriculé ne peut plus être modifié");
        }
        boolean underReview = registrationRepository.existsByVehicle_IdAndStatusIn(v.getId(),
                EnumSet.of(RegistrationStatus.SUBMITTED, RegistrationStatus.AI_PROCESSING,
                        RegistrationStatus.PENDING_ADMIN_REVIEW));
        if (underReview) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un dossier est en cours d'examen pour ce véhicule");
        }
        String vin = req.vin().trim().toUpperCase();
        if (!vin.equalsIgnoreCase(v.getVin()) && vehicleRepository.existsByVinIgnoreCase(vin)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un véhicule avec ce VIN existe déjà");
        }
        v.setBrand(req.brand().trim());
        v.setModel(req.model().trim());
        v.setCategory(req.category());
        v.setColor(req.color());
        v.setManufactureYear(req.manufactureYear());
        v.setVin(vin);
        audit.record(actorId, "VEHICLE_UPDATED", "VEHICLE", v.getId().toString(), "SUCCESS", null);
        return VehicleDtos.Response.from(v);
    }

    @Transactional(readOnly = true)
    public List<VehicleDtos.Response> listMine(String ownerEmail) {
        return vehicleRepository.findByOwner_User_EmailIgnoreCaseOrderByCreatedAtDesc(ownerEmail).stream()
                .map(VehicleDtos.Response::from)
                .toList();
    }

    /** Recherche par VIN, marque, modèle ou nom du propriétaire (sans filtre : les 100 plus récents). */
    @Transactional(readOnly = true)
    public List<VehicleDtos.Response> search(String q) {
        List<Vehicle> vehicles = (q == null || q.isBlank())
                ? vehicleRepository.findTop100ByOrderByCreatedAtDesc()
                : vehicleRepository.search(q.trim(), PageRequest.of(0, 100));
        return vehicles.stream().map(VehicleDtos.Response::from).toList();
    }
}
