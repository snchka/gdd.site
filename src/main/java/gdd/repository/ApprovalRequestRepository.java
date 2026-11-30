package gdd.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import gdd.entity.ApprovalRequest;
import gdd.entity.enums.ApprovalStatus;

import java.util.Optional;

public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, Long> {

    Optional<ApprovalRequest> findByVersionIdAndStatus(Long versionId, ApprovalStatus status);

    boolean existsByReviewerIdAndVersionDocumentProjectId(Long reviewerId, Long projectId);
}
