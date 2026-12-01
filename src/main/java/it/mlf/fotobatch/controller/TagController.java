package it.mlf.fotobatch.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import it.mlf.fotobatch.model.FolderTagRequest;
import it.mlf.fotobatch.model.FolderTagUpdateResult;
import it.mlf.fotobatch.service.FolderTagService;
import it.mlf.fotobatch.service.PhotoPresentationService;
import it.mlf.fotobatch.service.SearchFacetService;
import it.mlf.fotobatch.service.SearchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;

@RestController
@RequestMapping("/api/gallery")
@RequiredArgsConstructor
@Validated
@CrossOrigin(origins = "http://localhost:5174")
@Log4j2
public class TagController {

	@Autowired
	private  FolderTagService folderTagService;
	
	@PostMapping("/tag")
    public FolderTagUpdateResult addTag(@RequestBody @Valid FolderTagRequest request) {
        log.info("POST /api/gallery/tag path={} tag={}", request.path(), request.tag());
        try {
            return folderTagService.addTagToFolderOfItem(request.path(), request.tag());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

}
