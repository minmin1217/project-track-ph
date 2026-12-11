package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.MilestoneSubmissionFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface MilestoneSubmissionFileRepository extends JpaRepository<MilestoneSubmissionFile, Long> {
    @Query("select f from MilestoneSubmissionFile f " +
           "join fetch f.submission s " +
           "join fetch s.project p " +
           "join fetch p.agency " +
           "where f.id = :id")
    Optional<MilestoneSubmissionFile> findDetailedById(@Param("id") Long id);
}
