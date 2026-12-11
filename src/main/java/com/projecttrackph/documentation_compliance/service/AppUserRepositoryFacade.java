package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.AppUser;
import com.projecttrackph.documentation_compliance.repository.AppUserRepository;
import org.springframework.stereotype.Component;
import java.util.Optional;

@Component
public class AppUserRepositoryFacade {
    private final AppUserRepository repository;
    public AppUserRepositoryFacade(AppUserRepository repository) { this.repository = repository; }
    public Optional<AppUser> findByEmail(String email) { return repository.findByEmailIgnoreCase(email); }
}
