package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;

public interface ComplianceRequirementRepository extends JpaRepository<ComplianceRequirement, Long> {
    @Query("select r from ComplianceRequirement r join fetch r.project p join fetch p.owner")
    List<ComplianceRequirement> findAllWithProjectAndOwner();

    @Query("select r from ComplianceRequirement r join fetch r.project p join fetch p.agency order by p.title asc, r.dueDate asc, r.id asc")
    List<ComplianceRequirement> findAllWithProjectAndAgencyOrderByDueDateAsc();

    List<ComplianceRequirement> findByProjectOrderByDueDateAsc(Project project);
    long countByStatus(ComplianceStatus status);
    List<ComplianceRequirement> findByDueDateBetweenAndStatusNot(LocalDate start, LocalDate end, ComplianceStatus status);

    @Query("select r from ComplianceRequirement r where r.project.owner = :user and r.status in :statuses order by r.dueDate asc")
    List<ComplianceRequirement> findUserActionItems(@Param("user") AppUser user, @Param("statuses") List<ComplianceStatus> statuses);
}
