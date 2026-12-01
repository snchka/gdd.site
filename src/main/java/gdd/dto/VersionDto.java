package gdd.dto;

import java.time.Instant;

public record VersionDto(
        Long id, Long documentId, int versionNumber, String content, Long authorId, Instant createdAt
) {
}
