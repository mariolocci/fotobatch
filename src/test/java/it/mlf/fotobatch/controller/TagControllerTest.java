package it.mlf.fotobatch.controller;

import it.mlf.fotobatch.model.FolderTagRenameResult;
import it.mlf.fotobatch.model.FolderTagUpdateResult;
import it.mlf.fotobatch.model.PhotoTagRenameResult;
import it.mlf.fotobatch.model.PhotoTagUpdateResult;
import it.mlf.fotobatch.model.TagExportItem;
import it.mlf.fotobatch.model.TagExportPayload;
import it.mlf.fotobatch.model.TagImportResult;
import it.mlf.fotobatch.service.FolderTagService;
import it.mlf.fotobatch.service.TagExportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TagController.class)
class TagControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FolderTagService folderTagService;

    @MockBean
    private TagExportService tagExportService;

    @Test
    void shouldApplyFolderTag() throws Exception {
        when(folderTagService.addTagToFolderOfItem("/photos/trip/a.jpg", "Family Day"))
                .thenReturn(new FolderTagUpdateResult("/photos/trip", "Family Day", 3, 3));

        mockMvc.perform(post("/api/gallery/tag")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"Family Day"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folderPath").value("/photos/trip"))
                .andExpect(jsonPath("$.tag").value("Family Day"))
                .andExpect(jsonPath("$.taggedFiles").value(3))
                .andExpect(jsonPath("$.updatedFiles").value(3));

        verify(folderTagService).addTagToFolderOfItem(eq("/photos/trip/a.jpg"), eq("Family Day"));
    }

    @Test
    void shouldApplySinglePhotoTag() throws Exception {
        when(folderTagService.addTagToSingleItem("/photos/trip/a.jpg", "Family Day"))
                .thenReturn(new PhotoTagUpdateResult("/photos/trip/a.jpg", "Family Day", true));

        mockMvc.perform(post("/api/gallery/tag/single")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"Family Day"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filePath").value("/photos/trip/a.jpg"))
                .andExpect(jsonPath("$.tag").value("Family Day"))
                .andExpect(jsonPath("$.updated").value(true));

        verify(folderTagService).addTagToSingleItem(eq("/photos/trip/a.jpg"), eq("Family Day"));
    }

    @Test
    void shouldRemoveFolderTag() throws Exception {
        when(folderTagService.removeTagFromFolderOfItem("/photos/trip/a.jpg", "Family Day"))
                .thenReturn(new FolderTagUpdateResult("/photos/trip", "Family Day", 3, 2));

        mockMvc.perform(post("/api/gallery/tag/remove")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"Family Day"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folderPath").value("/photos/trip"))
                .andExpect(jsonPath("$.tag").value("Family Day"))
                .andExpect(jsonPath("$.updatedFiles").value(2));

        verify(folderTagService).removeTagFromFolderOfItem(eq("/photos/trip/a.jpg"), eq("Family Day"));
    }

    @Test
    void shouldRemoveSinglePhotoTag() throws Exception {
        when(folderTagService.removeTagFromSingleItem("/photos/trip/a.jpg", "Family Day"))
                .thenReturn(new PhotoTagUpdateResult("/photos/trip/a.jpg", "Family Day", true));

        mockMvc.perform(post("/api/gallery/tag/single/remove")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"Family Day"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filePath").value("/photos/trip/a.jpg"))
                .andExpect(jsonPath("$.tag").value("Family Day"))
                .andExpect(jsonPath("$.updated").value(true));

        verify(folderTagService).removeTagFromSingleItem(eq("/photos/trip/a.jpg"), eq("Family Day"));
    }

    @Test
    void shouldRenameFolderTag() throws Exception {
        when(folderTagService.renameTagInFolderOfItem("/photos/trip/a.jpg", "Family Day", "Birthday"))
                .thenReturn(new FolderTagRenameResult("/photos/trip", "Family Day", "Birthday", 3, 3));

        mockMvc.perform(post("/api/gallery/tag/update")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"Family Day","newTag":"Birthday"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folderPath").value("/photos/trip"))
                .andExpect(jsonPath("$.oldTag").value("Family Day"))
                .andExpect(jsonPath("$.newTag").value("Birthday"))
                .andExpect(jsonPath("$.updatedFiles").value(3));

        verify(folderTagService).renameTagInFolderOfItem(eq("/photos/trip/a.jpg"), eq("Family Day"), eq("Birthday"));
    }

    @Test
    void shouldRenameSinglePhotoTag() throws Exception {
        when(folderTagService.renameTagInSingleItem("/photos/trip/a.jpg", "Family Day", "Birthday"))
                .thenReturn(new PhotoTagRenameResult("/photos/trip/a.jpg", "Family Day", "Birthday", true));

        mockMvc.perform(post("/api/gallery/tag/single/update")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"Family Day","newTag":"Birthday"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filePath").value("/photos/trip/a.jpg"))
                .andExpect(jsonPath("$.oldTag").value("Family Day"))
                .andExpect(jsonPath("$.newTag").value("Birthday"))
                .andExpect(jsonPath("$.updated").value(true));

        verify(folderTagService).renameTagInSingleItem(eq("/photos/trip/a.jpg"), eq("Family Day"), eq("Birthday"));
    }

    @Test
    void shouldReturnBadRequestWhenPayloadIsInvalid() throws Exception {
        mockMvc.perform(post("/api/gallery/tag")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"   "}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/gallery/tag/single")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"   "}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/gallery/tag/remove")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"   "}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/gallery/tag/single/remove")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"   "}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/gallery/tag/update")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"Family Day","newTag":"   "}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/gallery/tag/single/update")
                        .contentType("application/json")
                        .content("""
                                {"path":"/photos/trip/a.jpg","tag":"Family Day","newTag":"   "}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldExportTagsAsJson() throws Exception {
        TagExportPayload payload = new TagExportPayload(
                "2026-12-02T10:00:00Z",
                2,
                3,
                java.util.List.of(
                        new TagExportItem("/photos/a.jpg", java.util.List.of("family day", "birthday")),
                        new TagExportItem("/photos/b.jpg", java.util.List.of("trip"))
                )
        );
        when(tagExportService.buildExportPayload()).thenReturn(payload);

        mockMvc.perform(get("/api/gallery/tag/export").queryParam("format", "json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taggedPhotos").value(2))
                .andExpect(jsonPath("$.tagAssignments").value(3))
                .andExpect(jsonPath("$.items[0].filePath").value("/photos/a.jpg"));
    }

    @Test
    void shouldExportTagsAsCsv() throws Exception {
        TagExportPayload payload = new TagExportPayload(
                "2026-12-02T10:00:00Z",
                1,
                1,
                java.util.List.of(new TagExportItem("/photos/a.jpg", java.util.List.of("family day")))
        );
        when(tagExportService.buildExportPayload()).thenReturn(payload);
        when(tagExportService.toCsv(payload)).thenReturn("filePath,tag\n\"/photos/a.jpg\",\"family day\"\n");

        mockMvc.perform(get("/api/gallery/tag/export"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment; filename=\"fotobatch-tags-")))
                .andExpect(content().contentType("text/csv"))
                .andExpect(content().string("filePath,tag\n\"/photos/a.jpg\",\"family day\"\n"));
    }

    @Test
    void shouldRejectUnsupportedExportFormat() throws Exception {
        mockMvc.perform(get("/api/gallery/tag/export").queryParam("format", "xml"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldImportTagsFromCsv() throws Exception {
        TagExportPayload parsedPayload = new TagExportPayload(
                "2026-12-02T10:00:00Z",
                1,
                2,
                java.util.List.of(new TagExportItem("/photos/a.jpg", java.util.List.of("family day", "trip"))));
        TagImportResult importResult = new TagImportResult(1, 2, 1, 1, 0);

        when(tagExportService.parseCsv("filePath,tag\n\"/photos/a.jpg\",\"family day\"\n\"/photos/a.jpg\",\"trip\"\n"))
                .thenReturn(parsedPayload);
        when(tagExportService.importFromPayload(parsedPayload)).thenReturn(importResult);

        mockMvc.perform(post("/api/gallery/tag/import")
                        .queryParam("format", "csv")
                        .contentType("text/csv")
                        .content("filePath,tag\n\"/photos/a.jpg\",\"family day\"\n\"/photos/a.jpg\",\"trip\"\n"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taggedPhotos").value(1))
                .andExpect(jsonPath("$.processedAssignments").value(2));
    }

    @Test
    void shouldImportTagsFromJson() throws Exception {
        TagImportResult importResult = new TagImportResult(1, 1, 1, 0, 0);
        when(tagExportService.importFromPayload(org.mockito.ArgumentMatchers.any(TagExportPayload.class)))
                .thenReturn(importResult);

        mockMvc.perform(post("/api/gallery/tag/import")
                        .queryParam("format", "json")
                        .contentType("application/json")
                        .content("""
                                {"exportedAt":"2026-12-02T10:00:00Z","taggedPhotos":1,"tagAssignments":1,
                                "items":[{"filePath":"/photos/a.jpg","tags":["family day"]}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedAssignments").value(1));
    }

    @Test
    void shouldRejectEmptyImportPayload() throws Exception {
        mockMvc.perform(post("/api/gallery/tag/import")
                        .queryParam("format", "csv")
                        .contentType("text/csv")
                        .content("   "))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectUnsupportedImportFormat() throws Exception {
        mockMvc.perform(post("/api/gallery/tag/import")
                        .queryParam("format", "xml")
                        .contentType("text/plain")
                        .content("x"))
                .andExpect(status().isBadRequest());
    }
}
