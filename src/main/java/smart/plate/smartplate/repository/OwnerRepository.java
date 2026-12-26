package smart.plate.smartplate.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import smart.plate.smartplate.entity.Owner;

public interface OwnerRepository extends JpaRepository<Owner, UUID> {

    Optional<Owner> findByUser_EmailIgnoreCase(String email);

    List<Owner> findTop50ByOrderByCreatedAtDesc();

    @Query("""
            select o from Owner o
            where lower(o.firstName) like lower(concat('%', :q, '%'))
               or lower(o.lastName) like lower(concat('%', :q, '%'))
               or lower(concat(o.firstName, ' ', o.lastName)) like lower(concat('%', :q, '%'))
            order by o.createdAt desc
            """)
    List<Owner> search(@Param("q") String q, Pageable pageable);
}
