package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.Agency;
import com.projecttrackph.documentation_compliance.entity.AuditAction;
import com.projecttrackph.documentation_compliance.repository.AppUserRepository;
import com.projecttrackph.documentation_compliance.repository.AgencyRepository;
import com.projecttrackph.documentation_compliance.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class AgencyService {
    private final AgencyRepository repository;
    private final ProjectRepository projects;
    private final AppUserRepository users;
    private final AuditService audit;

    public AgencyService(AgencyRepository repository, ProjectRepository projects, AppUserRepository users, AuditService audit) {
        this.repository = repository;
        this.projects = projects;
        this.users = users;
        this.audit = audit;
    }

    public List<Agency> listAll() {
        return repository.findAll();
    }

    public Agency findById(Long id) {
        return repository.findById(id).orElseThrow();
    }

    @Transactional
    public Agency create(Agency agency) {
        Agency saved = repository.save(agency);
        audit.log(AuditAction.AGENCY_CREATED, "Created agency: " + agency.getName(), "Agency", saved.getId());
        return saved;
    }

    @Transactional
    public Agency update(Agency agency) {
        Agency saved = repository.save(agency);
        audit.log(AuditAction.AGENCY_UPDATED, "Updated agency: " + agency.getName(), "Agency", saved.getId());
        return saved;
    }

    @Transactional
    public DeleteResult delete(Long id) {
        Agency agency = repository.findById(id).orElseThrow();
        long projectCount = projects.countByAgency_Id(id);
        long userCount = users.countByAgency_Id(id);
        if (projectCount > 0 || userCount > 0) {
            return new DeleteResult(false, projectCount, userCount);
        }
        String name = agency.getName();
        repository.delete(agency);
        audit.log(AuditAction.AGENCY_DELETED, "Deleted agency: " + name, "Agency", id);
        return new DeleteResult(true, 0, 0);
    }

    public record DeleteResult(boolean deleted, long projectCount, long userCount) {}
}
