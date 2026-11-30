package gdd.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import gdd.entity.DesignDocument;

import java.util.List;
import java.util.Optional;

public interface DesignDocumentRepository extends JpaRepository<DesignDocument, Long> {

    List<DesignDocument> findByProjectId(Long projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DesignDocument d where d.id = :id")
    Optional<DesignDocument> findByIdForUpdate(@Param("id") Long id);
}
