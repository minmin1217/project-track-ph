package com.projecttrackph.documentation_compliance.controller;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.AgencyRepository;
import com.projecttrackph.documentation_compliance.repository.MilestoneRepository;
import com.projecttrackph.documentation_compliance.service.*;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@Controller
@RequestMapping("/projects")
public class ProjectController {
    private final ProjectService projects;
    private final UserService users;
    private final AgencyRepository agencies;
    private final AccessService access;
    private final ComplianceService compliance;
    private final DocumentService documents;
    private final MilestoneService milestones;
    private final MilestoneRepository milestoneRepo;
    private final ProjectApplicationService applications;
    private final ProjectPresetService projectPresets;
    private final MilestoneSubmissionService milestoneSubmissions;

    public ProjectController(ProjectService projects, UserService users, AgencyRepository agencies,
                             AccessService access, ComplianceService compliance, DocumentService documents,
                             MilestoneService milestones, MilestoneRepository milestoneRepo,
                             ProjectApplicationService applications, ProjectPresetService projectPresets,
                             MilestoneSubmissionService milestoneSubmissions) {
        this.projects = projects; this.users = users; this.agencies = agencies; this.access = access;
        this.compliance = compliance; this.documents = documents; this.milestones = milestones;
        this.milestoneRepo = milestoneRepo; this.applications = applications;
        this.projectPresets = projectPresets; this.milestoneSubmissions = milestoneSubmissions;
    }

    @GetMapping
    public String list(@RequestParam(name="q", required=false) String q,
                       @RequestParam(name="projectDeleted", defaultValue="false") boolean projectDeleted,
                       Authentication auth, Model model) {
        AppUser current = users.currentUser(auth);
        var visible = projects.listFor(current, q);
        model.addAttribute("projects", visible); model.addAttribute("q", q); model.addAttribute("currentUser", current);
        if (projectDeleted) model.addAttribute("successMsg", "Project and its related records were deleted.");
        java.util.Map<Long,Integer> projectProgress = new java.util.HashMap<>();
        visible.forEach(p -> projectProgress.put(p.getId(), projects.progress(p)));
        model.addAttribute("projectProgress", projectProgress);
        return "projects/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasRole('ADMIN')")
    public String form(Authentication auth, Model model) {
        AppUser current = users.currentUser(auth);
        Project p = new Project();
        p.setOwner(current);
        p.setStartDate(java.time.LocalDate.now());
        p.setTargetDate(java.time.LocalDate.now().plusDays(30));
        p.setPriority("NORMAL");
        if (current.getRole() != Role.ADMIN) {
            p.setAgency(current.getAgency());
            model.addAttribute("agencies", current.getAgency() != null ? java.util.List.of(current.getAgency()) : java.util.List.of());
        } else {
            model.addAttribute("agencies", agencies.findAll());
        }
        model.addAttribute("project", p);
        model.addAttribute("projectPresets", projectPresets.all());
        model.addAttribute("formTitle", "New Project");
        return "projects/form";
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@Valid @ModelAttribute("project") Project project,
                         @RequestParam(name="agencyId") Long agencyId,
                         @RequestParam(name="presetId", required=false) String presetId,
                         Authentication auth) {
        AppUser currentUser = access.current(auth);
        project.setOwner(currentUser);
        Agency targetAgency = agencies.findById(agencyId).orElseThrow(() -> new IllegalArgumentException("Agency not found."));
        access.ensureAgencyAssignment(targetAgency, currentUser);
        project.setAgency(targetAgency);
        project.setStatus(ProjectStatus.ACTIVE);
        ProjectService.ProjectCreationResult result = projects.create(project, presetId);
        return "redirect:/projects/" + result.project().getId() + "?created=true&notifiedUsers=" + result.notifiedUsers();
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Long id, @RequestParam(name="created", defaultValue="false") boolean created,
                         @RequestParam(name="notifiedUsers", required=false) Integer notifiedUsers,
                         @RequestParam(name="documentReviewed", defaultValue="false") boolean documentReviewed,
                         @RequestParam(name="milestoneSubmitted", defaultValue="false") boolean milestoneSubmitted,
                         @RequestParam(name="milestoneReviewed", defaultValue="false") boolean milestoneReviewed,
                         Authentication auth, Model model) {
        Project p = access.project(id, auth);
        milestones.ensureDefaultPlan(p);
        AppUser current = users.currentUser(auth);
        var reqs = compliance.forProjectChecklist(p);
        long compliantCount = reqs.stream().filter(r -> r.getStatus() == ComplianceStatus.COMPLIANT).count();
        var projectMilestones = milestones.forProject(p);
        boolean milestonesUnlocked = milestones.hasApprovedApplicant(p);
        var milestoneLocked = milestones.lockStates(p, projectMilestones);
        var submissionsByMilestone = milestoneSubmissions.byMilestoneForProject(p);
        java.util.Map<Long, Boolean> milestonePendingSubmission = new java.util.HashMap<>();
        projectMilestones.forEach(m -> milestonePendingSubmission.put(m.getId(),
                submissionsByMilestone.getOrDefault(m.getId(), java.util.List.of()).stream()
                        .anyMatch(s -> s.getStatus() == MilestoneSubmissionStatus.PENDING)));

        model.addAttribute("project", p);
        model.addAttribute("progress", projects.progress(p));
        model.addAttribute("requirements", reqs);
        model.addAttribute("compliantCount", compliantCount);
        model.addAttribute("milestones", projectMilestones);
        model.addAttribute("milestonesUnlocked", milestonesUnlocked);
        model.addAttribute("milestoneLocked", milestoneLocked);
        model.addAttribute("milestoneSubmissions", submissionsByMilestone);
        model.addAttribute("milestonePendingSubmission", milestonePendingSubmission);
        model.addAttribute("milestoneStatuses", MilestoneStatus.values());
        var projectDocuments = documents.forProject(p);
        model.addAttribute("documents", projectDocuments);
        java.util.Map<Long, Document> latestByRequirement = new java.util.LinkedHashMap<>();
        for (Document d : projectDocuments) {
            if (d.getRequirement() == null) continue;
            Long reqId = d.getRequirement().getId();
            Document existing = latestByRequirement.get(reqId);
            if (existing == null || d.getVersion() > existing.getVersion()
                    || (d.getVersion() == existing.getVersion() && d.getId() > existing.getId())) {
                latestByRequirement.put(reqId, d);
            }
        }
        java.util.Set<Long> lockedRequirementIds = new java.util.HashSet<>();
        java.util.Set<Long> rejectedRequirementIds = new java.util.HashSet<>();
        latestByRequirement.forEach((reqId, latestDoc) -> {
            if (latestDoc.getStatus() == DocumentStatus.PENDING || latestDoc.getStatus() == DocumentStatus.APPROVED) {
                lockedRequirementIds.add(reqId);
            } else if (latestDoc.getStatus() == DocumentStatus.REJECTED) {
                rejectedRequirementIds.add(reqId);
            }
        });
        model.addAttribute("lockedRequirementIds", lockedRequirementIds);
        model.addAttribute("rejectedRequirementIds", rejectedRequirementIds);
        model.addAttribute("currentUser", current);
        model.addAttribute("canManage", access.canManage(p, current));
        model.addAttribute("statuses", ProjectStatus.values());
        model.addAttribute("created", created);
        model.addAttribute("notifiedUsers", notifiedUsers);
        model.addAttribute("documentReviewed", documentReviewed);
        model.addAttribute("milestoneSubmitted", milestoneSubmitted);
        model.addAttribute("milestoneReviewed", milestoneReviewed);
        return "projects/detail";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable("id") Long id, Authentication auth, Model model) {
        Project p = access.project(id, auth);
        access.ensureProjectManagement(p, auth);
        AppUser current = users.currentUser(auth);
        if (current.getRole() != Role.ADMIN) {
            model.addAttribute("agencies", current.getAgency() != null ? java.util.List.of(current.getAgency()) : java.util.List.of());
        } else {
            model.addAttribute("agencies", agencies.findAll());
        }
        model.addAttribute("project", p);
        model.addAttribute("formTitle", "Edit Project");
        return "projects/form";
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @accessService.isProjectOwner(#id, authentication)")
    public String update(@PathVariable("id") Long id, @ModelAttribute("project") Project incoming, @RequestParam(name="agencyId") Long agencyId, Authentication auth) {
        Project p = access.project(id, auth);
        AppUser currentUser = access.current(auth);
        Long previousAgencyId = p.getAgency() == null ? null : p.getAgency().getId();
        Agency targetAgency = agencies.findById(agencyId).orElseThrow(() -> new IllegalArgumentException("Agency not found."));
        access.ensureAgencyAssignment(targetAgency, currentUser);
        p.setTitle(incoming.getTitle()); p.setDescription(incoming.getDescription()); p.setCategory(incoming.getCategory());
        p.setAgency(targetAgency);
        p.setPriority(incoming.getPriority()); p.setStartDate(incoming.getStartDate()); p.setTargetDate(incoming.getTargetDate()); p.setImplementationScope(incoming.getImplementationScope());
        projects.update(p, previousAgencyId, currentUser); return "redirect:/projects/" + id;
    }
    @PostMapping("/{id}/milestones")
    @PreAuthorize("hasRole('ADMIN') or @accessService.isProjectOwner(#id, authentication)")
    public String addMilestone(@PathVariable("id") Long id, Authentication auth, @RequestParam(name="title") String title,
                               @RequestParam(name="description", required=false) String description, @RequestParam(name="dueDate") java.time.LocalDate dueDate) {
        Project p = access.project(id, auth);
        milestones.add(p, title, description, dueDate);
        return "redirect:/projects/" + id + "?milestoneAdded=true";
    }

    @PostMapping("/milestones/{milestoneId}")
    @PreAuthorize("isAuthenticated()")
    public String updateMilestone(@PathVariable("milestoneId") Long milestoneId, @RequestParam(name="status") MilestoneStatus status,
                                  Authentication auth) {
        Milestone m = milestoneRepo.findById(milestoneId).orElseThrow(() -> new IllegalArgumentException("Milestone not found."));
        access.ensureProjectManagement(m.getProject(), auth);
        milestones.update(milestoneId, status);
        return "redirect:/projects/" + m.getProject().getId();
    }

    @PostMapping("/{id}/milestones/{milestoneId}/submissions")
    @PreAuthorize("hasRole('USER')")
    public String submitMilestoneProof(@PathVariable("id") Long id,
                                       @PathVariable("milestoneId") Long milestoneId,
                                       @RequestParam(name="message", required=false) String message,
                                       @RequestParam(name="images", required=false) java.util.List<MultipartFile> images,
                                       @RequestParam(name="files", required=false) java.util.List<MultipartFile> files,
                                       Authentication auth) {
        Project project = access.project(id, auth);
        milestoneSubmissions.submitProof(project, milestoneId, access.current(auth), message, images, files);
        return "redirect:/projects/" + id + "?milestoneSubmitted=true";
    }

    @PostMapping("/{id}/milestones/submissions/{submissionId}/review")
    @PreAuthorize("hasRole('ADMIN')")
    public String reviewMilestoneSubmission(@PathVariable("id") Long id,
                                            @PathVariable("submissionId") Long submissionId,
                                            @RequestParam(name="status") MilestoneSubmissionStatus status,
                                            @RequestParam(name="comment", required=false) String comment,
                                            Authentication auth) {
        MilestoneSubmission reviewed = milestoneSubmissions.review(submissionId, access.current(auth), status, comment);
        return "redirect:/projects/" + reviewed.getProject().getId() + "?milestoneReviewed=true";
    }

    @PostMapping("/{id}/applications")
    @PreAuthorize("hasRole('USER')")
    public String apply(@PathVariable("id") Long id, @RequestParam(name="file") MultipartFile file, Authentication auth) {
        Project project = access.project(id, auth);
        AppUser applicant = access.current(auth);
        applications.apply(project, applicant, file);
        return "redirect:/projects/" + id + "?applicationSubmitted=true";
    }

    @PostMapping("/{id}/documents/{documentId}/review")
    @PreAuthorize("hasRole('ADMIN')")
    public String reviewDocument(@PathVariable("id") Long id, @PathVariable("documentId") Long documentId,
                                 @RequestParam(name="status") DocumentStatus status,
                                 @RequestParam(name="comment", required=false) String comment) {
        documents.reviewForProject(id, documentId, status, comment);
        return "redirect:/projects/" + id + "?documentReviewed=true";
    }

    @PostMapping("/{id}/requirements")
    @PreAuthorize("hasRole('ADMIN') or @accessService.isProjectOwner(#id, authentication)")
    public String addRequirement(@PathVariable("id") Long id, Authentication auth,
                         @RequestParam(name="name") String name, @RequestParam(name="description") String description,
                         @RequestParam(name="requiredDocumentType") String requiredDocumentType, @RequestParam(name="dueDate") java.time.LocalDate dueDate,
                         @RequestParam(name="expiryDate", required=false) java.time.LocalDate expiryDate,
                         @RequestParam(name="mandatory", defaultValue="true") boolean mandatory, @RequestParam(name="notes", required=false) String notes) {
        Project p = access.project(id, auth);
        compliance.addRequirement(p, name, description, requiredDocumentType, dueDate, expiryDate, mandatory, notes);
        return "redirect:/projects/" + id + "?requirementAdded=true";
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN') or @accessService.isProjectOwner(#id, authentication)")
    public String updateStatus(@PathVariable("id") Long id, @RequestParam(name="status") ProjectStatus status, Authentication auth) {
        Project p = access.project(id, auth);
        projects.changeStatus(p, status);
        return "redirect:/projects/" + id + "?statusUpdated=true";
    }

}
