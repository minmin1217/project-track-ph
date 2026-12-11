package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;

@Service
public class ProjectService {
    private final ProjectRepository projects;
    private final ComplianceService compliance;
    private final MilestoneService milestones;
    private final AuditService audit;
    private final NotificationService notifications;
    private final DocumentService documents;
    private final ProjectApplicationService applications;
    private final ProjectPresetService projectPresets;
    private final MilestoneSubmissionService milestoneSubmissions;

    public ProjectService(ProjectRepository projects, ComplianceService compliance, MilestoneService milestones,
                          AuditService audit, NotificationService notifications, DocumentService documents,
                          ProjectApplicationService applications, ProjectPresetService projectPresets,
                          MilestoneSubmissionService milestoneSubmissions) {
        this.projects = projects; this.compliance = compliance; this.milestones = milestones; this.audit = audit;
        this.notifications = notifications; this.documents = documents; this.applications = applications;
        this.projectPresets = projectPresets; this.milestoneSubmissions = milestoneSubmissions;
    }

    @Transactional
    public ProjectCreationResult create(Project project, String presetId) {
        ProjectPresetService.ProjectPreset preset = projectPresets.findById(presetId)
                .orElse(null);
        if (presetId != null && !presetId.isBlank() && preset == null) {
            throw new IllegalArgumentException("Unknown project preset.");
        }
        project.setPresetId(preset == null ? null : preset.id());
        if (preset != null) project.setCategory(preset.category());
        Project saved = projects.save(project);
        if (preset != null) compliance.addPresetRequirements(saved, projectPresets.majorRequirements(preset));
        milestones.ensureDefaultPlan(saved);
        audit.log(AuditAction.PROJECT_CREATED, "Created project: " + saved.getTitle(), "Project", saved.getId());
        int notifiedUsers = notifications.projectAvailable(saved, saved.getOwner());
        return new ProjectCreationResult(saved, notifiedUsers);
    }

    @Transactional
    public Project update(Project project, Long previousAgencyId, AppUser actor) {
        Project saved = projects.save(project);
        audit.log(AuditAction.PROJECT_UPDATED, "Updated project: " + saved.getTitle(), "Project", saved.getId());
        Long currentAgencyId = saved.getAgency() == null ? null : saved.getAgency().getId();
        if (currentAgencyId != null && !currentAgencyId.equals(previousAgencyId)) {
            notifications.projectAvailable(saved, actor);
        }
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        Project project = projects.findById(id).orElseThrow(() -> new IllegalArgumentException("Project not found."));
        Long projectId = project.getId();
        String title = project.getTitle();

        applications.deleteForProject(project);
        documents.deleteForProject(project);
        compliance.deleteForProject(project);
        milestoneSubmissions.deleteForProject(project);
        milestones.deleteForProject(project);
        notifications.deleteForProject(projectId);
        projects.delete(project);
        audit.log(AuditAction.PROJECT_DELETED, "Deleted project and its related records: " + title, "Project", projectId);
    }

    public List<Project> listFor(AppUser user, String q) {
        if (q != null && !q.isBlank()) {
            List<Project> found = projects.search(q.trim());
            if (user.getRole() == Role.ADMIN) return found;
            if (user.getAgency() == null) return List.of();
            return found.stream().filter(p -> p.getAgency() != null && p.getAgency().getId().equals(user.getAgency().getId())).toList();
        }
        if (user.getRole() == Role.ADMIN) return projects.findAllByOrderByUpdatedAtDesc();
        if (user.getAgency() == null) return List.of();
        return projects.findByAgencyOrderByUpdatedAtDesc(user.getAgency());
    }

    public long total() { return projects.count(); }
    public long active() { return projects.countByStatus(ProjectStatus.ACTIVE); }
    public long atRisk() { return projects.countByStatus(ProjectStatus.AT_RISK); }
    public long completed() { return projects.countByStatus(ProjectStatus.COMPLETED); }

    public int progress(Project project) {
        return milestones.progress(project);
    }

    @Transactional
    public void changeStatus(Project project, ProjectStatus status) {
        ProjectStatus old = project.getStatus();
        if (old != status) {
            project.setStatus(status);
            projects.save(project);
            audit.log(AuditAction.PROJECT_STATUS_CHANGED, "Project status changed from " + old + " to " + status, "Project", project.getId());
        }
    }

    public boolean isOverdue(Project p) { return p.getTargetDate() != null && p.getTargetDate().isBefore(LocalDate.now()) && p.getStatus() != ProjectStatus.COMPLETED; }

    public record ProjectCreationResult(Project project, int notifiedUsers) {}
}
