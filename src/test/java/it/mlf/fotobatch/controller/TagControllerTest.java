package it.mlf.fotobatch.controller;

import it.mlf.fotobatch.model.FolderTagUpdateResult;
import it.mlf.fotobatch.model.PhotoTagUpdateResult;
import it.mlf.fotobatch.service.FolderTagService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TagController.class)
class TagControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FolderTagService folderTagService;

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
    }
}
