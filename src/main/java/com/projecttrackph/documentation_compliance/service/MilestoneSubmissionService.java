package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.MilestoneRepository;
import com.projecttrackph.documentation_compliance.repository.MilestoneSubmissionFileRepository;
import com.projecttrackph.documentation_compliance.repository.MilestoneSubmissionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class MilestoneSubmissionService {
    private final MilestoneSubmissionRepository submissions;
    private final MilestoneSubmissionFileRepository submissionFiles;
    private final MilestoneRepository milestoneRepo;
    private final MilestoneService milestones;
    private final FileStorageService storage;
    private final AccessService access;
    private final AuditService audit;
    private final NotificationService notifications;

    public MilestoneSubmissionService(MilestoneSubmissionRepository submissions,
                                      MilestoneSubmissionFileRepository submissionFiles,
                                      MilestoneRepository milestoneRepo,
                                      MilestoneService milestones,
                                      FileStorageService storage,
                                      AccessService access,
                                      AuditService audit,
                                      NotificationService notifications) {
        this.submissions = submissions;
        this.submissionFiles = submissionFiles;
        this.milestoneRepo = milestoneRepo;
        this.milestones = milestones;
        this.storage = storage;
        this.access = access;
        this.audit = audit;
        this.notifications = notifications;
    }

    @Transactional
    public MilestoneSubmission submitProof(Project project,
                                           Long milestoneId,
                                           AppUser submitter,
                                           String message,
                                           List<MultipartFile> images,
                                           List<MultipartFile> files) {
        if (submitter == null || submitter.getRole() != Role.USER || !submitter.isEnabled() || !submitter.isApproved()) {
            throw new SecurityException("Only active, approved users can submit milestone proof.");
        }
        if (!access.canAccessProject(project, submitter)) {
            throw new SecurityException("You do not have access to this project.");
        }
        Milestone milestone = milestoneRepo.findById(milestoneId)
                .orElseThrow(() -> new IllegalArgumentException("Milestone not found."));
        if (milestone.getProject() == null || !milestone.getProject().getId().equals(project.getId())) {
            throw new IllegalArgumentException("Milestone does not belong to this project.");
        }
        if (!milestones.hasApprovedApplicant(project)) {
            throw new IllegalArgumentException("Milestones are locked until at least one applicant has all submitted files approved by an administrator.");
        }
        if (milestones.isLocked(project, milestone)) {
            throw new IllegalArgumentException("This milestone is locked until the previous milestone is completed.");
        }
        if (milestone.getStatus() == MilestoneStatus.COMPLETED) {
            throw new IllegalArgumentException("This milestone is already completed.");
        }
        if (submissions.existsByMilestone_IdAndStatus(milestone.getId(), MilestoneSubmissionStatus.PENDING)) {
            throw new IllegalArgumentException("A proof submission for this milestone is already awaiting administrator approval.");
        }

        String trimmedMessage = message == null || message.isBlank() ? null : message.trim();
        if (trimmedMessage != null && trimmedMessage.length() > 3000) {
            throw new IllegalArgumentException("Proof message must be 3,000 characters or fewer.");
        }

        List<MultipartFile> validImages = nonEmptyFiles(images);
        List<MultipartFile> validFiles = nonEmptyFiles(files);
        if (trimmedMessage == null && validImages.isEmpty() && validFiles.isEmpty()) {
            throw new IllegalArgumentException("Please enter a proof message or attach at least one image or file.");
        }

        List<String> storedNamesForRollback = new ArrayList<>();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        storedNamesForRollback.forEach(storage::deleteStoredFile);
                    }
                }
            });
        }

        MilestoneSubmission submission = new MilestoneSubmission();
        submission.setMilestone(milestone);
        submission.setProject(project);
        submission.setSubmittedBy(submitter);
        submission.setMessage(trimmedMessage);
        submission.setStatus(MilestoneSubmissionStatus.PENDING);

        for (MultipartFile img : validImages) {
            FileStorageService.StoredFile stored = storage.storeImage(img);
            storedNamesForRollback.add(stored.storedFilename());
            submission.addFile(toSubmissionFile(stored, true));
        }
        for (MultipartFile file : validFiles) {
            FileStorageService.StoredFile stored = storage.store(file);
            storedNamesForRollback.add(stored.storedFilename());
            boolean isImage = storage.isImageFilename(stored.originalFilename())
                    || (stored.contentType() != null && stored.contentType().toLowerCase(Locale.ROOT).startsWith("image/"));
            submission.addFile(toSubmissionFile(stored, isImage));
        }

        milestone.setStatus(MilestoneStatus.IN_PROGRESS);
        milestoneRepo.save(milestone);

        MilestoneSubmission saved = submissions.save(submission);
        audit.log(AuditAction.MILESTONE_SUBMISSION_CREATED,
                "Submitted proof for milestone '" + milestone.getTitle() + "' on project #" + project.getId(),
                "MilestoneSubmission", saved.getId());
        notifications.milestoneSubmissionSubmitted(saved);
        return saved;
    }

    @Transactional
    public MilestoneSubmission review(Long submissionId, AppUser reviewer, MilestoneSubmissionStatus status, String comment) {
        if (reviewer == null || reviewer.getRole() != Role.ADMIN) {
            throw new SecurityException("Only administrators can review milestone submissions.");
        }
        if (status != MilestoneSubmissionStatus.APPROVED && status != MilestoneSubmissionStatus.REJECTED) {
            throw new IllegalArgumentException("Choose approve or reject for a milestone submission review.");
        }
        MilestoneSubmission submission = submissions.findById(submissionId)
                .orElseThrow(() -> new IllegalArgumentException("Milestone submission not found."));
        if (submission.getStatus() != MilestoneSubmissionStatus.PENDING) {
            throw new IllegalArgumentException("This milestone submission has already been reviewed.");
        }
        if (comment != null && comment.length() > 1500) {
            throw new IllegalArgumentException("Review note cannot exceed 1,500 characters.");
        }

        Milestone milestone = submission.getMilestone();
        if (status == MilestoneSubmissionStatus.APPROVED && milestones.isLocked(submission.getProject(), milestone)) {
            throw new IllegalArgumentException("Cannot approve this milestone while a previous milestone is still incomplete.");
        }

        submission.setStatus(status);
        submission.setReviewComment(comment == null || comment.isBlank() ? null : comment.trim());
        submission.setReviewedBy(reviewer);
        submission.setReviewedAt(LocalDateTime.now());
        MilestoneSubmission saved = submissions.save(submission);

        if (status == MilestoneSubmissionStatus.APPROVED) {
            milestone.setStatus(MilestoneStatus.COMPLETED);
            milestoneRepo.save(milestone);
        } else if (milestone.getStatus() == MilestoneStatus.IN_PROGRESS) {
            milestone.setStatus(MilestoneStatus.PENDING);
            milestoneRepo.save(milestone);
        }

        AuditAction action = status == MilestoneSubmissionStatus.APPROVED
                ? AuditAction.MILESTONE_SUBMISSION_APPROVED
                : AuditAction.MILESTONE_SUBMISSION_REJECTED;
        audit.log(action,
                status + " milestone submission #" + saved.getId() + " for milestone '" + milestone.getTitle() + "'",
                "MilestoneSubmission", saved.getId());
        notifications.milestoneSubmissionReviewed(saved);
        return saved;
    }

    public Map<Long, List<MilestoneSubmission>> byMilestoneForProject(Project project) {
        Map<Long, List<MilestoneSubmission>> grouped = new LinkedHashMap<>();
        for (MilestoneSubmission submission : submissions.findDetailedByProject(project)) {
            grouped.computeIfAbsent(submission.getMilestone().getId(), ignored -> new ArrayList<>()).add(submission);
        }
        return grouped;
    }

    public List<MilestoneSubmission> forUser(AppUser user) {
        return submissions.findDetailedBySubmittedBy(user);
    }

    public List<MilestoneSubmission> allForAdmin() {
        return submissions.findAllDetailed();
    }

    public List<MilestoneSubmission> pendingForAdmin() {
        return submissions.findByStatusOrderBySubmittedAtAsc(MilestoneSubmissionStatus.PENDING);
    }

    public long pendingCount() {
        return submissions.countByStatus(MilestoneSubmissionStatus.PENDING);
    }

    public MilestoneSubmissionFile fileById(Long fileId) {
        return submissionFiles.findDetailedById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("Submission file not found."));
    }

    @Transactional
    public void deleteForProject(Project project) {
        List<MilestoneSubmission> projectSubmissions = submissions.findDetailedByProject(project);
        List<String> storedFilenames = new ArrayList<>();
        for (MilestoneSubmission submission : projectSubmissions) {
            for (MilestoneSubmissionFile file : submission.getFiles()) {
                storedFilenames.add(file.getStoredFilename());
            }
        }
        submissions.deleteAll(projectSubmissions);
        if (storedFilenames.isEmpty()) return;

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_COMMITTED) {
                        storedFilenames.forEach(storage::deleteStoredFile);
                    }
                }
            });
        } else {
            storedFilenames.forEach(storage::deleteStoredFile);
        }
    }

    private List<MultipartFile> nonEmptyFiles(List<MultipartFile> input) {
        if (input == null || input.isEmpty()) return List.of();
        return input.stream().filter(f -> f != null && !f.isEmpty()).toList();
    }

    private MilestoneSubmissionFile toSubmissionFile(FileStorageService.StoredFile stored, boolean image) {
        MilestoneSubmissionFile file = new MilestoneSubmissionFile();
        file.setOriginalFilename(stored.originalFilename());
        file.setStoredFilename(stored.storedFilename());
        file.setContentType(stored.contentType());
        file.setFileSize(stored.size());
        file.setSha256(stored.sha256());
        file.setImage(image);
        return file;
    }
}
