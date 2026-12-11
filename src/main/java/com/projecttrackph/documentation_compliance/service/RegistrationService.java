package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.AppUser;
import com.projecttrackph.documentation_compliance.entity.Role;
import com.projecttrackph.documentation_compliance.repository.AppUserRepository;
import com.projecttrackph.documentation_compliance.repository.AgencyRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {
    private final AppUserRepository users;
    private final AgencyRepository agencies;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public RegistrationService(AppUserRepository users, AgencyRepository agencies, PasswordEncoder encoder, AuditService audit) {
        this.users = users; this.agencies = agencies; this.encoder = encoder; this.audit = audit;
    }

    @Transactional
    public AppUser register(String fullName, String email, String password, String department, Long agencyId) {
        if (users.findByEmailIgnoreCase(email).isPresent()) throw new IllegalArgumentException("An account with this email already exists.");
        if (password.length() < 10) throw new IllegalArgumentException("Password must be at least 10 characters.");
        AppUser u = new AppUser();
        u.setFullName(fullName.trim()); u.setEmail(email.trim().toLowerCase()); u.setPasswordHash(encoder.encode(password));
        u.setRole(Role.USER); u.setApproved(false); u.setDepartment(department);
        if (agencyId != null) u.setAgency(agencies.findById(agencyId).orElseThrow(() -> new IllegalArgumentException("Agency not found.")));
        AppUser saved = users.save(u);
        audit.log(com.projecttrackph.documentation_compliance.entity.AuditAction.USER_CREATED, "New user registered: " + saved.getEmail(), "AppUser", saved.getId());
        return saved;
    }
}
