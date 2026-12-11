package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.ComplianceRequirementRepository;
import com.projecttrackph.documentation_compliance.repository.NotificationRepository;
import com.projecttrackph.documentation_compliance.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class NotificationService {
    private final ComplianceRequirementRepository requirements;
    private final com.projecttrackph.documentation_compliance.repository.MilestoneRepository milestones;
    private final NotificationRepository notifications;
    private final AppUserRepository users;
    private final AuditService audit;
    private final int[] daysBefore;
    private final boolean enabled;

    public NotificationService(ComplianceRequirementRepository requirements, NotificationRepository notifications,
                               AppUserRepository users, AuditService audit,
                               com.projecttrackph.documentation_compliance.repository.MilestoneRepository milestones,
                               @Value("${app.notifications.days-before:7,3,1}") String days,
                               @Value("${app.notifications.enabled:true}") boolean enabled) {
        this.requirements = requirements; this.notifications = notifications; this.users = users; this.audit = audit; this.milestones = milestones; this.enabled = enabled;
        this.daysBefore = java.util.Arrays.stream(days.split(",")).map(String::trim).filter(s -> !s.isBlank()).mapToInt(Integer::parseInt).toArray();
    }

    @Transactional
    public int projectAvailable(Project project, AppUser actor) {
        if (!enabled || project == null || project.getId() == null || project.getAgency() == null) return 0;
        int sent = 0;

        for (AppUser recipient : users.findByAgency_IdAndEnabledTrueAndApprovedTrue(project.getAgency().getId())) {
            if (actor != null && actor.getId() != null && actor.getId().equals(recipient.getId())) continue;

            String key = "PROJECT:" + project.getId() + ":AVAILABLE:" + recipient.getId();
            if (notifications.findByDedupeKey(key).isPresent()) continue;

            Notification notification = new Notification();
            notification.setUser(recipient);
            notification.setTitle("New project available to your agency");
            notification.setMessage("Project '" + project.getTitle() + "' is available to your agency. Review it and apply if interested.");
            notification.setSeverity("INFO");
            notification.setDedupeKey(key);
            notification.setProjectId(project.getId());
            Notification saved = notifications.save(notification);
            audit.log(AuditAction.NOTIFICATION_CREATED,
                    "Created project notification for agency member", "Notification", saved.getId());
            sent++;
        }
        return sent;
    }

    @Transactional
    public void applicationSubmitted(ProjectApplication application) {
        if (!enabled || application == null || application.getId() == null) return;
        Project project = application.getProject();
        AppUser recipient = project == null ? null : project.getOwner();
        if (recipient == null || !recipient.isEnabled() || !recipient.isApproved()) return;

        String key = "APPLICATION:" + application.getId() + ":SUBMITTED:" + recipient.getId();
        if (notifications.findByDedupeKey(key).isPresent()) return;

        Notification notification = new Notification();
        notification.setUser(recipient);
        notification.setTitle("New project application");
        notification.setMessage(application.getApplicant().getFullName() + " applied to '" + project.getTitle() + "'.");
        notification.setSeverity("INFO");
        notification.setDedupeKey(key);
        notification.setProjectId(project.getId());
        Notification saved = notifications.save(notification);
        audit.log(AuditAction.NOTIFICATION_CREATED, "Created project application notification", "Notification", saved.getId());
    }

    @Transactional
    public void applicationReviewed(ProjectApplication application) {
        if (!enabled || application == null || application.getId() == null) return;
        String key = "APPLICATION:" + application.getId() + ":REVIEWED:" + application.getApplicant().getId();
        if (notifications.findByDedupeKey(key).isPresent()) return;

        Notification notification = new Notification();
        notification.setUser(application.getApplicant());
        notification.setTitle("Project application reviewed");
        notification.setMessage("Your application for '" + application.getProject().getTitle() + "' was "
                + application.getStatus().name().toLowerCase(java.util.Locale.ROOT) + ".");
        notification.setSeverity("INFO");
        notification.setDedupeKey(key);
        notification.setProjectId(application.getProject().getId());
        Notification saved = notifications.save(notification);
        audit.log(AuditAction.NOTIFICATION_CREATED, "Created application review notification", "Notification", saved.getId());
    }

    @Transactional
    public void milestoneSubmissionSubmitted(MilestoneSubmission submission) {
        if (!enabled || submission == null || submission.getId() == null) return;
        Project project = submission.getProject();
        Milestone milestone = submission.getMilestone();
        if (project == null || milestone == null) return;
        for (AppUser admin : users.findByRoleAndEnabledTrue(Role.ADMIN)) {
            String key = "MILESTONE_SUB:" + submission.getId() + ":SUBMITTED:" + admin.getId();
            if (notifications.findByDedupeKey(key).isPresent()) continue;
            Notification n = new Notification();
            n.setUser(admin);
            n.setTitle("Milestone proof submitted");
            String msg = submission.getSubmittedBy().getFullName() + " submitted proof for milestone '"
                    + milestone.getTitle() + "' in '" + project.getTitle() + "'.";
            n.setMessage(msg.length() > 1200 ? msg.substring(0, 1200) : msg);
            n.setSeverity("INFO");
            n.setDedupeKey(key);
            n.setProjectId(project.getId());
            Notification saved = notifications.save(n);
            audit.log(AuditAction.NOTIFICATION_CREATED, "Created milestone submission notification", "Notification", saved.getId());
        }
    }

    @Transactional
    public void milestoneSubmissionReviewed(MilestoneSubmission submission) {
        if (!enabled || submission == null || submission.getId() == null) return;
        AppUser recipient = submission.getSubmittedBy();
        if (recipient == null || !recipient.isEnabled()) return;
        String key = "MILESTONE_SUB:" + submission.getId() + ":REVIEWED:" + recipient.getId();
        if (notifications.findByDedupeKey(key).isPresent()) return;

        Notification n = new Notification();
        n.setUser(recipient);
        boolean approved = submission.getStatus() == MilestoneSubmissionStatus.APPROVED;
        n.setTitle(approved ? "Milestone proof approved" : "Milestone proof rejected");
        n.setMessage("Your submission for milestone '" + submission.getMilestone().getTitle()
                + "' in '" + submission.getProject().getTitle() + "' was "
                + (approved ? "approved. The milestone is now completed." : "rejected. Please review the note and resubmit."));
        n.setSeverity(approved ? "INFO" : "WARNING");
        n.setDedupeKey(key);
        n.setProjectId(submission.getProject().getId());
        Notification saved = notifications.save(n);
        audit.log(AuditAction.NOTIFICATION_CREATED, "Created milestone submission review notification", "Notification", saved.getId());
    }

    @Transactional
    public void deleteForProject(Long projectId) {
        notifications.deleteAll(notifications.findByProjectId(projectId));
    }

    @Scheduled(cron = "0 15 * * * *")
    @Transactional
    public void scheduledScan() { if (enabled) scan(); }

    @Transactional
    public void scan() {
        LocalDate today = LocalDate.now();
        for (ComplianceRequirement r : requirements.findAllWithProjectAndOwner()) {
            if (r.getProject() == null || r.getProject().getOwner() == null) continue;
            if (r.getStatus() == ComplianceStatus.COMPLIANT) continue;
            long days = java.time.temporal.ChronoUnit.DAYS.between(today, r.getDueDate());
            if (days < 0) createRequirement(r, "OVERDUE", "Overdue compliance requirement", "Requirement '" + r.getName() + "' is overdue.");
            else for (int d : daysBefore) if (days == d) createRequirement(r, "WARNING", "Upcoming compliance deadline", "Requirement '" + r.getName() + "' is due in " + d + " day(s).");
        }
        for (Milestone m : milestones.findAllWithProjectAndOwner()) {
            if (m.getProject() == null || m.getProject().getOwner() == null || m.getStatus() == MilestoneStatus.COMPLETED) continue;
            long days = java.time.temporal.ChronoUnit.DAYS.between(today, m.getDueDate());
            if (days < 0) createMilestone(m, "OVERDUE", "Overdue project milestone", "Milestone '" + m.getTitle() + "' is overdue.");
            else for (int d : daysBefore) if (days == d) createMilestone(m, "WARNING", "Upcoming milestone", "Milestone '" + m.getTitle() + "' is due in " + d + " day(s).");
        }
    }

    private void createRequirement(ComplianceRequirement r, String severity, String title, String message) {
        String key = "REQ:" + r.getId() + ":" + LocalDate.now() + ":" + severity;
        if (notifications.findByDedupeKey(key).isPresent()) return;
        Notification n = new Notification();
        n.setUser(r.getProject().getOwner()); n.setTitle(title); n.setMessage(message); n.setSeverity(severity);
        n.setDedupeKey(key); n.setProjectId(r.getProject().getId());
        notifications.save(n);
        audit.log(AuditAction.NOTIFICATION_CREATED, "Created compliance notification for requirement " + r.getId(), "Notification", n.getId());
    }


    private void createMilestone(Milestone m, String severity, String title, String message) {
        String key = "MILESTONE:" + m.getId() + ":" + LocalDate.now() + ":" + severity;
        if (notifications.findByDedupeKey(key).isPresent()) return;
        Notification n = new Notification();
        n.setUser(m.getProject().getOwner()); n.setTitle(title); n.setMessage(message); n.setSeverity(severity);
        n.setDedupeKey(key); n.setProjectId(m.getProject().getId());
        Notification saved = notifications.save(n);
        audit.log(AuditAction.NOTIFICATION_CREATED, "Created milestone notification for " + m.getId(), "Notification", saved.getId());
    }

    public List<Notification> forUser(AppUser user) { return notifications.findByUserOrderByCreatedAtDesc(user); }
    public long unread(AppUser user) { return notifications.countByUserAndReadAtIsNull(user); }

    @Transactional
    public void markRead(Long id, AppUser user) {
        Notification n = notifications.findById(id).orElseThrow();
        if (!n.getUser().getId().equals(user.getId())) throw new SecurityException("Notification access denied.");
        n.setReadAt(java.time.LocalDateTime.now());
        notifications.save(n);
        audit.log(AuditAction.NOTIFICATION_READ, "Marked notification as read", "Notification", id);
    }

    @Transactional
    public void markAllRead(AppUser user) {
        List<Notification> list = notifications.findByUserOrderByCreatedAtDesc(user);
        var now = java.time.LocalDateTime.now();
        for (Notification n : list) {
            if (n.getReadAt() == null) {
                n.setReadAt(now);
                notifications.save(n);
            }
        }
        audit.log(AuditAction.NOTIFICATION_READ, "Marked all notifications as read", "Notification", user.getId());
    }
}
