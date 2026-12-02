package it.mlf.fotobatch.service;

import it.mlf.fotobatch.entity.PhotoMetadataEntity;
import it.mlf.fotobatch.model.FolderTagUpdateResult;
import it.mlf.fotobatch.model.PhotoTagUpdateResult;
import it.mlf.fotobatch.repository.PhotoMetadataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Log4j2
public class FolderTagService {

    private final PhotoMetadataRepository photoMetadataRepository;

    @Transactional
    public FolderTagUpdateResult addTagToFolderOfItem(String filePath, String tag) {
        String normalizedPath = normalizePath(filePath);
        String normalizedTag = normalizeTag(tag);

        PhotoMetadataEntity selected = photoMetadataRepository.findByFilePath(normalizedPath)
                .orElseThrow(() -> new IllegalArgumentException("Photo not found: " + normalizedPath));

        Path parent = Path.of(selected.getFilePath()).getParent();
        if (parent == null) {
            throw new IllegalArgumentException("Cannot tag root-level file without parent folder: " + normalizedPath);
        }

        String folderPrefix = parent.toString();
        List<PhotoMetadataEntity> sameFolderCandidates = new ArrayList<>(
                photoMetadataRepository.findAllByFilePathStartingWith(folderPrefix));

        // Ensure the selected file is included even if path separators differ in legacy records.
        if (sameFolderCandidates.stream().noneMatch(entity -> entity.getFilePath().equals(selected.getFilePath()))) {
            sameFolderCandidates.add(selected);
        }

        List<PhotoMetadataEntity> sameFolder = sameFolderCandidates.stream()
                .filter(entity -> belongsToParentFolder(entity.getFilePath(), parent))
                .toList();

        int updatedFiles = 0;
        for (PhotoMetadataEntity entity : sameFolder) {
            if (entity.addManualTag(normalizedTag)) {
                updatedFiles++;
            }
        }

        log.info("Applied tag '{}' to folder '{}' taggedFiles={} updatedFiles={}",
                normalizedTag,
                parent,
                sameFolder.size(),
                updatedFiles);

        return new FolderTagUpdateResult(parent.toString(), normalizedTag, sameFolder.size(), updatedFiles);
    }

    @Transactional
    public PhotoTagUpdateResult addTagToSingleItem(String filePath, String tag) {
        String normalizedPath = normalizePath(filePath);
        String normalizedTag = normalizeTag(tag);

        PhotoMetadataEntity selected = photoMetadataRepository.findByFilePath(normalizedPath)
                .orElseThrow(() -> new IllegalArgumentException("Photo not found: " + normalizedPath));

        boolean updated = selected.addManualTag(normalizedTag);
        log.info("Applied single-photo tag '{}' to '{}' updated={}", normalizedTag, selected.getFilePath(), updated);
        return new PhotoTagUpdateResult(selected.getFilePath(), normalizedTag, updated);
    }

    private boolean belongsToParentFolder(String filePath, Path parent) {
        try {
            Path fileParent = Path.of(filePath).getParent();
            return fileParent != null && fileParent.equals(parent);
        } catch (Exception ex) {
            return false;
        }
    }

    private String normalizePath(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("path must not be blank");
        }
        return value.trim();
    }

    private String normalizeTag(String value) {
        if (value == null) {
            throw new IllegalArgumentException("tag must not be blank");
        }
        String normalized = value.trim().replaceAll("\\s+", " ");
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("tag must not be blank");
        }
        return normalized;
    }
}
