package gdd.dto;

import jakarta.validation.constraints.NotNull;

public record CreateVersionRequest(@NotNull String content) {
}
