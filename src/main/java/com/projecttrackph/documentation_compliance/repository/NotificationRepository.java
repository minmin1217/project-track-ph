package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUserOrderByCreatedAtDesc(AppUser user);
    List<Notification> findByProjectId(Long projectId);
    long countByUserAndReadAtIsNull(AppUser user);
    Optional<Notification> findByDedupeKey(String dedupeKey);
}
