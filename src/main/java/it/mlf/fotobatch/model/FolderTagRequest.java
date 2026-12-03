package it.mlf.fotobatch.model;

import jakarta.validation.constraints.NotBlank;

public record FolderTagRequest(
        @NotBlank String path,
        @NotBlank String tag
) {
}
