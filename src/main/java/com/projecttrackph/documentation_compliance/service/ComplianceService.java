package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.ComplianceRequirementRepository;
import com.projecttrackph.documentation_compliance.repository.DocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
public class ComplianceService {
    private static final Set<String> CORE_WORKER_CODES = Set.of(
            "ID-01", "MD-01", "TR-01", "EM-02");
    private final ComplianceRequirementRepository requirements;
    private final DocumentRepository documents;
    private final AuditService audit;

    public ComplianceService(ComplianceRequirementRepository requirements, DocumentRepository documents, AuditService audit) {
        this.requirements = requirements; this.documents = documents; this.audit = audit;
    }

    @Transactional
    public ComplianceRequirement addRequirement(Project project, String name, String description, String docType,
                                                LocalDate dueDate, LocalDate expiryDate, boolean mandatory, String notes) {
        if (project.getPresetId() != null && !project.getPresetId().isBlank()) {
            throw new IllegalArgumentException("Preset project requirements are generated automatically. Create a custom project to add a custom compliance requirement.");
        }
        if (requirements.findByProjectOrderByDueDateAsc(project).size() >= 5) {
            throw new IllegalArgumentException("A project can have no more than five compliance requirements.");
        }
        ComplianceRequirement r = new ComplianceRequirement();
        r.setProject(project); r.setName(name); r.setDescription(description); r.setRequiredDocumentType(docType);
        r.setDueDate(dueDate); r.setExpiryDate(expiryDate); r.setMandatory(mandatory); r.setNotes(notes);
        ComplianceRequirement saved = requirements.save(r);
        audit.log(AuditAction.REQUIREMENT_CREATED, "Added compliance requirement: " + name, "ComplianceRequirement", saved.getId());
        return saved;
    }

    @Transactional
    public int addPresetRequirements(Project project, List<ProjectPresetService.PresetRequirement> presetRequirements) {
        LocalDate dueDate = project.getStartDate() == null ? LocalDate.now() : project.getStartDate();
        List<ComplianceRequirement> generated = presetRequirements.stream().map(preset -> {
            ComplianceRequirement requirement = new ComplianceRequirement();
            requirement.setProject(project);
            requirement.setName(preset.code() + " · " + preset.name());
            requirement.setDescription(preset.category() + ": " + preset.name()
                    + " Accepted documents: " + preset.acceptedDocuments()
                    + (preset.verification() == null || preset.verification().isBlank() ? "" : " Verification: " + preset.verification()));
            requirement.setRequiredDocumentType(preset.acceptedDocuments());
            requirement.setDueDate(dueDate);
            requirement.setMandatory("Mandatory".equalsIgnoreCase(preset.level()));
            requirement.setNotes("Applies to: " + preset.appliesTo() + " · Level: " + preset.level()
                    + " · Validity: " + preset.validity() + " · Source: Worker Compliance Standard PH, WCS-PH-001 Rev 1.0 (draft for approval)."
                    + (preset.appliesTo() != null && preset.appliesTo().startsWith("Role:") ? " Role qualification; applies to this role." : ""));
            return requirement;
        }).toList();
        requirements.saveAll(generated);
        if (!generated.isEmpty()) {
            audit.log(AuditAction.REQUIREMENT_CREATED,
                    "Generated " + generated.size() + " worker compliance requirements from preset " + project.getPresetId(),
                    "Project", project.getId());
        }
        return generated.size();
    }

    public List<ComplianceRequirement> forProject(Project project) { return requirements.findByProjectOrderByDueDateAsc(project); }

    public List<ComplianceRequirement> forProjectChecklist(Project project) {
        List<ComplianceRequirement> projectRequirements = forProject(project);
        if (project.getPresetId() == null || project.getPresetId().isBlank()) return projectRequirements.stream().limit(5).toList();

        List<ComplianceRequirement> bundles = projectRequirements.stream()
                .filter(requirement -> requirement.getName().startsWith("BND-"))
                .limit(5)
                .toList();
        if (!bundles.isEmpty()) return bundles;

        List<ComplianceRequirement> selected = new ArrayList<>();
        projectRequirements.stream()
                .filter(this::isCoreWorkerRequirement)
                .sorted(Comparator.comparingInt(this::coreRequirementPriority))
                .limit(4)
                .forEach(selected::add);

        projectRequirements.stream()
                .filter(requirement -> isProjectSpecificForPreset(requirement, project))
                .filter(requirement -> !selected.contains(requirement))
                .sorted(Comparator.comparing(ComplianceRequirement::isMandatory).reversed())
                .limit(1)
                .forEach(selected::add);

        if (selected.size() < 5) {
            projectRequirements.stream()
                    .filter(requirement -> !selected.contains(requirement))
                    .sorted(Comparator.comparing(ComplianceRequirement::isMandatory).reversed()
                            .thenComparingInt(this::fallbackRequirementPriority))
                    .limit(5 - selected.size())
                    .forEach(selected::add);
        }
        return List.copyOf(selected);
    }

    private boolean isCoreWorkerRequirement(ComplianceRequirement requirement) {
        return CORE_WORKER_CODES.contains(requirementCode(requirement));
    }

    private int coreRequirementPriority(ComplianceRequirement requirement) {
        return switch (requirementCode(requirement)) {
            case "ID-01" -> 0;
            case "MD-01" -> 1;
            case "TR-01" -> 2;
            case "EM-02" -> 3;
            default -> 4;
        };
    }

    private boolean isProjectSpecificForPreset(ComplianceRequirement requirement, Project project) {
        String code = requirementCode(requirement);
        String presetNumber = project.getPresetId().replaceAll("\\D", "");
        if (!presetNumber.isBlank() && code.startsWith("PS" + presetNumber + "-")) return true;
        String notes = requirement.getNotes();
        return code.startsWith("PS") && notes != null && notes.contains("Applies to: Project-specific");
    }

    private String requirementCode(ComplianceRequirement requirement) {
        String name = requirement.getName();
        if (name == null || name.isBlank()) return "";
        return name.strip().split("\\s+", 2)[0];
    }

    private int fallbackRequirementPriority(ComplianceRequirement requirement) {
        String code = requirementCode(requirement);
        if (code.startsWith("PS")) return 0;
        if (code.startsWith("QL-")) return 1;
        if (code.startsWith("SAF-") || code.startsWith("TR-")) return 2;
        if (code.startsWith("MD-")) return 3;
        if (code.startsWith("ID-") || code.startsWith("GV-")) return 4;
        return 5;
    }

    @Transactional
    public void deleteForProject(Project project) {
        requirements.deleteAll(requirements.findByProjectOrderByDueDateAsc(project));
    }

    @Transactional
    public void sync(Project project) {
        List<ComplianceRequirement> reqs = requirements.findByProjectOrderByDueDateAsc(project);
        boolean allCompliant = true;
        boolean anyOverdue = false;
        boolean anyNonCompliant = false;
        LocalDate today = LocalDate.now();
        for (ComplianceRequirement r : reqs) {
            Document latest = documents.findTopByRequirementIdOrderByVersionDesc(r.getId());
            if (latest != null && latest.getStatus() == DocumentStatus.APPROVED) {
                if (latest.getExpiryDate() != null && latest.getExpiryDate().isBefore(today)) {
                    r.setStatus(ComplianceStatus.NON_COMPLIANT);
                    anyNonCompliant = true;
                } else r.setStatus(ComplianceStatus.COMPLIANT);
            } else if (r.getDueDate() != null && r.getDueDate().isBefore(today) && r.isMandatory()) {
                r.setStatus(ComplianceStatus.OVERDUE); anyOverdue = true; allCompliant = false;
            } else if (latest != null && latest.getStatus() == DocumentStatus.REJECTED) {
                r.setStatus(ComplianceStatus.NON_COMPLIANT); anyNonCompliant = true; allCompliant = false;
            } else if (latest != null) {
                r.setStatus(ComplianceStatus.SUBMITTED); allCompliant = false;
            } else {
                r.setStatus(ComplianceStatus.PENDING); allCompliant = false;
            }
            if (r.getStatus() != ComplianceStatus.COMPLIANT) allCompliant = false;
            requirements.save(r);
        }
        if (reqs.isEmpty()) project.setStatus(ProjectStatus.ACTIVE);
        else if (allCompliant) project.setStatus(ProjectStatus.COMPLETED);
        else if (anyOverdue || anyNonCompliant) project.setStatus(ProjectStatus.AT_RISK);
        else if (project.getStatus() == ProjectStatus.DRAFT) project.setStatus(ProjectStatus.ACTIVE);
    }
}
