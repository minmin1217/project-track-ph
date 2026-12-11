package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.AuditLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
    private final AuditLogRepository repository;
    private final AppUserRepositoryFacade users;

    public AuditService(AuditLogRepository repository, AppUserRepositoryFacade users) {
        this.repository = repository; this.users = users;
    }

    public void log(AuditAction action, String description, String entityType, Long entityId) {
        log(action, description, entityType, entityId, null);
    }

    public void log(AuditAction action, String description, String entityType, Long entityId, HttpServletRequest request) {
        AuditLog entry = new AuditLog();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
            users.findByEmail(auth.getName()).ifPresent(entry::setUser);
        }
        entry.setAction(action);
        String safeDesc = description == null ? "" : (description.length() > 1000 ? description.substring(0, 1000) : description);
        entry.setDescription(safeDesc);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        if (request != null) entry.setIpAddress(request.getRemoteAddr());
        repository.save(entry);
    }
}
