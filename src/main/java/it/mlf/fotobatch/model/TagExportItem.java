package it.mlf.fotobatch.model;

import java.util.List;

public record TagExportItem(
        String filePath,
        List<String> tags
) {
}
