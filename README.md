# Project Track PH — Documentation & Compliance Management

A production-minded Spring Boot MVC implementation of the Documentation and Compliance Management System described in the supplied capstone PDF.

## Live website

- Website: https://project-track-ph.onrender.com (free plan: the first visit after a quiet period can take 1–3 minutes)
- Hosting: Render (Docker, `render.yaml`) + Aiven PostgreSQL (free plan)
- Step-by-step guide with pictures: `docs/DEPLOYMENT-GUIDE.docx` (also `.pdf` and `.html`)
- Database structure: `database/project_track_ph_schema_postgres.sql` (website) and `database/project_track_ph_schema_mysql.sql` (MySQL/XAMPP)

To update the website, push to the `main` branch on GitHub; Render rebuilds and redeploys automatically.

## What is included

The implementation covers the five core processes described in the source:

1. Manage Projects & Users — registration, account approval, agency/project records, role-based access.
2. Document Control — secure file upload, SHA-256 integrity hash, versioning, document review, approval/rejection and status synchronization.
3. Maintain Audit Trail — timestamped records of authentication, project, requirement, document and report activity.
4. Log User Actions — security-sensitive actions are written to the audit log with user/entity/IP context when available.
5. Generate Notifications & Alerts — scheduled deadline scanning, overdue alerts, upcoming reminders, deduplicated in-app notifications.

## Enhancements beyond the source specification

The PDF defines the core workflow; this implementation adds practical engineering improvements without changing the main business purpose:

- Responsive dashboard and mobile-friendly UI.
- Password hashing with BCrypt and controlled account approval.
- Project ownership authorization and admin-wide access.
- Document repository outside the web root with path-traversal protection.
- File extension allow-list and a 100 MB upload limit.
- SHA-256 document integrity hashes.
- Requirement-driven compliance status calculation.
- Version-aware compliance submissions.
- Audit-ready CSV management report export.
- H2 zero-setup demo profile plus MySQL production profile.
- Docker Compose file for MySQL.
- Health endpoint and production-friendly externalized configuration.

## Requirements

- Java 21+
- Maven 3.6.3+
- Spring Boot 3.2.5
- MySQL 8.x for production deployment, or H2 for zero-setup demonstration

Spring Boot 3.2.5 is the stable release targeted for this project and requires at least Java 17; this project targets Java 21.

## Run in Eclipse

1. Import the folder as an **Existing Maven Project**.
2. Ensure the project JRE is set to Java 21.
3. Run `DocumentationComplianceApplication.java` as **Spring Boot App**.
4. Open `http://localhost:8080`.

The default profile is H2, so no database setup is needed for a first demonstration.

## Demo accounts

Both accounts are seeded on an empty database:

- Admin: `admin@projecttrack.ph`
- User: `user@projecttrack.ph`
- Default password: `ChangeMe@123`

Set `APP_SEED_ENABLED=false` after installing the demo data, and change the passwords before any real deployment.

## MySQL profile

Start MySQL with:

```bash
docker compose up -d mysql
```

Then launch with:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

Default Docker credentials are:

- database: `project_track_ph`
- username: `projecttrack`
- password: `projecttrack`

Override `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` for another environment.

## Main URLs

- `/login` — sign in
- `/register` — request a user account
- `/dashboard` — operational dashboard
- `/projects` — project register and search
- `/projects/new` — create project
- `/notifications` — alert center
- `/admin/overview` — admin control center
- `/admin/documents` — document review queue
- `/admin/audit` — audit trail
- `/admin/reports` — compliance/management report
- `/admin/reports.csv` — CSV export
- `/actuator/health` — health check

## Configuration highlights

Environment variables supported by the app include:

- `PORT`
- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`
- `DOCUMENT_STORAGE_PATH`
- `DOCUMENT_MAX_FILE_SIZE`
- `APP_NOTIFICATIONS_ENABLED`
- `APP_NOTIFICATION_DAYS_BEFORE`
- `APP_SEED_ENABLED`
- `APP_SEED_PASSWORD`

## Data model

The core relational model is:

`Agency 1 ── * AppUser`

`Agency 1 ── * Project`

`AppUser 1 ── * Project`

`Project 1 ── * ComplianceRequirement`

`Project 1 ── * Document`

`ComplianceRequirement 1 ── * Document`

`AppUser 1 ── * AuditLog`

`AppUser 1 ── * Notification`

## Important production hardening

For actual government or sensitive organizational deployment, add HTTPS termination, managed object storage/private buckets, malware scanning, backup/restore testing, database encryption/backup policy, centralized log shipping, rate limiting, MFA/SSO, stronger content inspection, secrets management, and formal retention policies. Those concerns go beyond the core capstone scope and are intentionally not fabricated as already implemented here.
