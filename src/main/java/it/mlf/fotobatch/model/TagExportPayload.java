package it.mlf.fotobatch.model;

import java.util.List;

public record TagExportPayload(
        String exportedAt,
        int taggedPhotos,
        int tagAssignments,
        List<TagExportItem> items
) {
}
