package gdd.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import gdd.entity.User;
import gdd.entity.enums.RoleName;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    @EntityGraph(attributePaths = "roles")
    Optional<User> findByUsername(String username);

    Optional<User> findFirstByEnabledTrueAndIdNotAndRoles_NameOrderByIdAsc(Long excludedId, RoleName role);
}
