package it.mlf.fotobatch.service;

import it.mlf.fotobatch.entity.PhotoMetadataEntity;
import it.mlf.fotobatch.model.FolderTagRenameResult;
import it.mlf.fotobatch.model.FolderTagUpdateResult;
import it.mlf.fotobatch.model.PhotoTagRenameResult;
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
        String normalizedTag = normalizeTag(tag);
        FolderSelection selection = resolveFolderSelection(filePath);

        int updatedFiles = 0;
        for (PhotoMetadataEntity entity : selection.sameFolder()) {
            if (entity.addManualTag(normalizedTag)) {
                updatedFiles++;
            }
        }

        log.info("Applied tag '{}' to folder '{}' taggedFiles={} updatedFiles={}",
                normalizedTag,
                selection.parent(),
                selection.sameFolder().size(),
                updatedFiles);

        return new FolderTagUpdateResult(selection.parent().toString(), normalizedTag, selection.sameFolder().size(), updatedFiles);
    }

    @Transactional
    public FolderTagUpdateResult removeTagFromFolderOfItem(String filePath, String tag) {
        String normalizedTag = normalizeTag(tag);
        FolderSelection selection = resolveFolderSelection(filePath);

        int updatedFiles = 0;
        for (PhotoMetadataEntity entity : selection.sameFolder()) {
            if (entity.removeManualTag(normalizedTag)) {
                updatedFiles++;
            }
        }

        log.info("Removed tag '{}' from folder '{}' taggedFiles={} updatedFiles={}",
                normalizedTag,
                selection.parent(),
                selection.sameFolder().size(),
                updatedFiles);

        return new FolderTagUpdateResult(selection.parent().toString(), normalizedTag, selection.sameFolder().size(), updatedFiles);
    }

    @Transactional
    public FolderTagRenameResult renameTagInFolderOfItem(String filePath, String oldTag, String newTag) {
        String normalizedOldTag = normalizeTag(oldTag);
        String normalizedNewTag = normalizeTag(newTag);
        FolderSelection selection = resolveFolderSelection(filePath);

        int updatedFiles = 0;
        for (PhotoMetadataEntity entity : selection.sameFolder()) {
            if (entity.renameManualTag(normalizedOldTag, normalizedNewTag)) {
                updatedFiles++;
            }
        }

        log.info("Renamed tag '{}' -> '{}' in folder '{}' taggedFiles={} updatedFiles={}",
                normalizedOldTag,
                normalizedNewTag,
                selection.parent(),
                selection.sameFolder().size(),
                updatedFiles);

        return new FolderTagRenameResult(
                selection.parent().toString(),
                normalizedOldTag,
                normalizedNewTag,
                selection.sameFolder().size(),
                updatedFiles
        );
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

    @Transactional
    public PhotoTagUpdateResult removeTagFromSingleItem(String filePath, String tag) {
        String normalizedPath = normalizePath(filePath);
        String normalizedTag = normalizeTag(tag);

        PhotoMetadataEntity selected = photoMetadataRepository.findByFilePath(normalizedPath)
                .orElseThrow(() -> new IllegalArgumentException("Photo not found: " + normalizedPath));

        boolean updated = selected.removeManualTag(normalizedTag);
        log.info("Removed single-photo tag '{}' from '{}' updated={}", normalizedTag, selected.getFilePath(), updated);
        return new PhotoTagUpdateResult(selected.getFilePath(), normalizedTag, updated);
    }

    @Transactional
    public PhotoTagRenameResult renameTagInSingleItem(String filePath, String oldTag, String newTag) {
        String normalizedPath = normalizePath(filePath);
        String normalizedOldTag = normalizeTag(oldTag);
        String normalizedNewTag = normalizeTag(newTag);

        PhotoMetadataEntity selected = photoMetadataRepository.findByFilePath(normalizedPath)
                .orElseThrow(() -> new IllegalArgumentException("Photo not found: " + normalizedPath));

        boolean updated = selected.renameManualTag(normalizedOldTag, normalizedNewTag);
        log.info("Renamed single-photo tag '{}' -> '{}' on '{}' updated={}",
                normalizedOldTag,
                normalizedNewTag,
                selected.getFilePath(),
                updated);

        return new PhotoTagRenameResult(selected.getFilePath(), normalizedOldTag, normalizedNewTag, updated);
    }

    private FolderSelection resolveFolderSelection(String filePath) {
        String normalizedPath = normalizePath(filePath);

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

        return new FolderSelection(parent, sameFolder);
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

    private record FolderSelection(Path parent, List<PhotoMetadataEntity> sameFolder) {
    }
}
