package com.projecttrackph.documentation_compliance.controller;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.ComplianceRequirementRepository;
import com.projecttrackph.documentation_compliance.service.*;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Locale;

@Controller
@RequestMapping("/documents")
public class DocumentController {
    private final DocumentService documents;
    private final AccessService access;
    private final UserService users;
    private final ComplianceRequirementRepository requirements;
    private final AuditService audit;
    private final FileStorageService storage;

    public DocumentController(DocumentService documents, AccessService access, UserService users,
                              ComplianceRequirementRepository requirements, AuditService audit, FileStorageService storage) {
        this.documents = documents; this.access = access; this.users = users; this.requirements = requirements; this.audit = audit; this.storage = storage;
    }

    @PostMapping("/upload")
    @PreAuthorize("hasRole('USER')")
    public String upload(@RequestParam(name="projectId") Long projectId,
                         @RequestParam(name="requirementId", required=false) Long requirementId,
                         @RequestParam(name="file") MultipartFile file,
                         @RequestParam(name="expiryDate", required=false) LocalDate expiryDate,
                         Authentication auth) {
        Project p = access.project(projectId, auth);
        ComplianceRequirement r = requirementId == null ? null : requirements.findById(requirementId).orElseThrow(() -> new IllegalArgumentException("Requirement not found"));
        documents.upload(p, r, users.currentUser(auth), file, expiryDate);
        return "redirect:/projects/" + projectId + "?uploaded=true";
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> download(@PathVariable("id") Long id, Authentication auth) {
        Document doc = access.document(id, auth);
        Resource resource = storage.load(doc.getStoredFilename());
        audit.log(AuditAction.DOCUMENT_DOWNLOADED,
                "Downloaded document #" + doc.getId() + " for project #" + doc.getProject().getId(),
                "Document", doc.getId());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(safeHeaderFilename(doc.getOriginalFilename()), StandardCharsets.UTF_8).build());
        headers.set("X-Content-Type-Options", "nosniff");
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(resource);
    }

    @GetMapping("/{id}/view")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Resource> view(@PathVariable("id") Long id, Authentication auth) {
        Document doc = access.document(id, auth);
        Resource resource = storage.load(doc.getStoredFilename());
        String filename = safeHeaderFilename(doc.getOriginalFilename());
        String lower = filename.toLowerCase(Locale.ROOT);
        MediaType type = previewType(lower);
        boolean browserPreview = type != null;
        if (!browserPreview) type = MediaType.APPLICATION_OCTET_STREAM;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(type);
        headers.setContentDisposition((browserPreview ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(filename, StandardCharsets.UTF_8).build());
        headers.set("X-Content-Type-Options", "nosniff");
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(resource);
    }

    private MediaType previewType(String filename) {
        if (filename.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (filename.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (filename.endsWith(".jpg") || filename.endsWith(".jpeg")) return MediaType.IMAGE_JPEG;
        if (filename.endsWith(".gif")) return MediaType.IMAGE_GIF;
        if (filename.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        if (filename.endsWith(".txt")) return MediaType.TEXT_PLAIN;
        if (filename.endsWith(".csv")) return MediaType.parseMediaType("text/csv; charset=UTF-8");
        return null;
    }

    private String safeHeaderFilename(String filename) {
        return filename.replaceAll("[\\p{Cntrl}]", "_").replace("/", "_").replace("\\", "_");
    }

}
