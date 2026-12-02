package it.mlf.fotobatch.service;

import it.mlf.fotobatch.entity.PhotoMetadataEntity;
import it.mlf.fotobatch.model.PhotoDeleteResult;
import it.mlf.fotobatch.repository.PhotoMetadataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Log4j2
public class PhotoDeleteService {

    private static final Set<String> LINKED_EXTENSIONS = Set.of("dng", "jpg", "jpeg");

    private final PhotoMetadataRepository photoMetadataRepository;

    @Transactional
    public PhotoDeleteResult deletePhotoAndCompanions(String filePath) {
        String normalizedPath = normalizePath(filePath);

        PhotoMetadataEntity selected = photoMetadataRepository.findByFilePath(normalizedPath)
                .orElseThrow(() -> new IllegalArgumentException("Photo not found: " + normalizedPath));

        Path selectedPath = Path.of(selected.getFilePath());
        Path parent = selectedPath.getParent();
        if (parent == null) {
            throw new IllegalArgumentException("Cannot delete root-level file without parent folder: " + normalizedPath);
        }

        String baseName = extractBaseName(selectedPath.getFileName() != null ? selectedPath.getFileName().toString() : "");
        if (baseName.isBlank()) {
            throw new IllegalArgumentException("Unable to resolve file name for path: " + normalizedPath);
        }

        Set<String> candidatePaths = new LinkedHashSet<>();
        candidatePaths.add(selectedPath.toString());

        // Include indexed siblings with same basename and compatible extensions.
        for (PhotoMetadataEntity entity : photoMetadataRepository.findAllByFilePathStartingWith(parent.toString())) {
            if (isLinkedVariant(entity.getFilePath(), parent, baseName)) {
                candidatePaths.add(entity.getFilePath());
            }
        }

        // Include on-disk siblings even if they are not currently indexed.
        try (var stream = Files.list(parent)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> isLinkedVariant(path.toString(), parent, baseName))
                    .map(Path::toString)
                    .forEach(candidatePaths::add);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to inspect folder for linked files: " + parent, ex);
        }

        int deletedFiles = 0;
        List<String> deletedPaths = new ArrayList<>();
        for (String candidatePath : candidatePaths) {
            Path path = Path.of(candidatePath);
            try {
                if (Files.deleteIfExists(path)) {
                    deletedFiles++;
                    deletedPaths.add(path.toString());
                }
            } catch (IOException ex) {
                throw new IllegalStateException("Unable to delete file: " + path, ex);
            }
        }

        List<PhotoMetadataEntity> metadataToDelete = candidatePaths.stream()
                .map(photoMetadataRepository::findByFilePath)
                .flatMap(java.util.Optional::stream)
                .toList();
        photoMetadataRepository.deleteAll(metadataToDelete);

        log.info("Deleted photo group requestedPath={} deletedFiles={} deletedMetadataEntries={} candidates={}",
                normalizedPath,
                deletedFiles,
                metadataToDelete.size(),
                candidatePaths.size());

        return new PhotoDeleteResult(normalizedPath, deletedFiles, metadataToDelete.size(), deletedPaths);
    }

    private String normalizePath(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("path must not be blank");
        }
        return value.trim();
    }

    private boolean isLinkedVariant(String rawPath, Path expectedParent, String expectedBaseName) {
        try {
            Path path = Path.of(rawPath);
            Path fileName = path.getFileName();
            Path parent = path.getParent();
            if (fileName == null || parent == null || !parent.equals(expectedParent)) {
                return false;
            }

            String filename = fileName.toString();
            String baseName = extractBaseName(filename);
            String extension = extractExtension(filename);

            return expectedBaseName.equals(baseName) && LINKED_EXTENSIONS.contains(extension);
        } catch (Exception ex) {
            return false;
        }
    }

    private String extractBaseName(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot <= 0) {
            return "";
        }
        return filename.substring(0, dot);
    }

    private String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
