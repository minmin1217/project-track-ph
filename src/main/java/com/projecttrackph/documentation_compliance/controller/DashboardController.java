package com.projecttrackph.documentation_compliance.controller;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.AuditLogRepository;
import com.projecttrackph.documentation_compliance.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import java.util.List;

@Controller
public class DashboardController {
    private final UserService users;
    private final ProjectService projects;
    private final DocumentService documents;
    private final ComplianceServiceSnapshot compliance;
    private final NotificationService notifications;
    private final ComplianceService complianceService;
    private final AuditLogRepository audits;

    public DashboardController(UserService users, ProjectService projects, DocumentService documents,
                               ComplianceServiceSnapshot compliance, ComplianceService complianceService,
                               NotificationService notifications, AuditLogRepository audits) {
        this.users = users; this.projects = projects; this.documents = documents; this.compliance = compliance;
        this.complianceService = complianceService; this.notifications = notifications; this.audits = audits;
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication auth, Model model) {
        AppUser current = users.currentUser(auth);
        model.addAttribute("currentUser", current);
        model.addAttribute("unreadCount", notifications.unread(current));

        List<Project> allUserProjects = projects.listFor(current, "");
        model.addAttribute("projectTotal", current.getRole() == Role.ADMIN ? projects.total() : allUserProjects.size());
        model.addAttribute("activeProjects", current.getRole() == Role.ADMIN ? projects.active() : allUserProjects.stream().filter(p -> p.getStatus() == ProjectStatus.ACTIVE).count());
        model.addAttribute("atRiskProjects", current.getRole() == Role.ADMIN ? projects.atRisk() : allUserProjects.stream().filter(p -> p.getStatus() == ProjectStatus.AT_RISK).count());

        long pendingDocsCount = current.getRole() == Role.ADMIN
                ? documents.pending()
                : allUserProjects.stream().mapToLong(p -> documents.forProject(p).stream().filter(d -> d.getStatus() == DocumentStatus.PENDING).count()).sum();

        long pendingReqsCount = current.getRole() == Role.ADMIN
                ? compliance.pending()
                : allUserProjects.stream().mapToLong(p -> complianceService.forProject(p).stream().filter(r -> r.getStatus() == ComplianceStatus.PENDING).count()).sum();

        model.addAttribute("pendingDocs", pendingDocsCount);
        model.addAttribute("pendingRequirements", pendingReqsCount);

        var visibleProjects = allUserProjects.stream().limit(6).toList();
        model.addAttribute("projects", visibleProjects);
        java.util.Map<Long, Integer> projectProgress = new java.util.HashMap<>();
        visibleProjects.forEach(p -> projectProgress.put(p.getId(), projects.progress(p)));
        model.addAttribute("projectProgress", projectProgress);
        if (current.getRole() == Role.ADMIN) {
            model.addAttribute("recentAudits", audits.findTop20ByOrderByCreatedAtDesc(org.springframework.data.domain.PageRequest.of(0, 8)));
        } else {
            model.addAttribute("recentAudits", java.util.Collections.emptyList());
        }
        return "dashboard";
    }
}
