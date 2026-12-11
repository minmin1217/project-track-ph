package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.AppUser;
import com.projecttrackph.documentation_compliance.repository.AppUserRepository;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {
    private final AppUserRepository repository;
    public CustomUserDetailsService(AppUserRepository repository) { this.repository = repository; }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        AppUser u = repository.findByEmailIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException("Account not found"));
        boolean accountEnabled = u.isEnabled() && (u.isApproved() || u.getRole().name().equals("ADMIN"));
        return User.withUsername(u.getEmail())
                .password(u.getPasswordHash())
                .roles(u.getRole().name())
                .disabled(!accountEnabled)
                .build();
    }
}
