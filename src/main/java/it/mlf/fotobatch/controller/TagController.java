package it.mlf.fotobatch.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.mlf.fotobatch.model.FolderTagRenameResult;
import it.mlf.fotobatch.model.FolderTagRequest;
import it.mlf.fotobatch.model.FolderTagUpdateResult;
import it.mlf.fotobatch.model.PhotoTagRenameResult;
import it.mlf.fotobatch.model.PhotoTagUpdateResult;
import it.mlf.fotobatch.model.TagExportPayload;
import it.mlf.fotobatch.model.TagImportResult;
import it.mlf.fotobatch.model.TagRenameRequest;
import it.mlf.fotobatch.service.FolderTagService;
import it.mlf.fotobatch.service.TagExportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/gallery")
@RequiredArgsConstructor
@Validated
@CrossOrigin(origins = "http://localhost:5174")
@Log4j2
public class TagController {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

  private final FolderTagService folderTagService;
  private final TagExportService tagExportService;
  private final ObjectMapper objectMapper;
	
	@PostMapping("/tag")
    public FolderTagUpdateResult addTag(@RequestBody @Valid FolderTagRequest request) {
        log.info("POST /api/gallery/tag path={} tag={}", request.path(), request.tag());
        try {
            return folderTagService.addTagToFolderOfItem(request.path(), request.tag());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

	@PostMapping("/tag/single")
    public PhotoTagUpdateResult addSinglePhotoTag(@RequestBody @Valid FolderTagRequest request) {
        log.info("POST /api/gallery/tag/single path={} tag={}", request.path(), request.tag());
        try {
            return folderTagService.addTagToSingleItem(request.path(), request.tag());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    @PostMapping("/tag/remove")
    public FolderTagUpdateResult removeTagFromFolder(@RequestBody @Valid FolderTagRequest request) {
        log.info("POST /api/gallery/tag/remove path={} tag={}", request.path(), request.tag());
        try {
            return folderTagService.removeTagFromFolderOfItem(request.path(), request.tag());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    @PostMapping("/tag/single/remove")
    public PhotoTagUpdateResult removeTagFromSinglePhoto(@RequestBody @Valid FolderTagRequest request) {
        log.info("POST /api/gallery/tag/single/remove path={} tag={}", request.path(), request.tag());
        try {
            return folderTagService.removeTagFromSingleItem(request.path(), request.tag());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    @PostMapping("/tag/update")
    public FolderTagRenameResult renameTagInFolder(@RequestBody @Valid TagRenameRequest request) {
        log.info("POST /api/gallery/tag/update path={} tag={} newTag={}", request.path(), request.tag(), request.newTag());
        try {
            return folderTagService.renameTagInFolderOfItem(request.path(), request.tag(), request.newTag());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    @PostMapping("/tag/single/update")
    public PhotoTagRenameResult renameTagInSinglePhoto(@RequestBody @Valid TagRenameRequest request) {
        log.info("POST /api/gallery/tag/single/update path={} tag={} newTag={}", request.path(), request.tag(), request.newTag());
        try {
            return folderTagService.renameTagInSingleItem(request.path(), request.tag(), request.newTag());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    @GetMapping("/tag/export")
    public ResponseEntity<?> exportTags(@RequestParam(name = "format", defaultValue = "csv") String format) {
        log.info("GET /api/gallery/tag/export format={}", format);
        String normalizedFormat = format == null ? "" : format.trim().toLowerCase();
        if (!"csv".equals(normalizedFormat) && !"json".equals(normalizedFormat)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported format: " + format);
        }
        TagExportPayload payload = tagExportService.buildExportPayload();
        if ("json".equals(normalizedFormat)) {
            return ResponseEntity.ok(payload);
        }

        String fileName = "fotobatch-tags-" + LocalDateTime.now().format(FILE_TS) + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .body(tagExportService.toCsv(payload));
    }

    @PostMapping(value = "/tag/import", consumes = {MediaType.APPLICATION_JSON_VALUE, "text/csv", MediaType.TEXT_PLAIN_VALUE})
    public TagImportResult importTags(@RequestParam(name = "format", defaultValue = "csv") String format,
                                      @RequestBody String body) {
        log.info("POST /api/gallery/tag/import format={}", format);
        String normalizedFormat = format == null ? "" : format.trim().toLowerCase();
        if (body == null || body.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Import payload must not be empty");
        }

        try {
            if ("json".equals(normalizedFormat)) {
                TagExportPayload payload = objectMapper.readValue(body, TagExportPayload.class);
                return tagExportService.importFromPayload(payload);
            }
            if ("csv".equals(normalizedFormat)) {
                TagExportPayload payload = tagExportService.parseCsv(body);
                return tagExportService.importFromPayload(payload);
            }
        } catch (JsonProcessingException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid JSON payload", ex);
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported format: " + format);
    }

}