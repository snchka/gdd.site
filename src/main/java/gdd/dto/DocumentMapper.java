package gdd.dto;

import gdd.entity.ApprovalRequest;
import gdd.entity.DesignDocument;
import gdd.entity.DocumentVersion;

public final class DocumentMapper {

    private DocumentMapper() {
    }

    public static DocumentDto toDto(DesignDocument document) {
        DesignDocument parent = document.getParent();
        return new DocumentDto(document.getId(), document.getProject().getId(),
                parent == null ? null : parent.getId(), document.getTitle(),
                document.getStatus(), document.getCreatedAt());
    }

    public static VersionDto toDto(DocumentVersion version) {
        return new VersionDto(version.getId(), version.getDocument().getId(),
                version.getVersionNumber(), version.getContent(), version.getAuthor().getId(),
                version.getCreatedAt());
    }

    public static ApprovalDto toDto(ApprovalRequest request) {
        return new ApprovalDto(request.getId(), request.getVersion().getId(),
                request.getRequestedBy().getId(), request.getReviewer().getId(),
                request.getStatus(), request.getComment(), request.getRequestedAt(), request.getDecidedAt());
    }
}
