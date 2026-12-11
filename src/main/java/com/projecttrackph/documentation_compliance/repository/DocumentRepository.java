package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Set;

public interface DocumentRepository extends JpaRepository<Document, Long> {
    List<Document> findByProjectOrderByUploadedAtDesc(Project project);
    List<Document> findByStatusOrderByUploadedAtAsc(DocumentStatus status);
    List<Document> findTop10ByOrderByUploadedAtDesc(Pageable pageable);
    long countByStatus(DocumentStatus status);
    Document findTopByRequirementIdOrderByVersionDesc(Long requirementId);
    boolean existsByRequirement_Id(Long requirementId);

    @Query("select d.requirement.id from Document d where d.project.id = :projectId and d.requirement is not null")
    Set<Long> findRequirementIdsByProjectId(@Param("projectId") Long projectId);

    @Query("select d from Document d join fetch d.uploadedBy left join fetch d.requirement where d.project = :project")
    List<Document> findByProjectWithUploader(@Param("project") Project project);
}
