package it.mlf.fotobatch.model;

import jakarta.validation.constraints.NotBlank;

public record TagRenameRequest(
        @NotBlank String path,
        @NotBlank String tag,
        @NotBlank String newTag
) {
}
