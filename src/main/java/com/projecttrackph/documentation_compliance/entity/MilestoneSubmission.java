package com.projecttrackph.documentation_compliance.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "milestone_submissions", indexes = {
    @Index(name = "idx_ms_sub_milestone", columnList = "milestone_id,submitted_at"),
    @Index(name = "idx_ms_sub_project", columnList = "project_id,submitted_at"),
    @Index(name = "idx_ms_sub_status", columnList = "status,submitted_at")
})
public class MilestoneSubmission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "milestone_id", nullable = false)
    private Milestone milestone;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitted_by_id", nullable = false)
    private AppUser submittedBy;

    @Column(length = 3000)
    private String message;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private MilestoneSubmissionStatus status = MilestoneSubmissionStatus.PENDING;

    @Column(length = 1500)
    private String reviewComment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_id")
    private AppUser reviewedBy;

    @Column(nullable = false, updatable = false)
    private LocalDateTime submittedAt;

    private LocalDateTime reviewedAt;

    @OneToMany(mappedBy = "submission", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<MilestoneSubmissionFile> files = new ArrayList<>();

    @PrePersist
    void prePersist() {
        submittedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Milestone getMilestone() { return milestone; }
    public void setMilestone(Milestone milestone) { this.milestone = milestone; }
    public Project getProject() { return project; }
    public void setProject(Project project) { this.project = project; }
    public AppUser getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(AppUser submittedBy) { this.submittedBy = submittedBy; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public MilestoneSubmissionStatus getStatus() { return status; }
    public void setStatus(MilestoneSubmissionStatus status) { this.status = status; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public AppUser getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(AppUser reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public List<MilestoneSubmissionFile> getFiles() { return files; }
    public void addFile(MilestoneSubmissionFile file) {
        file.setSubmission(this);
        this.files.add(file);
    }
}
