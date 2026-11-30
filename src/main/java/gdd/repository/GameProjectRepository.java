package gdd.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import gdd.entity.GameProject;

import java.util.Optional;

public interface GameProjectRepository extends JpaRepository<GameProject, Long> {
    boolean existsByOwnerIdAndName(Long ownerId, String name);
    Optional<GameProject> findFirstByOrderByIdAsc();
}
