package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.ProjectApplicationRepository;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ProjectApplicationService {
    private final ProjectApplicationRepository applications;
    private final NotificationService notifications;
    private final AuditService audit;
    private final FileStorageService storage;

    public ProjectApplicationService(ProjectApplicationRepository applications, NotificationService notifications,
                                     AuditService audit, FileStorageService storage) {
        this.applications = applications;
        this.notifications = notifications;
        this.audit = audit;
        this.storage = storage;
    }

    @Transactional
    public ProjectApplication apply(Project project, AppUser applicant, MultipartFile file) {
        if (applicant == null || applicant.getRole() != Role.USER || !applicant.isEnabled() || !applicant.isApproved()) {
            throw new SecurityException("Only active, approved users can apply to projects.");
        }
        if (project == null || project.getAgency() == null || applicant.getAgency() == null
                || !project.getAgency().getId().equals(applicant.getAgency().getId())) {
            throw new SecurityException("This project is not available to your agency.");
        }
        if (project.getStatus() != ProjectStatus.ACTIVE) {
            throw new IllegalArgumentException("Applications are open only for active projects.");
        }
        if (project.getOwner() != null && project.getOwner().getId().equals(applicant.getId())) {
            throw new IllegalArgumentException("You cannot apply to a project you own.");
        }
        if (applications.existsByProject_IdAndApplicant_Id(project.getId(), applicant.getId())) {
            throw new IllegalArgumentException("You have already applied to this project.");
        }
        FileStorageService.StoredFile stored = storage.store(file);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) storage.deleteStoredFile(stored.storedFilename());
                }
            });
        }

        ProjectApplication application = new ProjectApplication();
        application.setProject(project);
        application.setApplicant(applicant);
        application.setOriginalFilename(stored.originalFilename());
        application.setStoredFilename(stored.storedFilename());
        application.setContentType(stored.contentType());
        application.setFileSize(stored.size());
        application.setSha256(stored.sha256());
        ProjectApplication saved = applications.save(application);
        audit.log(AuditAction.PROJECT_APPLICATION_SUBMITTED, "Submitted a project application with an attachment", "ProjectApplication", saved.getId());
        notifications.applicationSubmitted(saved);
        return saved;
    }

    @Transactional
    public ProjectApplication review(Long id, AppUser reviewer, ProjectApplicationStatus status, String comment) {
        if (reviewer == null || reviewer.getRole() != Role.ADMIN) {
            throw new SecurityException("Only administrators can review project applications.");
        }
        if (status != ProjectApplicationStatus.APPROVED && status != ProjectApplicationStatus.REJECTED) {
            throw new IllegalArgumentException("Choose approve or reject for an application review.");
        }
        ProjectApplication application = applications.findById(id).orElseThrow(() -> new IllegalArgumentException("Project application not found."));
        if (application.getStatus() != ProjectApplicationStatus.PENDING) {
            throw new IllegalArgumentException("This application has already been reviewed.");
        }
        if (comment != null && comment.length() > 2000) {
            throw new IllegalArgumentException("Review comment must be 2,000 characters or fewer.");
        }

        application.setStatus(status);
        application.setAdminComment(comment == null || comment.isBlank() ? null : comment.trim());
        application.setReviewedBy(reviewer);
        application.setReviewedAt(LocalDateTime.now());
        ProjectApplication saved = applications.save(application);
        audit.log(AuditAction.PROJECT_APPLICATION_REVIEWED, "Reviewed a project application as " + status,
                "ProjectApplication", saved.getId());
        notifications.applicationReviewed(saved);
        return saved;
    }

    public List<ProjectApplication> forProject(Project project) {
        return applications.findByProjectOrderByAppliedAtDesc(project);
    }

    public Optional<ProjectApplication> forApplicant(Project project, AppUser applicant) {
        if (project == null || project.getId() == null || applicant == null || applicant.getId() == null) return Optional.empty();
        return applications.findByProject_IdAndApplicant_Id(project.getId(), applicant.getId());
    }

    public ApplicationAttachment attachmentForAdmin(Long id, AppUser reviewer) {
        if (reviewer == null || reviewer.getRole() != Role.ADMIN) {
            throw new SecurityException("Only administrators can view application files.");
        }
        ProjectApplication application = applications.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Project application not found."));
        if (application.getStoredFilename() == null || application.getStoredFilename().isBlank()) {
            throw new IllegalArgumentException("This application has no uploaded file.");
        }
        Resource resource = storage.load(application.getStoredFilename());
        audit.log(AuditAction.PROJECT_APPLICATION_FILE_VIEWED, "Viewed a project application attachment", "ProjectApplication", application.getId());
        return new ApplicationAttachment(resource, application.getOriginalFilename());
    }

    public record ApplicationAttachment(Resource resource, String originalFilename) {}

    @Transactional
    public void deleteForProject(Project project) {
        List<ProjectApplication> projectApplications = applications.findByProjectOrderByAppliedAtDesc(project);
        List<String> storedFilenames = projectApplications.stream().map(ProjectApplication::getStoredFilename)
                .filter(name -> name != null && !name.isBlank()).toList();
        applications.deleteAll(projectApplications);
        if (storedFilenames.isEmpty()) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    storedFilenames.forEach(storage::deleteStoredFile);
                }
            });
        } else {
            storedFilenames.forEach(storage::deleteStoredFile);
        }
    }
}
