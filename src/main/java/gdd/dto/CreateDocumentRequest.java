package gdd.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateDocumentRequest(
        @NotNull @Positive Long projectId,
        @Positive Long parentId,
        @NotBlank @Size(max = 200) String title
) {
}
