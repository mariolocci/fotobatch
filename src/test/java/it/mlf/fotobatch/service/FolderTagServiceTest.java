package it.mlf.fotobatch.service;

import it.mlf.fotobatch.entity.PhotoMetadataEntity;
import it.mlf.fotobatch.model.FolderTagRenameResult;
import it.mlf.fotobatch.model.FolderTagUpdateResult;
import it.mlf.fotobatch.model.MetadataFieldValues;
import it.mlf.fotobatch.model.PhotoTagRenameResult;
import it.mlf.fotobatch.model.PhotoTagUpdateResult;
import it.mlf.fotobatch.repository.PhotoMetadataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "fotobatch.cli.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:fotobatch-folder-tag-service;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.search.backend.directory.type=local-heap"
})
class FolderTagServiceTest {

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
    void shouldApplyTagOnlyToDirectParentFolder() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        photoMetadataRepository.save(entity("/photos/events/two.jpg"));
        photoMetadataRepository.save(entity("/photos/events/nested/three.jpg"));
        photoMetadataRepository.save(entity("/photos/other/four.jpg"));

        FolderTagUpdateResult result = folderTagService.addTagToFolderOfItem("/photos/events/one.jpg", "Family Day");

        assertEquals("/photos/events", result.folderPath());
        assertEquals(2, result.taggedFiles());
        assertEquals(2, result.updatedFiles());

        PhotoMetadataEntity one = photoMetadataRepository.findByFilePath("/photos/events/one.jpg").orElseThrow();
        PhotoMetadataEntity two = photoMetadataRepository.findByFilePath("/photos/events/two.jpg").orElseThrow();
        PhotoMetadataEntity nested = photoMetadataRepository.findByFilePath("/photos/events/nested/three.jpg").orElseThrow();
        PhotoMetadataEntity other = photoMetadataRepository.findByFilePath("/photos/other/four.jpg").orElseThrow();

        assertTrue(one.getManualTagList().contains("family day"));
        assertTrue(two.getManualTagList().contains("family day"));
        assertTrue(nested.getManualTagList().isEmpty());
        assertTrue(other.getManualTagList().isEmpty());
    }

    @Test
    void shouldNotDuplicateTagWhenAppliedTwice() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        photoMetadataRepository.save(entity("/photos/events/two.jpg"));

        folderTagService.addTagToFolderOfItem("/photos/events/one.jpg", "Family Day");
        FolderTagUpdateResult secondRun = folderTagService.addTagToFolderOfItem("/photos/events/one.jpg", "family   day");

        assertEquals(2, secondRun.taggedFiles());
        assertEquals(0, secondRun.updatedFiles());

        List<String> tags = photoMetadataRepository.findByFilePath("/photos/events/one.jpg")
                .orElseThrow()
                .getManualTagList();
        assertEquals(1, tags.size());
        assertEquals("family day", tags.getFirst());
    }

    @Test
    void shouldApplyTagOnlyToSelectedPhoto() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        photoMetadataRepository.save(entity("/photos/events/two.jpg"));

        PhotoTagUpdateResult result = folderTagService.addTagToSingleItem("/photos/events/one.jpg", "Family Day");

        assertEquals("/photos/events/one.jpg", result.filePath());
        assertEquals("Family Day", result.tag());
        assertTrue(result.updated());

        PhotoMetadataEntity one = photoMetadataRepository.findByFilePath("/photos/events/one.jpg").orElseThrow();
        PhotoMetadataEntity two = photoMetadataRepository.findByFilePath("/photos/events/two.jpg").orElseThrow();

        assertTrue(one.getManualTagList().contains("family day"));
        assertTrue(two.getManualTagList().isEmpty());
    }

    @Test
    void shouldReportNoUpdateWhenSingleTagAlreadyExists() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));

        folderTagService.addTagToSingleItem("/photos/events/one.jpg", "Family Day");
        PhotoTagUpdateResult secondRun = folderTagService.addTagToSingleItem("/photos/events/one.jpg", "family   day");

        assertEquals("/photos/events/one.jpg", secondRun.filePath());
        assertEquals("family day", secondRun.tag());
        assertTrue(!secondRun.updated());
    }

    @Test
    void shouldRemoveTagFromFolder() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        photoMetadataRepository.save(entity("/photos/events/two.jpg"));
        photoMetadataRepository.save(entity("/photos/other/three.jpg"));

        folderTagService.addTagToFolderOfItem("/photos/events/one.jpg", "Family Day");
        folderTagService.addTagToSingleItem("/photos/other/three.jpg", "Family Day");

        FolderTagUpdateResult result = folderTagService.removeTagFromFolderOfItem("/photos/events/one.jpg", "family day");

        assertEquals("/photos/events", result.folderPath());
        assertEquals(2, result.updatedFiles());
        assertTrue(photoMetadataRepository.findByFilePath("/photos/events/one.jpg").orElseThrow().getManualTagList().isEmpty());
        assertTrue(photoMetadataRepository.findByFilePath("/photos/events/two.jpg").orElseThrow().getManualTagList().isEmpty());
        assertTrue(photoMetadataRepository.findByFilePath("/photos/other/three.jpg").orElseThrow().getManualTagList().contains("family day"));
    }

    @Test
    void shouldRemoveTagFromSinglePhotoOnly() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        photoMetadataRepository.save(entity("/photos/events/two.jpg"));

        folderTagService.addTagToFolderOfItem("/photos/events/one.jpg", "Family Day");
        PhotoTagUpdateResult result = folderTagService.removeTagFromSingleItem("/photos/events/one.jpg", "Family Day");

        assertEquals("/photos/events/one.jpg", result.filePath());
        assertTrue(result.updated());
        assertTrue(photoMetadataRepository.findByFilePath("/photos/events/one.jpg").orElseThrow().getManualTagList().isEmpty());
        assertTrue(photoMetadataRepository.findByFilePath("/photos/events/two.jpg").orElseThrow().getManualTagList().contains("family day"));
    }

    @Test
    void shouldRenameTagInFolder() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        photoMetadataRepository.save(entity("/photos/events/two.jpg"));
        photoMetadataRepository.save(entity("/photos/other/three.jpg"));

        folderTagService.addTagToFolderOfItem("/photos/events/one.jpg", "Family Day");
        folderTagService.addTagToSingleItem("/photos/other/three.jpg", "Family Day");

        FolderTagRenameResult result = folderTagService.renameTagInFolderOfItem("/photos/events/one.jpg", "Family Day", "Birthday");

        assertEquals("/photos/events", result.folderPath());
        assertEquals("Family Day", result.oldTag());
        assertEquals("Birthday", result.newTag());
        assertEquals(2, result.updatedFiles());
        assertTrue(photoMetadataRepository.findByFilePath("/photos/events/one.jpg").orElseThrow().getManualTagList().contains("birthday"));
        assertTrue(photoMetadataRepository.findByFilePath("/photos/events/one.jpg").orElseThrow().getManualTagList().stream().noneMatch("family day"::equals));
        assertTrue(photoMetadataRepository.findByFilePath("/photos/other/three.jpg").orElseThrow().getManualTagList().contains("family day"));
    }

    @Test
    void shouldRenameTagInSinglePhotoOnly() {
        photoMetadataRepository.save(entity("/photos/events/one.jpg"));
        photoMetadataRepository.save(entity("/photos/events/two.jpg"));

        folderTagService.addTagToFolderOfItem("/photos/events/one.jpg", "Family Day");
        PhotoTagRenameResult result = folderTagService.renameTagInSingleItem("/photos/events/one.jpg", "Family Day", "Birthday");

        assertEquals("/photos/events/one.jpg", result.filePath());
        assertTrue(result.updated());
        assertTrue(photoMetadataRepository.findByFilePath("/photos/events/one.jpg").orElseThrow().getManualTagList().contains("birthday"));
        assertTrue(photoMetadataRepository.findByFilePath("/photos/events/two.jpg").orElseThrow().getManualTagList().contains("family day"));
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