package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.DocumentRepository;
import com.projecttrackph.documentation_compliance.repository.ProjectRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AccessService {
    private final UserService userService;
    private final ProjectRepository projects;
    private final DocumentRepository documents;

    public AccessService(UserService userService, ProjectRepository projects, DocumentRepository documents) {
        this.userService = userService; this.projects = projects; this.documents = documents;
    }

    public AppUser current(Authentication auth) {
        AppUser user = userService.currentUser(auth);
        if (!user.isEnabled()) {
            throw new SecurityException("User account is disabled.");
        }
        if (!user.isApproved() && user.getRole() != Role.ADMIN) {
            throw new SecurityException("User account is pending administrator approval.");
        }
        return user;
    }

    public Project project(Long id, Authentication auth) {
        Project project = projects.findById(id).orElseThrow(() -> new IllegalArgumentException("Project not found"));
        ensureProjectAccess(project, auth);
        return project;
    }

    public Document document(Long id, Authentication auth) {
        Document doc = documents.findById(id).orElseThrow(() -> new IllegalArgumentException("Document not found"));
        ensureProjectAccess(doc.getProject(), auth);
        return doc;
    }

    public void ensureProjectAccess(Project project, Authentication auth) {
        AppUser user = current(auth);
        if (!canAccessProject(project, user)) {
            throw new SecurityException("You do not have access to this project.");
        }
    }

    public void ensureProjectManagement(Project project, Authentication auth) {
        AppUser user = current(auth);
        if (!canManage(project, user)) {
            throw new SecurityException("Only the project owner or an administrator can manage this project.");
        }
    }

    public void ensureAgencyAssignment(Agency agency, AppUser user) {
        if (user == null || !user.isEnabled() || (!user.isApproved() && user.getRole() != Role.ADMIN)) {
            throw new SecurityException("User is not allowed to assign projects to an agency.");
        }
        if (user.getRole() == Role.ADMIN) return;
        if (agency == null || agency.getId() == null || user.getAgency() == null
                || !agency.getId().equals(user.getAgency().getId())) {
            throw new SecurityException("You can only assign projects to your own agency.");
        }
    }

    /**
     * Checks if a user has view/read access to a project.
     * Admin: All projects.
     * User: Own agency's projects.
     */
    public boolean canAccessProject(Project project, AppUser user) {
        if (user == null || !user.isEnabled()) return false;
        if (!user.isApproved() && user.getRole() != Role.ADMIN) return false;
        if (user.getRole() == Role.ADMIN) return true;
        if (project == null || project.getAgency() == null || user.getAgency() == null) return false;
        return project.getAgency().getId().equals(user.getAgency().getId());
    }

    /**
     * SpEL helper method for @PreAuthorize expressions.
     * Checks if the authenticated user has management rights on a project (edit, add milestones, add requirements).
     * Admin: All projects.
     * User: Only projects they created.
     */
    public boolean isProjectOwner(Long projectId, Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) return false;
        try {
            AppUser user = current(auth);
            if (user.getRole() == Role.ADMIN) return true;
            return projects.existsByIdAndOwner_Id(projectId, user.getId());
        } catch (SecurityException ex) {
            return false;
        }
    }

    /**
     * Permission check: regular users in the project's agency can submit documents.
     * Administrators review submissions and cannot upload on a user's behalf.
     */
    public boolean canUploadDocument(Long projectId, Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) return false;
        try {
            AppUser user = current(auth);
            if (user.getRole() != Role.USER) return false;
            Project project = projects.findById(projectId).orElse(null);
            return canAccessProject(project, user);
        } catch (SecurityException ex) {
            return false;
        }
    }

    /**
     * Permission check: validate, approve, or reject a document.
     * Admin only (compliance officer). Regular users cannot review/approve documents.
     */
    public boolean canReviewDocument(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) return false;
        try {
            AppUser user = current(auth);
            return user.getRole() == Role.ADMIN;
        } catch (SecurityException ex) {
            return false;
        }
    }

    /**
     * Permission check: view audit logs and request audit reports.
     * Admin only.
     */
    public boolean canViewAuditLogs(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) return false;
        try {
            AppUser user = current(auth);
            return user.getRole() == Role.ADMIN;
        } catch (SecurityException ex) {
            return false;
        }
    }

    /**
     * Helper for Thymeleaf templates to check if current user can manage a project.
     */
    public boolean canManage(Project project, AppUser user) {
        if (user == null || !user.isEnabled()) return false;
        if (!user.isApproved() && user.getRole() != Role.ADMIN) return false;
        if (user.getRole() == Role.ADMIN) return true;
        return project != null && project.getId() != null
                && projects.existsByIdAndOwner_Id(project.getId(), user.getId());
    }
}
