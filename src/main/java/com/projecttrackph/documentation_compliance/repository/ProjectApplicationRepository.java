package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.Project;
import com.projecttrackph.documentation_compliance.entity.ProjectApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProjectApplicationRepository extends JpaRepository<ProjectApplication, Long> {
    List<ProjectApplication> findByProjectOrderByAppliedAtDesc(Project project);
    Optional<ProjectApplication> findByProject_IdAndApplicant_Id(Long projectId, Long applicantId);
    boolean existsByProject_IdAndApplicant_Id(Long projectId, Long applicantId);
}
