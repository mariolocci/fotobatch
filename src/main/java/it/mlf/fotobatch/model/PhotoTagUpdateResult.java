package it.mlf.fotobatch.model;

public record PhotoTagUpdateResult(
        String filePath,
        String tag,
        boolean updated
) {
}
