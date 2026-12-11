package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.AppUser;
import com.projecttrackph.documentation_compliance.entity.Role;
import com.projecttrackph.documentation_compliance.repository.AppUserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class UserService {
    private final AppUserRepository repository;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    public UserService(AppUserRepository repository, PasswordEncoder encoder, AuditService audit) { this.repository = repository; this.encoder = encoder; this.audit = audit; }

    public AppUser currentUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) throw new IllegalStateException("Unauthenticated");
        return repository.findByEmailIgnoreCase(auth.getName()).orElseThrow(() -> new IllegalStateException("User not found"));
    }

    public List<AppUser> pendingUsers() { return repository.findByApprovedFalseOrderByCreatedAtAsc(); }
    public List<AppUser> allUsers() { return repository.findAll(); }

    @Transactional
    public void approve(Long id) {
        AppUser user = repository.findById(id).orElseThrow();
        user.setApproved(true);
        repository.save(user);
    }

    public long countUsers() { return repository.count(); }
    @Transactional
    public void updateProfile(AppUser user, String fullName, String department) {
        user.setFullName(fullName.trim());
        user.setDepartment(department == null ? null : department.trim());
        repository.save(user);
        audit.log(com.projecttrackph.documentation_compliance.entity.AuditAction.PROFILE_UPDATED, "Updated profile", "AppUser", user.getId());
    }

    @Transactional
    public void changePassword(AppUser user, String currentPassword, String newPassword) {
        if (!encoder.matches(currentPassword, user.getPasswordHash())) throw new IllegalArgumentException("Current password is incorrect.");
        if (newPassword == null || newPassword.length() < 10) throw new IllegalArgumentException("New password must be at least 10 characters.");
        user.setPasswordHash(encoder.encode(newPassword));
        repository.save(user);
        audit.log(com.projecttrackph.documentation_compliance.entity.AuditAction.PROFILE_UPDATED, "Changed account password", "AppUser", user.getId());
    }

    public long countAdmins() { return repository.countByRole(Role.ADMIN); }

    @Transactional
    public void changeRole(Long userId, Role newRole) {
        AppUser user = repository.findById(userId).orElseThrow();
        Role oldRole = user.getRole();
        user.setRole(newRole);
        repository.save(user);
        audit.log(com.projecttrackph.documentation_compliance.entity.AuditAction.USER_ROLE_CHANGED, 
            "Changed user role from " + oldRole + " to " + newRole, "AppUser", userId);
    }

    @Transactional
    public void toggleEnabled(Long userId) {
        AppUser user = repository.findById(userId).orElseThrow();
        user.setEnabled(!user.isEnabled());
        repository.save(user);
        com.projecttrackph.documentation_compliance.entity.AuditAction action = user.isEnabled() 
            ? com.projecttrackph.documentation_compliance.entity.AuditAction.USER_ENABLED
            : com.projecttrackph.documentation_compliance.entity.AuditAction.USER_DISABLED;
        audit.log(action, (user.isEnabled() ? "Enabled" : "Disabled") + " user account", "AppUser", userId);
    }

    @Transactional
    public void deleteUser(Long userId) {
        AppUser user = repository.findById(userId).orElseThrow();
        user.setEnabled(false);
        repository.save(user);
        audit.log(com.projecttrackph.documentation_compliance.entity.AuditAction.USER_DELETED, 
            "Soft-deleted user account (disabled)", "AppUser", userId);
    }
}
