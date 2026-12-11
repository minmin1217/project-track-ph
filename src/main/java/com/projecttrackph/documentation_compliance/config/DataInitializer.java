package com.projecttrackph.documentation_compliance.config;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;

@Configuration
public class DataInitializer {
    @Bean
    CommandLineRunner seedData(AppUserRepository users, AgencyRepository agencies, ProjectRepository projects,
                               ComplianceRequirementRepository requirements, MilestoneRepository milestoneRepo, PasswordEncoder encoder,
                               @Value("${app.seed.enabled:true}") boolean enabled,
                               @Value("${app.seed.password:ChangeMe@123}") String seedPassword) {
        return args -> {
            if (!enabled || users.count() > 0) return;

            Agency agency = new Agency();
            agency.setName("Project Track PH Pilot Office");
            agency.setAcronym("PTPH");
            agency.setAddress("Philippines");
            agencies.save(agency);

            AppUser admin = new AppUser();
            admin.setFullName("System Administrator");
            admin.setEmail("admin@projecttrack.ph");
            admin.setPasswordHash(encoder.encode(seedPassword));
            admin.setRole(Role.ADMIN); admin.setApproved(true); admin.setDepartment("Administration"); admin.setAgency(agency);
            users.save(admin);

            AppUser user = new AppUser();
            user.setFullName("Compliance Officer");
            user.setEmail("user@projecttrack.ph");
            user.setPasswordHash(encoder.encode(seedPassword));
            user.setRole(Role.USER); user.setApproved(true); user.setDepartment("Compliance"); user.setAgency(agency);
            users.save(user);

            Project project = new Project();
            project.setTitle("Pilot Documentation & Compliance Project");
            project.setDescription("Sample project demonstrating project registration, document control, compliance tracking, audit logging, and deadline alerts.");
            project.setAgency(agency); project.setOwner(user); project.setPriority("HIGH");
            project.setStatus(ProjectStatus.ACTIVE);
            project.setStartDate(LocalDate.now().minusDays(10)); project.setTargetDate(LocalDate.now().plusDays(60));
            project.setImplementationScope("Internal documentation and compliance workflow");
            projects.save(project);

            addRequirement(requirements, project, "Project Summary", "Official summary and implementation scope.", "PDF", LocalDate.now().plusDays(3));
            addRequirement(requirements, project, "Progress Report", "Latest verified project progress report.", "PDF", LocalDate.now().plusDays(7));
            addRequirement(requirements, project, "Compliance Certification", "Certification demonstrating compliance with applicable requirements.", "PDF", LocalDate.now().plusDays(14));
            addMilestone(milestoneRepo, project, 1, "Project registration", "Finalize project details and responsible office.", LocalDate.now().plusDays(2), MilestoneStatus.COMPLETED);
            addMilestone(milestoneRepo, project, 2, "Document collection", "Gather required supporting documents.", LocalDate.now().plusDays(10), MilestoneStatus.IN_PROGRESS);
            addMilestone(milestoneRepo, project, 3, "Compliance review", "Validate requirements and resolve rejected submissions.", LocalDate.now().plusDays(24), MilestoneStatus.PENDING);
            addMilestone(milestoneRepo, project, 4, "Final completion", "Complete all compliance items and close the project.", LocalDate.now().plusDays(60), MilestoneStatus.PENDING);
        };
    }

    private static void addRequirement(ComplianceRequirementRepository repo, Project project, String name, String description, String type, LocalDate due) {
        ComplianceRequirement r = new ComplianceRequirement();
        r.setProject(project); r.setName(name); r.setDescription(description); r.setRequiredDocumentType(type);
        r.setDueDate(due); r.setMandatory(true); r.setStatus(ComplianceStatus.PENDING); repo.save(r);
    }

    private static void addMilestone(MilestoneRepository repo, Project project, int sequenceOrder, String title, String description, LocalDate due, MilestoneStatus status) {
        Milestone m = new Milestone();
        m.setProject(project); m.setSequenceOrder(sequenceOrder); m.setTitle(title); m.setDescription(description); m.setDueDate(due); m.setStatus(status); repo.save(m);
    }
}
