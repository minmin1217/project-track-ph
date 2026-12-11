package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    List<Project> findAllByOrderByUpdatedAtDesc();
    List<Project> findByAgencyOrderByUpdatedAtDesc(Agency agency);
    long countByStatus(ProjectStatus status);
    boolean existsByIdAndOwner_Id(Long id, Long ownerId);
    long countByAgency_Id(Long agencyId);

    @Query("select p from Project p where lower(p.title) like lower(concat('%', :q, '%')) " +
           "or lower(p.description) like lower(concat('%', :q, '%')) " +
           "or lower(p.agency.name) like lower(concat('%', :q, '%')) order by p.updatedAt desc")
    List<Project> search(@Param("q") String q);
}
