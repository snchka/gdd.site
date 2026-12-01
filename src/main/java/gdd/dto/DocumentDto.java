package gdd.dto;

import gdd.entity.enums.DocumentStatus;

import java.time.Instant;

public record DocumentDto(
        Long id, Long projectId, Long parentId, String title, DocumentStatus status, Instant createdAt
) {
}
