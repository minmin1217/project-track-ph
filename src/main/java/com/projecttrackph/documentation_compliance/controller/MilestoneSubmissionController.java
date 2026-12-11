package com.projecttrackph.documentation_compliance.controller;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.service.*;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.*;

@Controller
public class MilestoneSubmissionController {
    private final ProjectService projects;
    private final MilestoneService milestones;
    private final MilestoneSubmissionService milestoneSubmissions;
    private final AccessService access;
    private final FileStorageService storage;

    public MilestoneSubmissionController(ProjectService projects,
                                       MilestoneService milestones,
                                       MilestoneSubmissionService milestoneSubmissions,
                                       AccessService access,
                                       FileStorageService storage) {
        this.projects = projects;
        this.milestones = milestones;
        this.milestoneSubmissions = milestoneSubmissions;
        this.access = access;
        this.storage = storage;
    }

    @GetMapping("/submissions")
    @PreAuthorize("hasRole('USER')")
    public String userSubmissions(@RequestParam(name="submitted", defaultValue="false") boolean submitted,
                                  Authentication auth,
                                  Model model) {
        AppUser current = access.current(auth);
        List<Project> userProjects = projects.listFor(current, "");
        List<ProjectMilestoneCard> projectCards = new ArrayList<>();

        for (Project project : userProjects) {
            List<Milestone> ordered = milestones.ensureDefaultPlan(project);
            boolean milestonesUnlocked = milestones.hasApprovedApplicant(project);
            Map<Long, Boolean> locked = milestones.lockStates(project, ordered);
            Map<Long, List<MilestoneSubmission>> byMilestone = milestoneSubmissions.byMilestoneForProject(project);
            Optional<Milestone> active = milestones.currentUnlockedMilestone(project, ordered);
            boolean activeHasPending = active.isPresent()
                    && byMilestone.getOrDefault(active.get().getId(), List.of()).stream()
                            .anyMatch(s -> s.getStatus() == MilestoneSubmissionStatus.PENDING);

            projectCards.add(new ProjectMilestoneCard(
                    project,
                    projects.progress(project),
                    ordered,
                    milestonesUnlocked,
                    locked,
                    active.orElse(null),
                    activeHasPending,
                    byMilestone));
        }

        model.addAttribute("projectCards", projectCards);
        model.addAttribute("mySubmissions", milestoneSubmissions.forUser(current));
        model.addAttribute("submitted", submitted);
        return "submissions/list";
    }

    @PostMapping("/submissions")
    @PreAuthorize("hasRole('USER')")
    public String createSubmission(@RequestParam(name="projectId") Long projectId,
                                   @RequestParam(name="milestoneId") Long milestoneId,
                                   @RequestParam(name="message", required=false) String message,
                                   @RequestParam(name="images", required=false) List<MultipartFile> images,
                                   @RequestParam(name="files", required=false) List<MultipartFile> files,
                                   Authentication auth) {
        Project project = access.project(projectId, auth);
        AppUser current = access.current(auth);
        milestoneSubmissions.submitProof(project, milestoneId, current, message, images, files);
        return "redirect:/submissions?submitted=true";
    }

    @GetMapping("/milestones/submissions/files/{fileId}/view")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> viewFile(@PathVariable("fileId") Long fileId, Authentication auth) {
        MilestoneSubmissionFile file = milestoneSubmissions.fileById(fileId);
        access.ensureProjectAccess(file.getSubmission().getProject(), auth);
        Resource resource = storage.load(file.getStoredFilename());
        String filename = safeHeaderFilename(file.getOriginalFilename());
        MediaType type = previewType(filename.toLowerCase(Locale.ROOT));
        boolean inline = type != null;
        if (!inline) type = MediaType.APPLICATION_OCTET_STREAM;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(type);
        headers.setContentDisposition((inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(filename, StandardCharsets.UTF_8).build());
        headers.set("X-Content-Type-Options", "nosniff");
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(resource);
    }

    @GetMapping("/milestones/submissions/files/{fileId}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> downloadFile(@PathVariable("fileId") Long fileId, Authentication auth) {
        MilestoneSubmissionFile file = milestoneSubmissions.fileById(fileId);
        access.ensureProjectAccess(file.getSubmission().getProject(), auth);
        Resource resource = storage.load(file.getStoredFilename());
        String filename = safeHeaderFilename(file.getOriginalFilename());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment()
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

    public record ProjectMilestoneCard(
            Project project,
            int progress,
            List<Milestone> milestones,
            boolean milestonesUnlocked,
            Map<Long, Boolean> lockedMap,
            Milestone activeMilestone,
            boolean activeHasPending,
            Map<Long, List<MilestoneSubmission>> submissionsByMilestone
    ) {}
}
