# Implementation mapping to the supplied PDF

The supplied PDF describes the system mission as a digital platform for efficiently managing records, tracking compliance requirements, and ensuring documents follow the correct process. It identifies five core processes: Manage Projects and Users, Document Control, Maintain Audit Trail, Log User Actions, and Generate Notifications & Alerts.

The codebase maps those directly as follows:

| Source process | Implementation |
|---|---|
| 1.0 Manage Projects and Users | `AuthController`, `RegistrationService`, `ProfileController`, `ProjectController`, `UserService`, `Agency`, `AppUser`, `Project`, `Milestone` |
| 2.0 Document Control | `DocumentController`, `DocumentService`, `FileStorageService`, `Document`, `ComplianceRequirement` |
| 3.0 Maintain Audit Trail | `AuditService`, `AuditLog`, admin audit page, CSV/report generation |
| 4.0 Log User Actions | `SecurityEventListener`, `AuditService`, authentication/document/project/profile/report activity events |
| 5.0 Generate Notifications & Alerts | `NotificationService`, scheduled deadline scanning, requirement + milestone alerts, deduplicated in-app notifications |

The source also calls for milestones/timelines, approval/rejection states, automatic logs, user dashboards, and alerts for overdue/incomplete work. The implementation represents the compliance checklist as `ComplianceRequirement` records attached to each `Project`, with uploaded `Document` versions driving the requirement state. Project milestones are separate records so the system can track schedule work independently from compliance submission status.

The PDF's explicitly stated system boundary remains respected: this application organizes, monitors, and reports documentation/compliance activity rather than performing financial audits, external investigations, or legal enforcement.
