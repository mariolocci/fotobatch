package it.mlf.fotobatch.service;

import it.mlf.fotobatch.entity.PhotoMetadataEntity;
import it.mlf.fotobatch.model.MetadataFieldValues;
import it.mlf.fotobatch.model.TagExportPayload;
import it.mlf.fotobatch.model.TagImportResult;
import it.mlf.fotobatch.repository.PhotoMetadataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "fotobatch.cli.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:fotobatch-tag-export-service;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.search.backend.directory.type=local-heap"
})
class TagExportServiceTest {

    @Autowired
    private TagExportService tagExportService;

    @Autowired
    private FolderTagService folderTagService;

    @Autowired
    private PhotoMetadataRepository photoMetadataRepository;

    @MockBean
    private LocationLookupService locationLookupService;

    @BeforeEach
    void setUp() {
        photoMetadataRepository.deleteAll();
    }

    @Test
    void shouldExportOnlyTaggedPhotosAndBuildCsv() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        photoMetadataRepository.save(entity("/photos/events/two.jpg"));
        photoMetadataRepository.save(entity("/photos/other/three.jpg"));

        folderTagService.addTagToSingleItem("/photos/events/one.jpg", "Family Day");
        folderTagService.addTagToSingleItem("/photos/events/one.jpg", "Birthday");
        folderTagService.addTagToSingleItem("/photos/events/two.jpg", "Family Day");

        TagExportPayload payload = tagExportService.buildExportPayload();

        assertEquals(2, payload.taggedPhotos());
        assertEquals(3, payload.tagAssignments());
        assertEquals(2, payload.items().size());
        assertEquals("/photos/events/one.jpg", payload.items().get(0).filePath());

        String csv = tagExportService.toCsv(payload);
        assertTrue(csv.contains("\"/photos/events/one.jpg\",\"family day\""));
        assertTrue(csv.contains("\"/photos/events/one.jpg\",\"birthday\""));
        assertTrue(csv.contains("\"/photos/events/two.jpg\",\"family day\""));
    }

    @Test
    void shouldParseCsvAndImportTags() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        photoMetadataRepository.save(entity("/photos/events/two.jpg"));

        String csv = """
                filePath,tag
                \"/photos/events/one.jpg\",\"Family Day\"
                \"/photos/events/one.jpg\",\"Birthday\"
                \"/photos/events/missing.jpg\",\"Trip\"
                """;

        TagExportPayload payload = tagExportService.parseCsv(csv);
        TagImportResult result = tagExportService.importFromPayload(payload);

        assertEquals(2, payload.taggedPhotos());
        assertEquals(3, payload.tagAssignments());

        assertEquals(1, result.taggedPhotos());
        assertEquals(3, result.processedAssignments());
        assertEquals(2, result.updatedAssignments());
        assertEquals(1, result.skippedAssignments());
        assertEquals(1, result.missingPhotos());

        PhotoMetadataEntity one = photoMetadataRepository.findByFilePath("/photos/events/one.jpg").orElseThrow();
        assertTrue(one.getManualTagList().contains("family day"));
        assertTrue(one.getManualTagList().contains("birthday"));
    }

    @Test
    void shouldSkipExistingAssignmentsDuringImport() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        folderTagService.addTagToSingleItem("/photos/events/one.jpg", "Family Day");

        TagExportPayload payload = new TagExportPayload(
                "2026-12-02T10:00:00Z",
                1,
                2,
                java.util.List.of(new it.mlf.fotobatch.model.TagExportItem(
                        "/photos/events/one.jpg",
                        java.util.List.of("family day", "trip")))
        );

        TagImportResult result = tagExportService.importFromPayload(payload);
        assertEquals(2, result.processedAssignments());
        assertEquals(1, result.updatedAssignments());
        assertEquals(1, result.skippedAssignments());
    }

    private PhotoMetadataEntity entity(String filePath) {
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
                "jpg",
                "metadata text",
                "{}",
                fields
        );
    }
}
