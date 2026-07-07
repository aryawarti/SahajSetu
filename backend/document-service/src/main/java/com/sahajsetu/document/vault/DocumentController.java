package com.sahajsetu.document.vault;

import com.sahajsetu.document.intelligence.DocumentProcessingService;
import com.sahajsetu.document.storage.FileStorage;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/documents")
public class DocumentController {

    private final DocumentRepository repository;
    private final FileStorage fileStorage;
    private final DocumentProcessingService processingService;

    public DocumentController(DocumentRepository repository,
                              FileStorage fileStorage,
                              DocumentProcessingService processingService) {
        this.repository = repository;
        this.fileStorage = fileStorage;
        this.processingService = processingService;
    }

    /**
     * Upload = the fast, synchronous half: store the file, save metadata, return
     * "PROCESSING" immediately. OCR happens on a background worker (spec §10.2).
     */
    @PostMapping("/upload")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public DocumentDto upload(@AuthenticationPrincipal UUID citizenId,
                              @RequestParam("type") String type,
                              @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is empty");
        }

        // Object key namespaced by citizen — vault isolation mirrored in storage layout.
        String objectKey = "%s/%s-%s".formatted(citizenId, UUID.randomUUID(), file.getOriginalFilename());
        fileStorage.store(objectKey, file.getBytes(),
                file.getContentType() != null ? file.getContentType() : "application/octet-stream");

        Document document = repository.save(new Document(
                citizenId, type.toLowerCase(), file.getOriginalFilename(),
                objectKey, Document.Source.UPLOAD));

        processingService.process(document.getId());
        return DocumentDto.from(document);
    }

    @GetMapping
    public List<DocumentDto> myDocuments(@AuthenticationPrincipal UUID citizenId) {
        return repository.findByCitizenIdOrderByUploadedAtDesc(citizenId).stream()
                .map(DocumentDto::from)
                .toList();
    }

    @GetMapping("/{id}")
    public DocumentDto one(@AuthenticationPrincipal UUID citizenId, @PathVariable UUID id) {
        return DocumentDto.from(findOwned(citizenId, id));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal UUID citizenId,
                                           @PathVariable UUID id) {
        Document document = findOwned(citizenId, id);
        byte[] content = fileStorage.retrieve(document.getStorageRef());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + document.getOriginalFilename() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(content);
    }

    /** Every lookup goes through this — a citizen can only ever see their own documents. */
    private Document findOwned(UUID citizenId, UUID documentId) {
        return repository.findByIdAndCitizenId(documentId, citizenId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
    }
}
