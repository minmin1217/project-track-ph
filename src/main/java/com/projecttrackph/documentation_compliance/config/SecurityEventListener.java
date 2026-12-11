package com.projecttrackph.documentation_compliance.config;

import com.projecttrackph.documentation_compliance.entity.AuditAction;
import com.projecttrackph.documentation_compliance.service.AuditService;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authentication.event.LogoutSuccessEvent;
import org.springframework.stereotype.Component;

@Component
public class SecurityEventListener {
    private final AuditService audit;
    public SecurityEventListener(AuditService audit) { this.audit = audit; }

    @EventListener
    public void authenticationSuccess(AuthenticationSuccessEvent event) {
        audit.log(AuditAction.LOGIN, "Successful login: " + event.getAuthentication().getName(), "AppUser", null);
    }

    @EventListener
    public void logout(LogoutSuccessEvent event) {
        audit.log(AuditAction.LOGOUT, "User signed out", "AppUser", null);
    }
}
