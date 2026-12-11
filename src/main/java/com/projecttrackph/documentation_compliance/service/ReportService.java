package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.repository.AuditLogRepository;
import com.projecttrackph.documentation_compliance.repository.ComplianceRequirementRepository;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReportService {
    private final ProjectService projects;
    private final DocumentService documents;
    private final ComplianceServiceSnapshot compliance;
    private final AuditLogRepository audits;
    private final ComplianceRequirementRepository requirements;

    public ReportService(ProjectService projects, DocumentService documents, ComplianceServiceSnapshot compliance,
                         AuditLogRepository audits, ComplianceRequirementRepository requirements) {
        this.projects = projects; this.documents = documents; this.compliance = compliance; this.audits = audits;
        this.requirements = requirements;
    }

    public Map<String, Object> summary() {
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("totalProjects", projects.total());
        m.put("activeProjects", projects.active());
        m.put("atRiskProjects", projects.atRisk());
        m.put("completedProjects", projects.completed());
        m.put("pendingDocuments", documents.pending());
        m.put("approvedDocuments", documents.approved());
        m.put("rejectedDocuments", documents.rejected());
        m.put("pendingRequirements", compliance.pending());
        m.put("compliantRequirements", compliance.compliant());
        m.put("overdueRequirements", compliance.overdue());
        return m;
    }

    public String csv() {
        Map<String,Object> m = summary();
        StringBuilder sb = new StringBuilder("Metric,Value\n");
        m.forEach((k,v) -> sb.append(csvValue(k)).append(',').append(csvValue(String.valueOf(v))).append('\n'));
        sb.append("\nCompliance requirements\n");
        sb.append("Project,Agency,Requirement,Description,Accepted document,Due date,Level,Status,Scope and source\n");
        requirementRows().forEach(row -> sb.append(csvValue(row.projectTitle())).append(',')
                .append(csvValue(row.agencyName())).append(',').append(csvValue(row.name())).append(',')
                .append(csvValue(row.description())).append(',').append(csvValue(row.requiredDocumentType())).append(',')
                .append(csvValue(String.valueOf(row.dueDate()))).append(',')
                .append(csvValue(row.mandatory() ? "Mandatory" : "Conditional")).append(',')
                .append(csvValue(String.valueOf(row.status()))).append(',').append(csvValue(row.notes())).append('\n'));
        return sb.toString();
    }

    public List<RequirementReportRow> requirementRows() {
        return requirements.findAllWithProjectAndAgencyOrderByDueDateAsc().stream()
                .map(requirement -> new RequirementReportRow(requirement.getProject().getId(),
                        requirement.getProject().getTitle(), requirement.getProject().getAgency().getName(),
                        requirement.getName(), requirement.getDescription(), requirement.getRequiredDocumentType(),
                        requirement.getDueDate(), requirement.isMandatory(), requirement.getStatus(), requirement.getNotes()))
                .toList();
    }

    private String csvValue(String value) {
        if (value == null) return "\"\"";
        String safe = value.stripLeading().matches("^[=+@\\-\\t\\r].*") ? "'" + value : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    public record RequirementReportRow(Long projectId, String projectTitle, String agencyName, String name,
                                       String description, String requiredDocumentType,
                                       java.time.LocalDate dueDate, boolean mandatory,
                                       com.projecttrackph.documentation_compliance.entity.ComplianceStatus status,
                                       String notes) {}

    public long auditCountLast30Days() {
        return audits.findByCreatedAtBetweenOrderByCreatedAtDesc(LocalDateTime.now().minusDays(30), LocalDateTime.now()).size();
    }
}
