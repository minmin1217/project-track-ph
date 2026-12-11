package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface MilestoneSubmissionRepository extends JpaRepository<MilestoneSubmission, Long> {
    @Query("select distinct s from MilestoneSubmission s " +
           "left join fetch s.files " +
           "join fetch s.milestone " +
           "join fetch s.project " +
           "join fetch s.submittedBy " +
           "left join fetch s.reviewedBy " +
           "where s.project = :project " +
           "order by s.submittedAt desc, s.id desc")
    List<MilestoneSubmission> findDetailedByProject(@Param("project") Project project);

    @Query("select distinct s from MilestoneSubmission s " +
           "left join fetch s.files " +
           "join fetch s.milestone " +
           "join fetch s.project p " +
           "join fetch p.agency " +
           "join fetch s.submittedBy " +
           "left join fetch s.reviewedBy " +
           "where s.submittedBy = :user " +
           "order by s.submittedAt desc, s.id desc")
    List<MilestoneSubmission> findDetailedBySubmittedBy(@Param("user") AppUser user);

    @Query("select distinct s from MilestoneSubmission s " +
           "left join fetch s.files " +
           "join fetch s.milestone " +
           "join fetch s.project p " +
           "join fetch p.agency " +
           "join fetch s.submittedBy " +
           "left join fetch s.reviewedBy " +
           "order by s.submittedAt desc, s.id desc")
    List<MilestoneSubmission> findAllDetailed();

    List<MilestoneSubmission> findByStatusOrderBySubmittedAtAsc(MilestoneSubmissionStatus status);
    List<MilestoneSubmission> findByProjectOrderBySubmittedAtDesc(Project project);
    boolean existsByMilestone_IdAndStatus(Long milestoneId, MilestoneSubmissionStatus status);
    long countByStatus(MilestoneSubmissionStatus status);
}
