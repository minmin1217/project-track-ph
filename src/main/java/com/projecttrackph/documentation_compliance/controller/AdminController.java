package com.projecttrackph.documentation_compliance.controller;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.AuditLogRepository;
import com.projecttrackph.documentation_compliance.repository.DocumentRepository;
import com.projecttrackph.documentation_compliance.repository.ProjectRepository;
import com.projecttrackph.documentation_compliance.service.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.util.StringUtils;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final UserService users;
    private final DocumentRepository documents;
    private final ProjectRepository projects;
    private final AuditLogRepository audits;
    private final ReportService reports;
    private final AuditService audit;
    private final AgencyService agencyService;
    private final ProjectService projectService;
    private final ProjectApplicationService projectApplications;
    private final MilestoneSubmissionService milestoneSubmissions;

    public AdminController(UserService users, DocumentRepository documents, ProjectRepository projects,
                           AuditLogRepository audits,
                           ReportService reports, AuditService audit, AgencyService agencyService,
                           ProjectService projectService, ProjectApplicationService projectApplications,
                           MilestoneSubmissionService milestoneSubmissions) {
        this.users = users; this.documents = documents; this.projects = projects; this.audits = audits;
        this.reports = reports; this.audit = audit; this.agencyService = agencyService;
        this.projectService = projectService; this.projectApplications = projectApplications;
        this.milestoneSubmissions = milestoneSubmissions;
    }

    @GetMapping
    public String home() { return "redirect:/admin/overview"; }

    @GetMapping("/overview")
    public String overview(Model model) {
        model.addAttribute("pendingUsers", users.pendingUsers());
        model.addAttribute("pendingDocuments", documents.findByStatusOrderByUploadedAtAsc(DocumentStatus.PENDING));
        model.addAttribute("pendingMilestoneSubmissions", milestoneSubmissions.pendingForAdmin());
        model.addAttribute("recentAudits", audits.findTop20ByOrderByCreatedAtDesc(PageRequest.of(0, 15)));
        model.addAttribute("projectCount", projects.count());
        return "admin/overview";
    }

    @PostMapping("/users/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public String approve(@PathVariable("id") Long id, Authentication auth) {
        users.approve(id); audit.log(AuditAction.USER_APPROVED, "Approved user account", "AppUser", id); return "redirect:/admin/overview?userApproved=true";
    }

    @GetMapping("/documents")
    public String documentQueue() { return "redirect:/projects"; }

    @GetMapping("/audit")
    public String audit(Model model) {
        model.addAttribute("audits", audits.findTop20ByOrderByCreatedAtDesc(PageRequest.of(0, 50)));
        return "admin/audit";
    }

    @GetMapping("/reports")
    public String reports(Model model) {
        model.addAttribute("summary", reports.summary());
        model.addAttribute("complianceRequirements", reports.requirementRows());
        model.addAttribute("auditCount", reports.auditCountLast30Days());
        audit.log(AuditAction.REPORT_GENERATED, "Viewed compliance summary report", "Report", null);
        return "admin/reports";
    }

    @GetMapping("/reports.csv")
    public ResponseEntity<byte[]> reportCsv() {
        byte[] body = reports.csv().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        audit.log(AuditAction.REPORT_GENERATED, "Downloaded compliance summary CSV", "Report", null);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=project-track-ph-compliance-report.csv")
                .body(body);
    }

    @GetMapping("/applications/{id}/file")
    public ResponseEntity<Resource> applicationFile(@PathVariable("id") Long id, Authentication auth) {
        ProjectApplicationService.ApplicationAttachment attachment =
                projectApplications.attachmentForAdmin(id, users.currentUser(auth));
        String filename = StringUtils.cleanPath(attachment.originalFilename()).replaceAll("[\\p{Cntrl}]", "_")
                .replace("/", "_").replace("\\", "_");
        String lower = filename.toLowerCase(java.util.Locale.ROOT);
        MediaType type = MediaType.APPLICATION_OCTET_STREAM;
        boolean inline = false;
        if (lower.endsWith(".pdf")) { type = MediaType.APPLICATION_PDF; inline = true; }
        else if (lower.endsWith(".png")) { type = MediaType.IMAGE_PNG; inline = true; }
        else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) { type = MediaType.IMAGE_JPEG; inline = true; }
        else if (lower.endsWith(".txt")) { type = MediaType.TEXT_PLAIN; inline = true; }
        else if (lower.endsWith(".csv")) { type = MediaType.parseMediaType("text/csv; charset=UTF-8"); inline = true; }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(type);
        headers.setContentDisposition((inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(filename, java.nio.charset.StandardCharsets.UTF_8).build());
        headers.set("X-Content-Type-Options", "nosniff");
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(attachment.resource());
    }

    // User management
    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public String users(Model model) {
        model.addAttribute("users", users.allUsers());
        return "admin/users";
    }

    @PostMapping("/users/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public String changeRole(@PathVariable("id") Long id, @RequestParam(name="role") Role role) {
        users.changeRole(id, role);
        return "redirect:/admin/users?roleChanged=true";
    }

    @PostMapping("/users/{id}/toggle-enabled")
    @PreAuthorize("hasRole('ADMIN')")
    public String toggleEnabled(@PathVariable("id") Long id) {
        users.toggleEnabled(id);
        return "redirect:/admin/users?statusChanged=true";
    }

    @PostMapping("/users/{id}/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public String deleteUser(@PathVariable("id") Long id) {
        users.deleteUser(id);
        return "redirect:/admin/users?userDeleted=true";
    }

    // Agency management
    @GetMapping("/agencies")
    @PreAuthorize("hasRole('ADMIN')")
    public String agencies(Model model) {
        model.addAttribute("agencies", agencyService.listAll());
        return "admin/agencies";
    }

    @GetMapping("/agencies/new")
    @PreAuthorize("hasRole('ADMIN')")
    public String agencyForm(Model model) {
        model.addAttribute("agency", new Agency());
        model.addAttribute("isEdit", false);
        return "admin/agency-form";
    }

    @GetMapping("/agencies/{id}/edit")
    @PreAuthorize("hasRole('ADMIN')")
    public String editAgencyForm(@PathVariable("id") Long id, Model model) {
        model.addAttribute("agency", agencyService.findById(id));
        model.addAttribute("isEdit", true);
        return "admin/agency-form";
    }

    @PostMapping("/agencies")
    @PreAuthorize("hasRole('ADMIN')")
    public String createAgency(@ModelAttribute Agency agency) {
        agencyService.create(agency);
        return "redirect:/admin/agencies?created=true";
    }

    @PostMapping("/agencies/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public String updateAgency(@PathVariable("id") Long id, @ModelAttribute Agency agency) {
        agency.setId(id);
        agencyService.update(agency);
        return "redirect:/admin/agencies?updated=true";
    }

    @PostMapping("/agencies/{id}/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public String deleteAgency(@PathVariable("id") Long id) {
        AgencyService.DeleteResult result = agencyService.delete(id);
        if (!result.deleted()) {
            return "redirect:/admin/agencies?deleteBlocked=true&projectCount=" + result.projectCount()
                    + "&userCount=" + result.userCount();
        }
        return "redirect:/admin/agencies?deleted=true";
    }

    @PostMapping("/projects/{id}/delete")
    public String deleteProject(@PathVariable("id") Long id) {
        projectService.delete(id);
        return "redirect:/projects?projectDeleted=true";
    }

    @PostMapping("/applications/{id}/review")
    public String reviewProjectApplication(@PathVariable("id") Long id,
                                           @RequestParam(name="status") ProjectApplicationStatus status,
                                           @RequestParam(name="comment", required=false) String comment,
                                           Authentication auth) {
        ProjectApplication application = projectApplications.review(id, users.currentUser(auth), status, comment);
        return "redirect:/projects/" + application.getProject().getId() + "?applicationReviewed=true";
    }

    @GetMapping("/submissions")
    public String milestoneSubmissions(@RequestParam(name="reviewed", defaultValue="false") boolean reviewed, Model model) {
        var all = milestoneSubmissions.allForAdmin();
        var pending = all.stream().filter(s -> s.getStatus() == MilestoneSubmissionStatus.PENDING).toList();
        var decided = all.stream().filter(s -> s.getStatus() != MilestoneSubmissionStatus.PENDING).toList();
        model.addAttribute("pendingSubmissions", pending);
        model.addAttribute("decidedSubmissions", decided);
        model.addAttribute("reviewed", reviewed);
        return "admin/submissions";
    }

    @PostMapping("/submissions/{id}/review")
    public String reviewMilestoneSubmission(@PathVariable("id") Long id,
                                            @RequestParam(name="status") MilestoneSubmissionStatus status,
                                            @RequestParam(name="comment", required=false) String comment,
                                            Authentication auth) {
        milestoneSubmissions.review(id, users.currentUser(auth), status, comment);
        return "redirect:/admin/submissions?reviewed=true";
    }
}
