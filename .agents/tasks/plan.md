# Project Track PH — System Audit & RBAC Implementation Plan

**Task**: Comprehensive security audit, role-based access control hardening, and critical feature additions

**Date**: 2024
**System**: Spring Boot 3.2.5 documentation compliance tracking platform

---

## Section 1: Current-State Findings

### 1.1 Security Gaps — Role Enforcement

**CRITICAL: Missing Method-Level Authorization**

- **No @PreAuthorize annotations exist anywhere in the codebase**. The grep search for `@PreAuthorize` returned zero matches.
- SecurityConfig.java protects `/admin/**` routes at the URL pattern level (`requestMatchers("/admin/**").hasRole("ADMIN")`), but individual controller methods lack authorization annotations.
- **Risk**: If a developer adds a new admin endpoint outside `/admin/**`, or if URL patterns change, authorization can be bypassed. Method-level security is a defense-in-depth requirement.
- @EnableMethodSecurity is already enabled in SecurityConfig.java (line 10), so the infrastructure is ready but unused.

**Missing Authorization Checks:**

| Controller | Method | Current Protection | Gap |
|------------|--------|-------------------|-----|
| AdminController | approve(id) | URL pattern only | No @PreAuthorize |
| AdminController | review(id, status, comment) | URL pattern only | No @PreAuthorize |
| AdminController | reportCsv() | URL pattern only | No @PreAuthorize |
| ProjectController | create() | Authenticated only | Should verify ADMIN or authorized user |
| ProjectController | update(id) | AccessService check only | Should have @PreAuthorize for defense-in-depth |
| ProjectController | addMilestone(id) | AccessService check only | Should have @PreAuthorize |
| ProjectController | updateMilestone(id) | AccessService check only | Should have @PreAuthorize |
| ProjectController | addRequirement(id) | AccessService check only | Should have @PreAuthorize |
| ProjectController | updateStatus(id) | AccessService check only | Should have @PreAuthorize |
| DocumentController | upload() | Authenticated only | Should verify project access |
| DocumentController | download(id) | AccessService check only | Should have @PreAuthorize("isAuthenticated()") |
| ProfileController | update() | Authenticated only | No explicit annotation |
| ProfileController | password() | Authenticated only | No explicit annotation |
| NotificationController | read(id), markAllRead() | Authenticated only | No explicit annotation |

**Service-Layer Authorization:**

- AccessService.ensureProjectAccess() correctly checks if user is ADMIN or project owner (lines 27-32 in AccessService.java).
- BUT: this is called inconsistently and relies on developers remembering to invoke it. Controllers should enforce authorization declaratively via annotations.

**Thymeleaf UI Role Checks:**

- Templates conditionally render admin links/buttons based on `currentUser.role.name() == 'ADMIN'` (e.g., dashboard.html line 151, projects/detail.html line 51).
- This is good for UX but is NOT a security control. Backend authorization is mandatory.

### 1.2 Security Gaps — Authentication & Session Management

**Account Lockout:**

- **No account lockout policy exists**. CustomUserDetailsService (lines 13-22) checks `enabled` and `approved` flags but does not track failed login attempts.
- **Risk**: Unlimited brute-force login attempts are possible.
- **Recommendation**: Implement account lockout after 5 failed attempts for 15 minutes.

**Password Policy:**

- RegistrationService enforces minimum 10-character password (line 25: `if (password.length() < 10)`).
- BCryptPasswordEncoder with strength 12 is used (SecurityConfig.java line 12).
- **Gap**: No enforcement of complexity (uppercase, lowercase, digit, special character). User receives no feedback on password strength during registration.
- **Recommendation**: Add password strength meter to registration and password-change forms. Consider server-side complexity validation (at least 1 uppercase, 1 lowercase, 1 digit, 1 special char).

**Session Management:**

- SecurityConfig sets `.sessionFixation().migrateSession()` and `.maximumSessions(3)` (line 30).
- **Good**: Session fixation protection is enabled.
- **Gap**: No explicit session timeout configured. Spring Boot default is 30 minutes, which may be acceptable, but it should be documented or configurable.

**CSRF Protection:**

- SecurityConfig does not disable CSRF (it's enabled by default in Spring Security 6).
- Templates include CSRF tokens: `th:name="${_csrf.parameterName}" th:value="${_csrf.token}"` (e.g., projects/detail.html lines 152, 215, 263, 318).
- **Good**: CSRF protection is active.
- **Verification needed**: Audit all POST forms to ensure CSRF token inclusion (some forms may be missing it).

### 1.3 Security Gaps — Input Validation & Error Handling

**Input Validation:**

- Some endpoints use `@Valid` or `@NotBlank @Email` (e.g., AuthController.register() line 23).
- **Gaps identified:**
  - ProjectController.addMilestone() accepts `@RequestParam String title` without @NotBlank or @Size.
  - ProjectController.addRequirement() has multiple @RequestParam without validation annotations.
  - ProfileController.update() accepts `fullName` without explicit validation (relies on service layer check).
- **Recommendation**: Add JSR-303 validation annotations to all controller inputs and create a GlobalExceptionHandler for MethodArgumentNotValidException to return user-friendly error messages.

**Error Handling:**

- GlobalControllerAdvice handles AccessDeniedException, MaxUploadSizeExceededException, IllegalArgumentException, SecurityException, and generic Exception (GlobalControllerAdvice.java lines 11-24).
- **Good**: Centralized error handling exists.
- **Gap**: No handling for validation errors (MethodArgumentNotValidException). No logging of security exceptions for forensic purposes.
- **Recommendation**: Add MethodArgumentNotValidException handler. Log AccessDeniedException and SecurityException to audit trail.

### 1.4 Security Gaps — Data Protection

**File Upload Security:**

- FileStorageService validates file extensions against an allow-list (line 35: `ALLOWED_EXTENSIONS = Set.of("pdf", "doc", "docx", ...)`).
- Files are stored with UUID-based names (line 51: `UUID.randomUUID() + "_" + sanitized`).
- **Good**: Path traversal protection and extension filtering are in place.
- **Gap**: No file size validation in service layer (relies on Spring Boot multipart.max-file-size=100MB). No malware scanning (documented as out-of-scope in README but worth noting).

**Database Security:**

- JPA entities use prepared statements (no raw SQL detected).
- Passwords are BCrypt-hashed with strength 12.
- **Good**: SQL injection risk is low due to JPA/Hibernate.
- **Gap**: No database encryption at rest (out-of-scope per README: "add database encryption/backup policy" is future work).

**Sensitive Data Logging:**

- AuditService logs actions with user, entity type, entity ID, and IP address (AuditLog entity lines 12-30).
- **Risk**: If description contains PII or sensitive data, it may be logged. Review audit log descriptions to ensure no passwords or tokens are logged.

### 1.5 Missing Features — Critical

**1. No Project Deletion**

- Projects can be created, edited, and have their status changed, but there is no UI or endpoint to delete a project.
- **Risk**: Data accumulation, no cleanup mechanism for test/duplicate projects.
- **Recommendation**: Add soft-delete (deleted boolean flag or ProjectStatus.DELETED). Require ADMIN or owner. Audit log the deletion.

**2. No User Management UI**

- AdminController.approve() approves pending users (line 42), but there is no UI to:
  - List all users
  - Change user role (USER ↔ ADMIN)
  - Enable/disable user accounts
  - Delete (soft-delete) user accounts
- **Gap**: Admins must manipulate the database directly to manage users after initial approval.
- **Recommendation**: Add /admin/users page with full user management CRUD.

**3. No Agency Management UI**

- Agency entities exist and are seeded via DataInitializer (lines 20-30 in DataInitializer.java).
- AgencyRepository is a JpaRepository with no custom methods (AgencyRepository.java line 5).
- **Gap**: No UI to create, edit, or delete agencies. Users must be assigned to agencies, but admins cannot manage the agency list.
- **Recommendation**: Add /admin/agencies page with CRUD operations.

### 1.6 Missing Features — Non-Critical

**4. No Milestone Deletion**

- Milestones can be added and updated but not deleted.
- **Recommendation**: Add DELETE endpoint and UI button for milestone removal (low priority).

**5. No Requirement Deletion**

- Compliance requirements can be added but not deleted.
- **Recommendation**: Add DELETE endpoint for requirements (low priority).

**6. No Document Deletion**

- Documents can be uploaded and reviewed but not deleted.
- **Recommendation**: Add soft-delete for documents (low priority, may conflict with audit requirements).

**7. No Email Notifications**

- NotificationService creates in-app notifications (Notification entities) but does not send email.
- Spring Boot Starter Mail is included (pom.xml line 30) but mail is disabled (application.properties line 28: `spring.mail.test-connection=false`).
- **Gap**: Users receive no email alerts for overdue compliance items.
- **Recommendation**: Configure SMTP and send email digests (medium priority, requires environment-specific SMTP config).

**8. No Advanced Search/Filtering**

- Project search uses ProjectRepository.search() which does a simple title/description LIKE query (not shown in codebase but inferred from ProjectService.listFor() line 37).
- No filtering by status, priority, agency, owner, or date range.
- **Recommendation**: Add advanced filter UI and repository query methods (low priority, UX enhancement).

### 1.7 Code Quality Issues

**Duplicate Code:**

- Audit logging pattern is repeated in every service method: `audit.log(AuditAction.X, "message", "EntityType", id)`.
- **Recommendation**: Consider AOP @Audited annotation to reduce duplication (low priority refactor).

**Missing Transactional Boundaries:**

- Most service methods use @Transactional (e.g., UserService.approve() line 30, DocumentService.upload() line 27).
- **Gap**: ComplianceService.sync() is @Transactional but reads and updates many entities. If it fails mid-sync, partial state may be committed.
- **Recommendation**: Review transaction scope in ComplianceService.sync() to ensure atomicity (low risk, but worth noting).

**No Unit Tests:**

- Only DocumentationComplianceApplicationTests.java exists (context load test).
- **Gap**: No unit tests for services, controllers, or security configurations.
- **Recommendation**: Add unit tests for AccessService, UserService, and security rules (medium priority, required for production confidence).

**Magic Strings:**

- Role names are referenced as strings: `"ADMIN"`, `"USER"` in CustomUserDetailsService (line 21: `.roles(u.getRole().name())`).
- Project status changes in ComplianceService.sync() use direct enum comparisons (lines 44-64).
- **Good**: Enums are used (Role, ProjectStatus, etc.), so type safety is decent.
- **Minor issue**: No constants for role checks in templates. Templates use `currentUser.role.name() == 'ADMIN'` which is brittle.

**Security Headers:**

- SecurityConfig sets Content-Security-Policy (line 25: `"default-src 'self'; script-src 'self'; ..."`).
- Frame options: `sameOrigin()` (line 27).
- **Good**: CSP is strong, no `unsafe-inline` or `unsafe-eval`.
- **Gap**: No X-Content-Type-Options, X-XSS-Protection, or Strict-Transport-Security (HSTS) headers configured. Spring Security 6 sets some defaults, but explicit config is better.
- **Recommendation**: Add `.headers(headers -> headers.xssProtection().contentTypeOptions().httpStrictTransportSecurity())` to SecurityConfig.

### 1.8 Enabling @EnableMethodSecurity — Migration Note

**Current State:**

- SecurityConfig.java line 10: `@EnableMethodSecurity` is already present.
- No migration is required. The annotation is active but unused (no @PreAuthorize annotations in codebase).

**What @EnableMethodSecurity Does:**

- Enables AOP-based method security (Spring Security 6 replacement for deprecated @EnableGlobalMethodSecurity).
- Allows @PreAuthorize, @PostAuthorize, @Secured, @RolesAllowed annotations on methods.
- Uses Spring EL (SpEL) for authorization expressions.

**No Breaking Changes:**

- Adding @PreAuthorize to methods will not break existing functionality.
- URL-based security (SecurityConfig.securityFilterChain) remains active and works in parallel with method security.
- Defense-in-depth: URL security + method security is best practice.

---

## Section 2: Implementation Plan

This work decomposes into 3 separable features:

1. **FEAT-001**: Method-level authorization with @PreAuthorize (security fix, high priority)
2. **FEAT-002**: User and agency management UI (feature addition, depends on FEAT-001)
3. **FEAT-003**: Security hardening and project deletion (feature addition, independent of FEAT-002)

The plan is detailed in FEAT JSON artifacts under `.agents/tasks/task-system-review-rbac/features/`.

### Feature 1: Method-Level Role Enforcement (FEAT-001)

**Goal**: Add @PreAuthorize annotations to all controller methods that mutate data or access sensitive information.

**Files to Modify:**

- `src/main/java/com/projecttrackph/documentation_compliance/controller/AdminController.java`
- `src/main/java/com/projecttrackph/documentation_compliance/controller/ProjectController.java`
- `src/main/java/com/projecttrackph/documentation_compliance/controller/DocumentController.java`
- `src/main/java/com/projecttrackph/documentation_compliance/controller/ProfileController.java`
- `src/main/java/com/projecttrackph/documentation_compliance/controller/NotificationController.java`
- `src/main/java/com/projecttrackph/documentation_compliance/service/AccessService.java` (add isProjectOwner helper)

**Steps:**

1. Add `@PreAuthorize("hasRole('ADMIN')")` to all AdminController methods except `home()` and `overview()` (which should also have it for consistency).
2. Create `AccessService.isProjectOwner(Long projectId, Authentication auth)` method returning boolean (true if user is ADMIN or project.owner.id == user.id).
3. Add `@PreAuthorize("hasRole('ADMIN') or @accessService.isProjectOwner(#id, authentication)")` to ProjectController methods: `update(id)`, `addMilestone(id)`, `updateMilestone(id)`, `addRequirement(id)`, `updateStatus(id)`.
4. Add `@PreAuthorize("isAuthenticated()")` to DocumentController.upload(), download().
5. Add `@PreAuthorize("isAuthenticated()")` to ProfileController.update(), password().
6. Add `@PreAuthorize("isAuthenticated()")` to NotificationController.read(), markAllRead().
7. Run `mvn clean compile` to verify no compilation errors.
8. Manual security test: login as `user@projecttrack.ph`, attempt to access `/admin/overview` (should get 403), attempt to POST to `/projects/1/status` where project 1 is owned by admin (should get 403).
9. Run `mvn test` to verify existing tests pass.

**Verification:**

```bash
mvn clean compile
mvn test
mvn spring-boot:run
# Manual test: curl -u user@projecttrack.ph:ChangeMe@123 http://localhost:8080/admin/overview
# Expected: 403 Forbidden
```

**Acceptance Criteria:**

- All AdminController methods have @PreAuthorize("hasRole('ADMIN')")
- All ProjectController mutating methods verify ADMIN or owner via SpEL expression
- All authenticated-only endpoints have @PreAuthorize("isAuthenticated()")
- mvn clean compile succeeds
- mvn test passes
- Manual security test confirms non-admin users cannot access admin endpoints or modify others' projects

---

### Feature 2: User & Agency Management UI (FEAT-002)

**Goal**: Add admin-only pages to manage users (list, change role, enable/disable, delete) and agencies (CRUD).

**Files to Create:**

- `src/main/resources/templates/admin/users.html`
- `src/main/resources/templates/admin/agencies.html`
- `src/main/resources/templates/admin/agency-form.html`
- `src/main/java/com/projecttrackph/documentation_compliance/service/AgencyService.java`

**Files to Modify:**

- `src/main/java/com/projecttrackph/documentation_compliance/controller/AdminController.java` (add user/agency methods)
- `src/main/java/com/projecttrackph/documentation_compliance/service/UserService.java` (add changeRole, toggleEnabled, deleteUser)
- `src/main/resources/templates/fragments/sidebar.html` (add links to /admin/users, /admin/agencies)

**Steps:**

1. Add `UserService.changeRole(Long id, Role role)`, `UserService.toggleEnabled(Long id)`, `UserService.deleteUser(Long id)` methods. Each method updates the user, saves, and audit logs.
2. Add `AdminController.users()` GET /admin/users to list all users.
3. Add `AdminController.changeRole(id, role)` POST /admin/users/{id}/role, annotated with @PreAuthorize("hasRole('ADMIN')").
4. Add `AdminController.toggleEnabled(id)` POST /admin/users/{id}/toggle-enabled.
5. Add `AdminController.deleteUser(id)` POST /admin/users/{id}/delete (soft-delete: set enabled=false).
6. Create `admin/users.html` template with table listing users (fullName, email, role, approved, enabled) and action buttons (Change Role dropdown, Enable/Disable toggle, Delete button).
7. Create `AgencyService` with methods: `listAll()`, `create(Agency)`, `update(Agency)`, `delete(Long id)`.
8. Add `AdminController.agencies()` GET /admin/agencies, `agencyForm()` GET /admin/agencies/new and /admin/agencies/{id}/edit, `createAgency()` POST /admin/agencies, `updateAgency(id)` POST /admin/agencies/{id}, `deleteAgency(id)` POST /admin/agencies/{id}/delete.
9. Annotate all agency methods with @PreAuthorize("hasRole('ADMIN')").
10. Create `admin/agencies.html` listing agencies with Edit/Delete buttons.
11. Create `admin/agency-form.html` with fields for name, acronym, address.
12. Update `sidebar.html` to add links to /admin/users and /admin/agencies (visible only if `currentUser.role.name() == 'ADMIN'`).
13. Run `mvn clean compile`.
14. Manual test: login as admin, navigate to /admin/users, approve pending user, change role from USER to ADMIN, verify audit log. Navigate to /admin/agencies, create/edit/delete agency.
15. Run `mvn test`.

**Verification:**

```bash
mvn clean compile
mvn test
mvn spring-boot:run
# Navigate to http://localhost:8080/admin/users and http://localhost:8080/admin/agencies
# Perform CRUD operations and verify they succeed
# Check /admin/audit for logged actions
```

**Acceptance Criteria:**

- Admin can view all users at /admin/users
- Admin can change user role, enable/disable, soft-delete users
- Admin can create, edit, delete agencies at /admin/agencies
- All mutations are audit logged
- All new methods have @PreAuthorize("hasRole('ADMIN')")
- mvn clean compile succeeds
- mvn test passes

---

### Feature 3: Security Hardening & Project Deletion (FEAT-003)

**Goal**: Add project soft-delete, account lockout, password strength meter, CSRF audit, input validation strengthening.

**Files to Create:**

- `src/main/java/com/projecttrackph/documentation_compliance/service/FailedLoginAttemptService.java`
- `src/main/java/com/projecttrackph/documentation_compliance/config/AuthenticationFailureListener.java`
- `src/main/java/com/projecttrackph/documentation_compliance/config/AuthenticationSuccessListener.java`
- `src/main/resources/static/js/password-strength.js` (or inline script in templates)

**Files to Modify:**

- `src/main/java/com/projecttrackph/documentation_compliance/entity/Project.java` (add deleted boolean)
- `src/main/java/com/projecttrackph/documentation_compliance/controller/ProjectController.java` (add deleteProject method)
- `src/main/java/com/projecttrackph/documentation_compliance/service/ProjectService.java` (add delete method, filter deleted projects)
- `src/main/java/com/projecttrackph/documentation_compliance/service/CustomUserDetailsService.java` (check account lock)
- `src/main/resources/templates/register.html` (add password strength meter)
- `src/main/resources/templates/profile.html` (add password strength meter)
- `src/main/resources/templates/projects/detail.html` (add delete button)
- `src/main/java/com/projecttrackph/documentation_compliance/controller/GlobalControllerAdvice.java` (add validation exception handler)
- All controller @RequestParam inputs (add @NotBlank, @Size, @Email where missing)

**Steps:**

1. Add `deleted` boolean field to Project entity with default false. Add `@PreRemove` lifecycle callback or ProjectStatus.DELETED enum value (prefer status enum).
2. Add `ProjectController.deleteProject(id)` POST /projects/{id}/delete, annotated with @PreAuthorize("hasRole('ADMIN') or @accessService.isProjectOwner(#id, authentication)"). Calls ProjectService.softDelete(id).
3. Add `ProjectService.softDelete(Long id)` to set project.deleted=true (or status=DELETED), save, audit log.
4. Update `ProjectService.listFor()` and all queries to filter out deleted projects: `projects.findAllByDeletedFalseOrderByUpdatedAtDesc()` or add `@Where(clause="deleted=false")` to Project entity.
5. Add delete button to `projects/detail.html` visible to ADMIN or owner, styled as danger, with JavaScript confirm prompt.
6. Create `FailedLoginAttemptService` with ConcurrentHashMap<String, LoginAttempt> tracking failed attempts by email. LoginAttempt tracks count and unlock time. Expose methods: `recordFailure(email)`, `recordSuccess(email)`, `isLocked(email)`.
7. Create `AuthenticationFailureListener` implementing `ApplicationListener<AuthenticationFailureBadCredentialsEvent>`. On failure, call `failedLoginAttemptService.recordFailure(email)`. After 5 failures, lock account by setting user.enabled=false and storing unlock time (15 minutes from now).
8. Create `AuthenticationSuccessListener` implementing `ApplicationListener<AuthenticationSuccessEvent>`. On success, call `failedLoginAttemptService.recordSuccess(email)` to reset counter.
9. Modify `CustomUserDetailsService.loadUserByUsername()` to check `failedLoginAttemptService.isLocked(email)`. If locked, throw `LockedException("Account locked due to too many failed login attempts. Try again in X minutes.")`.
10. Add password strength meter to `register.html` and `profile.html`. Use JavaScript to check password length, uppercase, lowercase, digit, special char. Display meter with colors (red=weak, yellow=medium, green=strong).
11. Audit all POST forms in templates (admin/*, projects/*, profile.html, notifications/*) for CSRF token: `<input type="hidden" th:name="${_csrf.parameterName}" th:value="${_csrf.token}">`. Add where missing.
12. Add `@NotBlank`, `@Size`, `@Email` validation annotations to all @RequestParam and @ModelAttribute in controllers.
13. Add `@ExceptionHandler(MethodArgumentNotValidException.class)` to GlobalControllerAdvice to return user-friendly validation error messages (redirect to form with error message).
14. Run `mvn clean compile`.
15. Manual test: create project as user, delete it, verify it disappears. Attempt 5 wrong logins, verify lockout. Register with weak password, verify strength meter. POST without CSRF token, verify 403.
16. Run `mvn test`.

**Verification:**

```bash
mvn clean compile
mvn test
mvn spring-boot:run
# Test project deletion: create project, navigate to /projects/{id}, click delete, verify project no longer in list
# Test account lockout: attempt 5 wrong logins, verify "Account locked" error
# Test password strength: register new user, type weak password, verify strength meter shows "weak"
# Test CSRF: curl -X POST http://localhost:8080/projects/1/status -d 'status=COMPLETED' (no CSRF token, expect 403)
```

**Acceptance Criteria:**

- Admin or project owner can soft-delete projects
- Deleted projects do not appear in lists
- Account locks after 5 failed attempts for 15 minutes
- Password strength meter appears on registration and password change forms
- All POST forms include CSRF token
- Input validation annotations added to all inputs
- mvn clean compile succeeds
- mvn test passes

---

## Section 3: Summary & Prioritization

**High Priority (Implement First):**

1. **FEAT-001**: Method-level authorization — addresses critical security gap (authorization bypass risk).
2. **FEAT-003**: Account lockout — addresses brute-force attack risk.

**Medium Priority:**

3. **FEAT-002**: User/agency management UI — improves admin usability, no immediate security risk but required for operational completeness.
4. **FEAT-003**: Project deletion, password strength meter — UX and security hygiene improvements.

**Low Priority (Future Work):**

- Milestone/requirement deletion
- Document deletion (may conflict with audit requirements)
- Email notifications (requires SMTP config)
- Advanced search/filtering
- Unit test coverage
- AOP-based audit logging

**Testing Strategy:**

- After each feature: run `mvn clean compile` and `mvn test`.
- Manual security testing: attempt unauthorized access, verify 403 responses.
- Use demo accounts: `admin@projecttrack.ph` / `user@projecttrack.ph` (password: `ChangeMe@123`).
- Verify audit log entries at `/admin/audit` after each action.

**Rollback Plan:**

- All changes are additive (new methods, annotations). No breaking changes.
- If a feature fails testing, revert the branch and re-implement.
- SecurityConfig changes are minimal (no URL pattern changes), so rollback risk is low.

---

## Appendices

### A. SecurityConfig Current State

```java
@Configuration
@EnableMethodSecurity  // Already enabled, ready for @PreAuthorize
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/login", "/register", "/css/**", "/js/**", "/error", "/actuator/health").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")  // URL-level protection
                .anyRequest().authenticated())
            .formLogin(...)
            .logout(...)
            .headers(headers -> headers.contentSecurityPolicy(...).frameOptions(...))
            .sessionManagement(session -> session.sessionFixation().migrateSession().maximumSessions(3));
        return http.build();
    }
}
```

**Note**: Adding @PreAuthorize to methods does not conflict with URL-based security. Both layers work together (defense-in-depth).

### B. Role Model

- `Role` enum: ADMIN, USER (Role.java line 3).
- `AppUser.role` field: Enum, non-nullable, default USER (AppUser.java line 22).
- Admin accounts are auto-approved on creation (AppUser.java @PrePersist line 41: `if (role == Role.ADMIN) approved = true;`).
- CustomUserDetailsService checks `enabled && (approved || role==ADMIN)` (CustomUserDetailsService.java line 17).

### C. Access Control Pattern

**Current:**

```java
// AccessService.ensureProjectAccess() in service layer
public void ensureProjectAccess(Project project, Authentication auth) {
    AppUser user = current(auth);
    if (user.getRole() == Role.ADMIN) return;
    if (project.getOwner() == null || !project.getOwner().getId().equals(user.getId())) {
        throw new SecurityException("You do not have access to this project.");
    }
}
```

**After FEAT-001:**

```java
// Controller method with @PreAuthorize
@PreAuthorize("hasRole('ADMIN') or @accessService.isProjectOwner(#id, authentication)")
@PostMapping("/{id}")
public String update(@PathVariable Long id, ...) { ... }
```

### D. Test Commands

```bash
# Compile and test
mvn clean compile
mvn test

# Run application (H2 profile, no DB setup needed)
mvn spring-boot:run

# Or in Eclipse: Run DocumentationComplianceApplication.java as Spring Boot App

# Access application
open http://localhost:8080

# Demo accounts
# Admin: admin@projecttrack.ph / ChangeMe@123
# User: user@projecttrack.ph / ChangeMe@123

# Security test (should return 403)
curl -u user@projecttrack.ph:ChangeMe@123 http://localhost:8080/admin/overview

# CSRF test (should return 403)
curl -X POST http://localhost:8080/projects/1/status -d 'status=COMPLETED'
```

---

**End of Plan**
