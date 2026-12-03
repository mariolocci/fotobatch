package it.mlf.fotobatch.model;

public record FolderTagRenameResult(
        String folderPath,
        String oldTag,
        String newTag,
        int taggedFiles,
        int updatedFiles
) {
}
