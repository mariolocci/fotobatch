package it.mlf.fotobatch.model;

public record TagImportResult(
        int taggedPhotos,
        int processedAssignments,
        int updatedAssignments,
        int skippedAssignments,
        int missingPhotos
) {
}
