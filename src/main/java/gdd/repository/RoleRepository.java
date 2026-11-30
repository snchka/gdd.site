package gdd.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import gdd.entity.Role;
import gdd.entity.enums.RoleName;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(RoleName name);
}
