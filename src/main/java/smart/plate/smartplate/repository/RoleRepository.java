package smart.plate.smartplate.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import smart.plate.smartplate.entity.Role;
import smart.plate.smartplate.enums.RoleName;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(RoleName name);
}
