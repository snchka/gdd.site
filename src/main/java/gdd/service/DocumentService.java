package gdd.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import gdd.dto.ApprovalDto;
import gdd.dto.CreateDocumentRequest;
import gdd.dto.DocumentDto;
import gdd.dto.DocumentMapper;
import gdd.dto.VersionDto;
import gdd.entity.ApprovalRequest;
import gdd.entity.DesignDocument;
import gdd.entity.DocumentVersion;
import gdd.entity.GameProject;
import gdd.entity.User;
import gdd.entity.enums.ApprovalStatus;
import gdd.entity.enums.DocumentStatus;
import gdd.entity.enums.RoleName;
import gdd.exception.InvalidStatusTransitionException;
import gdd.exception.NotFoundException;
import gdd.repository.ApprovalRequestRepository;
import gdd.repository.DesignDocumentRepository;
import gdd.repository.DocumentVersionRepository;
import gdd.repository.GameProjectRepository;
import gdd.repository.UserRepository;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentService {

    private static final Set<DocumentStatus> VERSION_CREATABLE = EnumSet.of(
            DocumentStatus.DRAFT, DocumentStatus.REJECTED, DocumentStatus.APPROVED);

    private final DesignDocumentRepository documents;
    private final DocumentVersionRepository versions;
    private final ApprovalRequestRepository approvals;
    private final GameProjectRepository projects;
    private final UserRepository users;
    private final UserService userService;

    public Long getDefaultProjectId() {
        return projects.findFirstByOrderByIdAsc()
                .map(GameProject::getId)
                .orElseThrow(() -> new NotFoundException("Сначала нужен игровой проект. Обратитесь к администратору."));
    }

    @Transactional
    public DocumentDto createDocument(CreateDocumentRequest dto, User author) {
        requireDesigner(author);

        GameProject project = projects.findById(dto.projectId())
                .orElseThrow(() -> new NotFoundException("Проект не найден"));
        DesignDocument parent = null;
        if (dto.parentId() != null) {
            parent = requireDocument(dto.parentId());
            if (!project.getId().equals(parent.getProject().getId())) {
                throw new IllegalArgumentException("Родительский документ должен принадлежать тому же проекту");
            }
        }

        DesignDocument document = DesignDocument.builder()
                .project(project)
                .author(author)
                .parent(parent)
                .title(dto.title())
                .build();
        return DocumentMapper.toDto(documents.save(document));
    }

    public List<DocumentDto> getDocuments(Long projectId) {
        List<DesignDocument> result = projectId == null
                ? documents.findAll()
                : documents.findByProjectId(projectId);
        return result.stream().map(DocumentMapper::toDto).toList();
    }

    public DocumentDto getDocument(Long id) {
        return DocumentMapper.toDto(requireDocument(id));
    }

    public List<VersionDto> getVersionsByDocument(Long documentId) {
        User currentUser = userService.getCurrentUser();
        DesignDocument document = requireDocument(documentId);
        if (!isAdmin(currentUser) && !documentAuthorId(document).equals(currentUser.getId())
                && !isProjectReviewer(document.getProject().getId(), currentUser)) {
            throw new AccessDeniedException("У вас нет прав для выполнения этого действия");
        }

        return versions.findByDocumentIdOrderByVersionNumberDesc(documentId).stream()
                .map(DocumentMapper::toDto)
                .toList();
    }

    @Transactional
    public VersionDto createNewVersion(Long docId, String content, User author) {
        requireDesigner(author);

        DesignDocument document = lockDocument(docId);
        if (!isAdmin(author) && !documentAuthorId(document).equals(author.getId())) {
            throw new AccessDeniedException("У вас нет прав для выполнения этого действия");
        }
        if (!VERSION_CREATABLE.contains(document.getStatus())) {
            throw new InvalidStatusTransitionException(statusMessage(document.getStatus()));
        }

        int versionNumber = versions.findTopByDocumentIdOrderByVersionNumberDesc(docId)
                .map(version -> version.getVersionNumber() + 1)
                .orElse(1);
        DocumentVersion version = DocumentVersion.builder()
                .document(document)
                .author(author)
                .versionNumber(versionNumber)
                .content(content)
                .build();
        document.setStatus(DocumentStatus.DRAFT);
        return DocumentMapper.toDto(versions.save(version));
    }

    @Transactional
    public ApprovalDto sendToReview(Long versionId) {
        User author = userService.getCurrentUser();
        requireDesigner(author);

        DesignDocument document = lockDocumentForVersion(versionId);
        DocumentVersion version = requireLatestVersion(document, versionId);
        boolean administrator = isAdmin(author);
        if (!administrator && !version.getAuthor().getId().equals(author.getId())) {
            throw new AccessDeniedException("У вас нет прав для выполнения этого действия");
        }
        requireStatus(document, DocumentStatus.DRAFT);

        User reviewer = users.findFirstByEnabledTrueAndIdNotAndRoles_NameOrderByIdAsc(
                        author.getId(), RoleName.ROLE_REVIEWER)
                .or(() -> users.findFirstByEnabledTrueAndIdNotAndRoles_NameOrderByIdAsc(
                        author.getId(), RoleName.ROLE_ADMIN))
                .or(() -> administrator ? Optional.of(author) : Optional.empty())
                .orElseThrow(() -> new InvalidStatusTransitionException("Сейчас некому согласовать документ. Попробуйте позже."));

        ApprovalRequest approval = ApprovalRequest.builder()
                .version(version)
                .requestedBy(author)
                .reviewer(reviewer)
                .build();
        document.setStatus(DocumentStatus.ON_REVIEW);
        return DocumentMapper.toDto(approvals.save(approval));
    }

    @Transactional
    public ApprovalDto approve(Long versionId, User reviewer) {
        return decide(versionId, reviewer, ApprovalStatus.APPROVED, DocumentStatus.APPROVED, null);
    }

    @Transactional
    public ApprovalDto reject(Long versionId, User reviewer, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("Пожалуйста, укажите причину отклонения");
        }
        return decide(versionId, reviewer, ApprovalStatus.REJECTED, DocumentStatus.REJECTED, comment);
    }

    private ApprovalDto decide(Long versionId, User reviewer, ApprovalStatus approvalStatus,
                               DocumentStatus documentStatus, String comment) {
        DesignDocument document = lockDocumentForVersion(versionId);
        requireLatestVersion(document, versionId);
        requireStatus(document, DocumentStatus.ON_REVIEW);

        ApprovalRequest approval = approvals.findByVersionIdAndStatus(versionId, ApprovalStatus.PENDING)
                .orElseThrow(() -> new InvalidStatusTransitionException("Для этой версии нет активного согласования."));
        if (!isAdmin(reviewer) && !approval.getReviewer().getId().equals(reviewer.getId())) {
            throw new AccessDeniedException("У вас нет прав для выполнения этого действия");
        }

        approval.setStatus(approvalStatus);
        approval.setComment(comment);
        approval.setDecidedBy(reviewer);
        approval.setDecidedAt(Instant.now());
        document.setStatus(documentStatus);
        return DocumentMapper.toDto(approval);
    }

    private DesignDocument requireDocument(Long id) {
        return documents.findById(id)
                .orElseThrow(() -> new NotFoundException("Документ не найден"));
    }

    private Long documentAuthorId(DesignDocument document) {
        if (document.getAuthor() != null) {
            return document.getAuthor().getId();
        }

        return versions.findFirstByDocumentIdOrderByVersionNumberAsc(document.getId())
                .map(version -> version.getAuthor().getId())
                .orElseGet(() -> document.getProject().getOwner().getId());
    }

    private boolean isProjectReviewer(Long projectId, User user) {
        return hasRole(user, RoleName.ROLE_REVIEWER)
                && approvals.existsByReviewerIdAndVersionDocumentProjectId(user.getId(), projectId);
    }

    private DesignDocument lockDocument(Long id) {
        return documents.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Документ не найден"));
    }

    private DesignDocument lockDocumentForVersion(Long versionId) {
        Long documentId = versions.findDocumentIdByVersionId(versionId)
                .orElseThrow(() -> new NotFoundException("Версия не найдена"));
        return lockDocument(documentId);
    }

    private DocumentVersion requireLatestVersion(DesignDocument document, Long versionId) {
        return versions.findTopByDocumentIdOrderByVersionNumberDesc(document.getId())
                .filter(version -> version.getId().equals(versionId))
                .orElseThrow(() -> new InvalidStatusTransitionException(
                        "Согласовать можно только последнюю версию документа"));
    }

    private void requireStatus(DesignDocument document, DocumentStatus expected) {
        if (document.getStatus() != expected) {
            throw new InvalidStatusTransitionException(statusMessage(document.getStatus()));
        }
    }

    private String statusMessage(DocumentStatus status) {
        return switch (status) {
            case DRAFT -> "Сначала отправьте документ на согласование.";
            case ON_REVIEW -> "Документ уже находится на согласовании";
            case APPROVED -> "Документ уже согласован!";
            case REJECTED -> "Эта версия отклонена. Создайте новую версию с исправлениями";
            case ARCHIVED -> "Документ находится в архиве.";
        };
    }

    private void requireDesigner(User author) {
        if (!author.isEnabled() || (!hasRole(author, RoleName.ROLE_GAME_DESIGNER) && !isAdmin(author))) {
            throw new AccessDeniedException("У вас нет прав для выполнения этого действия");
        }
    }

    private boolean isAdmin(User user) {
        return hasRole(user, RoleName.ROLE_ADMIN);
    }

    private boolean hasRole(User user, RoleName roleName) {
        return user.getRoles().stream().anyMatch(role -> role.getName() == roleName);
    }
}
