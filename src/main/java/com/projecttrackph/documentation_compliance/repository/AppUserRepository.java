package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.AppUser;
import com.projecttrackph.documentation_compliance.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmailIgnoreCase(String email);
    List<AppUser> findByApprovedFalseOrderByCreatedAtAsc();
    List<AppUser> findByAgency_IdAndEnabledTrueAndApprovedTrue(Long agencyId);
    List<AppUser> findByRoleAndEnabledTrue(Role role);
    long countByRole(Role role);
    long countByAgency_Id(Long agencyId);
}
