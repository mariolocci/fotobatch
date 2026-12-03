package it.mlf.fotobatch.service;

import it.mlf.fotobatch.entity.PhotoMetadataEntity;
import it.mlf.fotobatch.model.MetadataFieldValues;
import it.mlf.fotobatch.model.PhotoDeleteResult;
import it.mlf.fotobatch.repository.PhotoMetadataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "fotobatch.cli.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:fotobatch-photo-delete-service;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.search.backend.directory.type=local-heap"
})
class PhotoDeleteServiceTest {

    @TempDir
    Path tempDir;

    @Autowired
    private PhotoDeleteService photoDeleteService;

    @Autowired
    private PhotoMetadataRepository photoMetadataRepository;

    @MockBean
    private LocationLookupService locationLookupService;

    @BeforeEach
    void setUp() {
        photoMetadataRepository.deleteAll();
    }

    @Test
    void shouldDeleteSelectedPhotoAndLinkedDngJpegVariantsInSameFolder() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("set1"));
        Path jpeg = folder.resolve("shot01.jpg");
        Path dng = folder.resolve("shot01.dng");
        Path jpegAlt = folder.resolve("shot01.jpeg");
        Path other = folder.resolve("shot02.jpg");
        Path sameNameOtherFolder = Files.createDirectories(tempDir.resolve("set2")).resolve("shot01.jpg");

        Files.writeString(jpeg, "jpeg");
        Files.writeString(dng, "dng");
        Files.writeString(jpegAlt, "jpeg-alt");
        Files.writeString(other, "other");
        Files.writeString(sameNameOtherFolder, "other-folder");

        photoMetadataRepository.save(entity(jpeg.toString(), "jpg"));
        photoMetadataRepository.save(entity(dng.toString(), "dng"));
        photoMetadataRepository.save(entity(other.toString(), "jpg"));
        photoMetadataRepository.save(entity(sameNameOtherFolder.toString(), "jpg"));

        PhotoDeleteResult result = photoDeleteService.deletePhotoAndCompanions(jpeg.toString());

        assertEquals(jpeg.toString(), result.requestedPath());
        assertEquals(3, result.deletedFiles());
        assertEquals(2, result.deletedMetadataEntries());
        assertEquals(3, result.deletedPaths().size());

        assertFalse(Files.exists(jpeg));
        assertFalse(Files.exists(dng));
        assertFalse(Files.exists(jpegAlt));

        assertTrue(Files.exists(other));
        assertTrue(Files.exists(sameNameOtherFolder));

        assertTrue(photoMetadataRepository.findByFilePath(jpeg.toString()).isEmpty());
        assertTrue(photoMetadataRepository.findByFilePath(dng.toString()).isEmpty());
        assertTrue(photoMetadataRepository.findByFilePath(other.toString()).isPresent());
        assertTrue(photoMetadataRepository.findByFilePath(sameNameOtherFolder.toString()).isPresent());
    }

    @Test
    void shouldRejectMissingPhotoPath() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> photoDeleteService.deletePhotoAndCompanions("/not/found.jpg"));
        assertTrue(ex.getMessage().contains("Photo not found"));
    }

    private PhotoMetadataEntity entity(String filePath, String extension) {
        MetadataFieldValues fields = new MetadataFieldValues(
                "title",
                "description",
                "cameraMake",
                "cameraModel",
                "lensModel",
                "2024:05:12 10:11:12",
                "05",
                "2024",
                "100",
                "f/2.8",
                "1/125",
                "35mm",
                null,
                null,
                "keywords",
                "artist",
                null,
                "software"
        );
        return new PhotoMetadataEntity(
                filePath,
                "hash-" + filePath.hashCode(),
                extension,
                "metadata text",
                "{}",
                fields
        );
    }
}
