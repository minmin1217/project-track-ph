package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.Milestone;
import com.projecttrackph.documentation_compliance.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.List;

public interface MilestoneRepository extends JpaRepository<Milestone, Long> {
    @Query("select m from Milestone m join fetch m.project p join fetch p.owner")
    List<Milestone> findAllWithProjectAndOwner();

    List<Milestone> findByProjectOrderByDueDateAsc(Project project);
    List<Milestone> findByProjectOrderBySequenceOrderAscDueDateAscIdAsc(Project project);
    List<Milestone> findByDueDateBetweenAndStatusNot(LocalDate start, LocalDate end, com.projecttrackph.documentation_compliance.entity.MilestoneStatus status);
}
