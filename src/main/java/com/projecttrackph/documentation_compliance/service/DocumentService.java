package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.DocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class DocumentService {
    private final DocumentRepository documents;
    private final FileStorageService storage;
    private final ComplianceService compliance;
    private final AuditService audit;

    public DocumentService(DocumentRepository documents, FileStorageService storage,
                           ComplianceService compliance, AuditService audit) {
        this.documents = documents; this.storage = storage; this.compliance = compliance; this.audit = audit;
    }

    @Transactional
    public Document upload(Project project, ComplianceRequirement requirement, AppUser user, MultipartFile file, LocalDate expiryDate) {
        if (user == null || user.getRole() != Role.USER || !user.isEnabled() || !user.isApproved()) {
            throw new SecurityException("Only active, approved users can upload project documents.");
        }
        if (requirement != null && !requirement.getProject().getId().equals(project.getId())) {
            throw new IllegalArgumentException("Requirement does not belong to this project.");
        }
        if (requirement != null) {
            Document latest = documents.findTopByRequirementIdOrderByVersionDesc(requirement.getId());
            if (latest != null && (latest.getStatus() == DocumentStatus.PENDING || latest.getStatus() == DocumentStatus.APPROVED)) {
                throw new IllegalArgumentException(latest.getStatus() == DocumentStatus.APPROVED
                        ? "This requirement has already been approved and is locked."
                        : "A document for this requirement is currently pending review and is locked.");
            }
        }
        FileStorageService.StoredFile saved = storage.store(file);
        Document doc = new Document();
        doc.setProject(project); doc.setRequirement(requirement); doc.setUploadedBy(user);
        doc.setOriginalFilename(saved.originalFilename()); doc.setStoredFilename(saved.storedFilename());
        doc.setContentType(saved.contentType()); doc.setFileSize(saved.size()); doc.setSha256(saved.sha256());
        doc.setExpiryDate(expiryDate); doc.setVersion(nextVersion(requirement)); doc.setStatus(DocumentStatus.PENDING);
        Document result = documents.save(doc);
        if (requirement != null) requirement.setStatus(ComplianceStatus.SUBMITTED);
        compliance.sync(project);
        audit.log(AuditAction.DOCUMENT_UPLOADED, "Uploaded document for project #" + project.getId(), "Document", result.getId());
        return result;
    }

    private int nextVersion(ComplianceRequirement requirement) {
        if (requirement == null) return 1;
        Document latest = documents.findTopByRequirementIdOrderByVersionDesc(requirement.getId());
        return latest == null ? 1 : latest.getVersion() + 1;
    }


    public List<Document> forProject(Project project) { return documents.findByProjectOrderByUploadedAtDesc(project); }

    @Transactional
    public void deleteForProject(Project project) {
        List<Document> projectDocuments = documents.findByProjectOrderByUploadedAtDesc(project);
        List<String> storedFilenames = projectDocuments.stream().map(Document::getStoredFilename).collect(Collectors.toList());
        documents.deleteAll(projectDocuments);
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

    public long pending() { return documents.countByStatus(DocumentStatus.PENDING); }
    public long approved() { return documents.countByStatus(DocumentStatus.APPROVED); }
    public long rejected() { return documents.countByStatus(DocumentStatus.REJECTED); }

    @Transactional
    public Document review(Long documentId, DocumentStatus status, String comment) {
        Document doc = documents.findById(documentId).orElseThrow(() -> new IllegalArgumentException("Document not found."));
        return reviewDocument(doc, status, comment);
    }

    @Transactional
    public Document reviewForProject(Long projectId, Long documentId, DocumentStatus status, String comment) {
        Document doc = documents.findById(documentId).orElseThrow(() -> new IllegalArgumentException("Document not found."));
        if (doc.getProject() == null || !doc.getProject().getId().equals(projectId)) {
            throw new IllegalArgumentException("Document does not belong to this project.");
        }
        return reviewDocument(doc, status, comment);
    }

    private Document reviewDocument(Document doc, DocumentStatus status, String comment) {
        if (status != DocumentStatus.APPROVED && status != DocumentStatus.REJECTED) {
            throw new IllegalArgumentException("Only approval or rejection is allowed in the review action.");
        }
        if (comment != null && comment.length() > 1500) {
            throw new IllegalArgumentException("The review note cannot exceed 1,500 characters.");
        }
        if (doc.getStatus() != DocumentStatus.PENDING) {
            throw new IllegalArgumentException("This document has already been reviewed and is locked.");
        }
        doc.setStatus(status); doc.setReviewComment(comment); doc.setReviewedAt(LocalDateTime.now());
        Document reviewed = documents.save(doc);
        compliance.sync(doc.getProject());
        AuditAction action = status == DocumentStatus.APPROVED ? AuditAction.DOCUMENT_APPROVED : AuditAction.DOCUMENT_REJECTED;
        audit.log(action, status + " document #" + doc.getId() + " for project #" + doc.getProject().getId(), "Document", doc.getId());
        return reviewed;
    }
}
