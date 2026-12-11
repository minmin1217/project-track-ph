package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.ComplianceStatus;
import com.projecttrackph.documentation_compliance.repository.ComplianceRequirementRepository;
import org.springframework.stereotype.Component;

@Component
public class ComplianceServiceSnapshot {
    private final ComplianceRequirementRepository repo;
    public ComplianceServiceSnapshot(ComplianceRequirementRepository repo) { this.repo = repo; }
    public long pending() { return repo.countByStatus(ComplianceStatus.PENDING); }
    public long compliant() { return repo.countByStatus(ComplianceStatus.COMPLIANT); }
    public long overdue() { return repo.countByStatus(ComplianceStatus.OVERDUE); }
}
