package gdd.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import gdd.entity.DocumentVersion;

import java.util.List;
import java.util.Optional;

public interface DocumentVersionRepository extends JpaRepository<DocumentVersion, Long> {

    List<DocumentVersion> findByDocumentIdOrderByVersionNumberDesc(Long documentId);

    Optional<DocumentVersion> findTopByDocumentIdOrderByVersionNumberDesc(Long documentId);

    Optional<DocumentVersion> findFirstByDocumentIdOrderByVersionNumberAsc(Long documentId);

    @Query("select v.document.id from DocumentVersion v where v.id = :versionId")
    Optional<Long> findDocumentIdByVersionId(@Param("versionId") Long versionId);
}
