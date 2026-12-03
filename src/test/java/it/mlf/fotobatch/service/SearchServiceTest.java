package it.mlf.fotobatch.service;

import it.mlf.fotobatch.entity.PhotoMetadataEntity;
import it.mlf.fotobatch.model.MetadataFieldValues;
import it.mlf.fotobatch.repository.PhotoMetadataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = {
        "fotobatch.cli.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:fotobatch-search-service;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.search.backend.directory.type=local-heap"
})
class SearchServiceTest {

    @Autowired
    private SearchService searchService;

    @Autowired
    private PhotoMetadataRepository photoMetadataRepository;

    @Autowired
    private FolderTagService folderTagService;

    @MockBean
    private LocationLookupService locationLookupService;

    @BeforeEach
    void setUp() {
        photoMetadataRepository.deleteAll();
    }

    @Test
    void shouldSortFreeSearchByMostRecentPhotoFirst() {
        photoMetadataRepository.save(entity("/photos/older.jpg", "2024:01:10 10:00:00", "2024", "01", "sunset"));
        photoMetadataRepository.save(entity("/photos/newer.jpg", "2025:03:10 10:00:00", "2025", "03", "sunset"));
        photoMetadataRepository.save(entity("/photos/no-date.jpg", null, null, null, "sunset"));

        List<PhotoMetadataEntity> hits = searchService.searchByMetadata("sunset", 10);

        assertEquals(3, hits.size());
        assertEquals("/photos/newer.jpg", hits.get(0).getFilePath());
        assertEquals("/photos/older.jpg", hits.get(1).getFilePath());
        assertEquals("/photos/no-date.jpg", hits.get(2).getFilePath());
    }

    @Test
    void shouldFindPhotosByLocationInFreeSearch() {
        photoMetadataRepository.save(entity("/photos/san-gavino-1.jpg", "2025:04:10 10:00:00", "2025", "04", "holiday", "San Gavino Monreale"));
        photoMetadataRepository.save(entity("/photos/san-gavino-2.jpg", "2024:05:10 10:00:00", "2024", "05", "travel", "San Gavino"));
        photoMetadataRepository.save(entity("/photos/cagliari.jpg", "2026:01:10 10:00:00", "2026", "01", "city", "Cagliari"));

        List<PhotoMetadataEntity> hits = searchService.searchByMetadata("San Gavino", 10);

        assertEquals(2, hits.size());
        assertEquals("/photos/san-gavino-1.jpg", hits.get(0).getFilePath());
        assertEquals("/photos/san-gavino-2.jpg", hits.get(1).getFilePath());
    }

    @Test
    void shouldApplyTagToSameFolderAndFindByFreeSearch() {
        photoMetadataRepository.save(entity("/foto/casa/foto1.jpeg", "2025:04:10 10:00:00", "2025", "04", "holiday"));
        photoMetadataRepository.save(entity("/foto/casa/foto2.jpeg", "2024:05:10 10:00:00", "2024", "05", "travel"));
        photoMetadataRepository.save(entity("/foto/vacanza/foto3.jpeg", "2026:01:10 10:00:00", "2026", "01", "sea"));

        folderTagService.addTagToFolderOfItem("/foto/casa/foto1.jpeg", "compleanno giacomo");

        List<PhotoMetadataEntity> hits = searchService.searchByMetadata("San Gavino", 10);
        assertEquals(0, hits.size());

        hits = searchService.searchByMetadata("compleanno giacomo", 10);
        assertEquals(2, hits.size());
        assertEquals("/foto/casa/foto1.jpeg", hits.get(0).getFilePath());
        assertEquals("/foto/casa/foto2.jpeg", hits.get(1).getFilePath());
    }

    @Test
    void shouldFindPhotosByManualTagQuickFilter() {
        photoMetadataRepository.save(entity("/foto/casa/foto1.jpeg", "2025:04:10 10:00:00", "2025", "04", "holiday"));
        photoMetadataRepository.save(entity("/foto/casa/foto2.jpeg", "2024:05:10 10:00:00", "2024", "05", "travel"));
        photoMetadataRepository.save(entity("/foto/vacanza/foto3.jpeg", "2026:01:10 10:00:00", "2026", "01", "sea"));

        folderTagService.addTagToFolderOfItem("/foto/casa/foto1.jpeg", "compleanno giacomo");

        List<PhotoMetadataEntity> hits = searchService.searchByManualTag("compleanno giacomo", 10);

        assertEquals(2, hits.size());
        assertEquals("/foto/casa/foto1.jpeg", hits.get(0).getFilePath());
        assertEquals("/foto/casa/foto2.jpeg", hits.get(1).getFilePath());
    }

    private PhotoMetadataEntity entity(String filePath,
                                       String dateTimeOriginal,
                                       String metadataYear,
                                       String metadataMonth,
                                       String metadataText) {
        return entity(filePath, dateTimeOriginal, metadataYear, metadataMonth, metadataText, null);
    }

    private PhotoMetadataEntity entity(String filePath,
                                       String dateTimeOriginal,
                                       String metadataYear,
                                       String metadataMonth,
                                       String metadataText,
                                       String location) {
        MetadataFieldValues fields = new MetadataFieldValues(
                "title",
                "description",
                "cameraMake",
                "cameraModel",
                "lensModel",
                dateTimeOriginal,
                metadataMonth,
                metadataYear,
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
                metadataText,
                "{}",
                fields,
                location
        );
    }
}