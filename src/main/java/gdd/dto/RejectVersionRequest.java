package gdd.dto;

import jakarta.validation.constraints.NotBlank;

public record RejectVersionRequest(@NotBlank String comment) {
}
