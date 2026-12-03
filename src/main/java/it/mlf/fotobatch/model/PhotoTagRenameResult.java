package it.mlf.fotobatch.model;

public record PhotoTagRenameResult(
        String filePath,
        String oldTag,
        String newTag,
        boolean updated
) {
}
