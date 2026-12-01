package gdd.dto;

import gdd.entity.enums.ApprovalStatus;

import java.time.Instant;

public record ApprovalDto(
        Long id, Long versionId, Long requestedById, Long reviewerId, ApprovalStatus status,
        String comment, Instant requestedAt, Instant decidedAt
) {
}
