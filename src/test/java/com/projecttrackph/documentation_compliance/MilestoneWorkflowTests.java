package com.projecttrackph.documentation_compliance;

import com.projecttrackph.documentation_compliance.entity.*;
import com.projecttrackph.documentation_compliance.repository.*;
import com.projecttrackph.documentation_compliance.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("h2")
@Transactional
class MilestoneWorkflowTests {

    @Autowired private AgencyRepository agencies;
    @Autowired private AppUserRepository users;
    @Autowired private ProjectService projectService;
    @Autowired private MilestoneService milestoneService;
    @Autowired private DocumentService documentService;
    @Autowired private MilestoneSubmissionService submissionService;
    @Autowired private ComplianceService complianceService;

    @Test
    void generatesDifferentMilestonesPerProjectAndEnforcesApplicantAndSequentialLocking() {
        Agency agency = new Agency();
        agency.setName("Test Agency");
        agency.setAcronym("TA");
        agencies.save(agency);

        AppUser admin = new AppUser();
        admin.setFullName("Test Admin");
        admin.setEmail("milestone-admin@test.ph");
        admin.setPasswordHash("hashed");
        admin.setRole(Role.ADMIN);
        admin.setApproved(true);
        admin.setEnabled(true);
        admin.setAgency(agency);
        users.save(admin);

        AppUser regularUser = new AppUser();
        regularUser.setFullName("Test User");
        regularUser.setEmail("milestone-user@test.ph");
        regularUser.setPasswordHash("hashed");
        regularUser.setRole(Role.USER);
        regularUser.setApproved(true);
        regularUser.setEnabled(true);
        regularUser.setAgency(agency);
        users.save(regularUser);

        Project bridgeProject = new Project();
        bridgeProject.setTitle("Bridge Project");
        bridgeProject.setDescription("Bridge construction");
        bridgeProject.setAgency(agency);
        bridgeProject.setOwner(admin);
        bridgeProject.setStatus(ProjectStatus.ACTIVE);
        bridgeProject.setStartDate(LocalDate.now());
        bridgeProject.setTargetDate(LocalDate.now().plusDays(40));
        Project savedBridge = projectService.create(bridgeProject, "PRE-01").project();

        Project solarProject = new Project();
        solarProject.setTitle("Solar Project");
        solarProject.setDescription("Solar farm construction");
        solarProject.setAgency(agency);
        solarProject.setOwner(admin);
        solarProject.setStatus(ProjectStatus.ACTIVE);
        solarProject.setStartDate(LocalDate.now());
        solarProject.setTargetDate(LocalDate.now().plusDays(40));
        Project savedSolar = projectService.create(solarProject, "PRE-21").project();

        List<Milestone> bridgeMilestones = milestoneService.forProject(savedBridge);
        List<Milestone> solarMilestones = milestoneService.forProject(savedSolar);

        assertEquals(4, bridgeMilestones.size());
        assertEquals(4, solarMilestones.size());
        assertNotEquals(bridgeMilestones.get(0).getTitle(), solarMilestones.get(0).getTitle());

        // Before any applicant has all submitted files approved, ALL milestones including Step 1 are locked
        assertFalse(milestoneService.hasApprovedApplicant(savedBridge));
        assertTrue(milestoneService.isLocked(savedBridge, bridgeMilestones.get(0)));
        assertTrue(milestoneService.isLocked(savedBridge, bridgeMilestones.get(1)));
        assertThrows(IllegalArgumentException.class, () -> submissionService.submitProof(
                savedBridge,
                bridgeMilestones.get(0).getId(),
                regularUser,
                "Trying step 1 before file approval",
                List.of(),
                List.of()));

        // Applicant uploads 2 files; approving only 1 keeps milestones locked
        Document doc1 = documentService.upload(
                savedBridge, null, regularUser,
                new MockMultipartFile("file", "id.pdf", "application/pdf", new byte[]{1, 2, 3}),
                null);
        Document doc2 = documentService.upload(
                savedBridge, null, regularUser,
                new MockMultipartFile("file", "clearance.pdf", "application/pdf", new byte[]{4, 5, 6}),
                null);

        documentService.reviewForProject(savedBridge.getId(), doc1.getId(), DocumentStatus.APPROVED, "OK");
        assertFalse(milestoneService.hasApprovedApplicant(savedBridge));
        assertTrue(milestoneService.isLocked(savedBridge, bridgeMilestones.get(0)));

        // Approving the applicant's remaining file unlocks Step 1 while Steps 2..4 stay locked
        documentService.reviewForProject(savedBridge.getId(), doc2.getId(), DocumentStatus.APPROVED, "All approved");
        assertTrue(milestoneService.hasApprovedApplicant(savedBridge));
        assertFalse(milestoneService.isLocked(savedBridge, bridgeMilestones.get(0)));
        assertTrue(milestoneService.isLocked(savedBridge, bridgeMilestones.get(1)));
        assertTrue(milestoneService.isLocked(savedBridge, bridgeMilestones.get(2)));
        assertTrue(milestoneService.isLocked(savedBridge, bridgeMilestones.get(3)));

        // Cannot submit proof for locked step 2
        assertThrows(IllegalArgumentException.class, () -> submissionService.submitProof(
                savedBridge,
                bridgeMilestones.get(1).getId(),
                regularUser,
                "Trying step 2 early",
                List.of(),
                List.of()));

        // Submit proof with message, image, and file for step 1
        MockMultipartFile image = new MockMultipartFile("images", "site-photo.png", "image/png", new byte[]{1, 2, 3});
        MockMultipartFile doc = new MockMultipartFile("files", "permit.pdf", "application/pdf", new byte[]{4, 5, 6});
        MilestoneSubmission sub = submissionService.submitProof(
                savedBridge,
                bridgeMilestones.get(0).getId(),
                regularUser,
                "Geotechnical survey and bridge permits uploaded.",
                List.of(image),
                List.of(doc));

        assertEquals(MilestoneSubmissionStatus.PENDING, sub.getStatus());
        assertEquals(2, sub.getFiles().size());
        assertTrue(sub.getFiles().get(0).isImage());
        assertFalse(sub.getFiles().get(1).isImage());

        // Rejecting keeps step 2 locked and allows resubmission
        MilestoneSubmission rejected = submissionService.review(sub.getId(), admin, MilestoneSubmissionStatus.REJECTED, "Need clearer scan");
        assertEquals(MilestoneSubmissionStatus.REJECTED, rejected.getStatus());
        assertTrue(milestoneService.isLocked(savedBridge, bridgeMilestones.get(1)));

        MilestoneSubmission resubmitted = submissionService.submitProof(
                savedBridge,
                bridgeMilestones.get(0).getId(),
                regularUser,
                "Uploaded clearer scan",
                List.of(),
                List.of(new MockMultipartFile("files", "permit-clear.pdf", "application/pdf", new byte[]{7, 8, 9})));

        // Approving step 1 completes it and unlocks step 2
        MilestoneSubmission approved = submissionService.review(resubmitted.getId(), admin, MilestoneSubmissionStatus.APPROVED, "Looks good");
        assertEquals(MilestoneSubmissionStatus.APPROVED, approved.getStatus());
        assertEquals(MilestoneStatus.COMPLETED, milestoneService.forProject(savedBridge).get(0).getStatus());
        assertFalse(milestoneService.isLocked(savedBridge, milestoneService.forProject(savedBridge).get(1)));
        assertTrue(milestoneService.isLocked(savedBridge, milestoneService.forProject(savedBridge).get(2)));
        assertEquals(25, milestoneService.progress(savedBridge));
    }

    @Test
    void allowsReuploadForRejectedRequirementWhileKeepingApprovedRequirementsLocked() {
        Agency agency = new Agency();
        agency.setName("Doc Agency");
        agency.setAcronym("DA");
        agencies.save(agency);

        AppUser admin = new AppUser();
        admin.setFullName("Doc Admin");
        admin.setEmail("doc-admin@test.ph");
        admin.setPasswordHash("hashed");
        admin.setRole(Role.ADMIN);
        admin.setApproved(true);
        admin.setEnabled(true);
        admin.setAgency(agency);
        users.save(admin);

        AppUser applicant = new AppUser();
        applicant.setFullName("Doc Applicant");
        applicant.setEmail("doc-user@test.ph");
        applicant.setPasswordHash("hashed");
        applicant.setRole(Role.USER);
        applicant.setApproved(true);
        applicant.setEnabled(true);
        applicant.setAgency(agency);
        users.save(applicant);

        Project customProject = new Project();
        customProject.setTitle("Custom Doc Project");
        customProject.setDescription("Testing rejected requirement re-upload");
        customProject.setAgency(agency);
        customProject.setOwner(admin);
        customProject.setStatus(ProjectStatus.ACTIVE);
        customProject.setStartDate(LocalDate.now());
        customProject.setTargetDate(LocalDate.now().plusDays(30));
        Project saved = projectService.create(customProject, null).project();

        ComplianceRequirement reqApproved = complianceService.addRequirement(
                saved, "Permit A", "Valid permit", "PDF", LocalDate.now().plusDays(5), null, true, null);
        ComplianceRequirement reqRejected = complianceService.addRequirement(
                saved, "Permit B", "Clear scan", "PDF", LocalDate.now().plusDays(5), null, true, null);

        Document docA = documentService.upload(
                saved, reqApproved, applicant,
                new MockMultipartFile("file", "permit-a.pdf", "application/pdf", new byte[]{1, 2}), null);
        Document docB = documentService.upload(
                saved, reqRejected, applicant,
                new MockMultipartFile("file", "permit-b-v1.pdf", "application/pdf", new byte[]{3, 4}), null);

        // Pending requirements cannot be overwritten
        assertThrows(IllegalArgumentException.class, () -> documentService.upload(
                saved, reqApproved, applicant,
                new MockMultipartFile("file", "permit-a-dup.pdf", "application/pdf", new byte[]{5, 6}), null));

        // Approve A and reject B
        documentService.reviewForProject(saved.getId(), docA.getId(), DocumentStatus.APPROVED, "Good");
        documentService.reviewForProject(saved.getId(), docB.getId(), DocumentStatus.REJECTED, "Blurry scan");

        // Approved requirement stays locked
        assertThrows(IllegalArgumentException.class, () -> documentService.upload(
                saved, reqApproved, applicant,
                new MockMultipartFile("file", "permit-a-v2.pdf", "application/pdf", new byte[]{7, 8}), null));

        // Milestones remain locked because applicant's Permit B is rejected
        assertFalse(milestoneService.hasApprovedApplicant(saved));

        // Rejected requirement can be re-uploaded as v2 and then approved
        Document docBV2 = documentService.upload(
                saved, reqRejected, applicant,
                new MockMultipartFile("file", "permit-b-v2.pdf", "application/pdf", new byte[]{9, 10}), null);
        assertEquals(2, docBV2.getVersion());

        documentService.reviewForProject(saved.getId(), docBV2.getId(), DocumentStatus.APPROVED, "Clear now");
        assertTrue(milestoneService.hasApprovedApplicant(saved));
    }
}
