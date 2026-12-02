package it.mlf.fotobatch.model;

import java.util.List;

public record PhotoDeleteResult(String requestedPath,
                                int deletedFiles,
                                int deletedMetadataEntries,
                                List<String> deletedPaths) {
}
