package it.mlf.fotobatch.model;

public record FolderTagUpdateResult(
        String folderPath,
        String tag,
        int taggedFiles,
        int updatedFiles
) {
}
