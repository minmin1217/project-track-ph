-- Project Track PH database structure (MySQL 8 / MariaDB)
-- Made from the live app tables on 2026-12-11.
-- You usually do NOT need to run this: the app creates these tables by itself on first start.
-- Use it if you want to create the database by hand, e.g. in phpMyAdmin or MySQL Workbench.

CREATE DATABASE IF NOT EXISTS project_track_ph CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE project_track_ph;

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `agencies` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `acronym` varchar(30) DEFAULT NULL,
  `address` varchar(255) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `name` varchar(180) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_agency_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `app_users` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `approved` bit(1) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `department` varchar(120) DEFAULT NULL,
  `email` varchar(180) NOT NULL,
  `enabled` bit(1) NOT NULL,
  `full_name` varchar(120) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `role` enum('ADMIN','USER') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `agency_id` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_user_email` (`email`),
  KEY `idx_user_role` (`role`),
  KEY `FK8j2d7ncsv6q1k4ogf4jl6erjf` (`agency_id`),
  CONSTRAINT `FK8j2d7ncsv6q1k4ogf4jl6erjf` FOREIGN KEY (`agency_id`) REFERENCES `agencies` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `audit_logs` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `action` varchar(60) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(1000) NOT NULL,
  `entity_id` bigint(20) DEFAULT NULL,
  `entity_type` varchar(120) DEFAULT NULL,
  `ip_address` varchar(45) DEFAULT NULL,
  `user_id` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_audit_created` (`created_at`),
  KEY `idx_audit_user` (`user_id`),
  KEY `idx_audit_action` (`action`),
  CONSTRAINT `FKqtxpcyjfyvcehqtn8n73di8du` FOREIGN KEY (`user_id`) REFERENCES `app_users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `compliance_requirements` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(1000) NOT NULL,
  `due_date` date NOT NULL,
  `expiry_date` date DEFAULT NULL,
  `mandatory` bit(1) NOT NULL,
  `name` varchar(200) NOT NULL,
  `notes` varchar(1000) DEFAULT NULL,
  `required_document_type` varchar(120) NOT NULL,
  `status` enum('PENDING','SUBMITTED','COMPLIANT','NON_COMPLIANT','OVERDUE') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `project_id` bigint(20) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_req_project_status` (`project_id`,`status`),
  KEY `idx_req_due` (`due_date`),
  CONSTRAINT `FKrkggoa08wgjus9k29kq6cu3xl` FOREIGN KEY (`project_id`) REFERENCES `projects` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `documents` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `content_type` varchar(100) NOT NULL,
  `expiry_date` date DEFAULT NULL,
  `file_size` bigint(20) NOT NULL,
  `original_filename` varchar(255) NOT NULL,
  `review_comment` varchar(1500) DEFAULT NULL,
  `reviewed_at` datetime(6) DEFAULT NULL,
  `sha256` varchar(64) NOT NULL,
  `status` enum('PENDING','APPROVED','REJECTED','EXPIRED') NOT NULL,
  `stored_filename` varchar(255) NOT NULL,
  `uploaded_at` datetime(6) NOT NULL,
  `version` int(11) NOT NULL,
  `project_id` bigint(20) NOT NULL,
  `requirement_id` bigint(20) DEFAULT NULL,
  `uploaded_by_id` bigint(20) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_doc_project_status` (`project_id`,`status`),
  KEY `idx_doc_requirement` (`requirement_id`),
  KEY `idx_doc_uploaded` (`uploaded_at`),
  KEY `FK9pc205y5b7i3u133y1clfh9r1` (`uploaded_by_id`),
  CONSTRAINT `FK9pc205y5b7i3u133y1clfh9r1` FOREIGN KEY (`uploaded_by_id`) REFERENCES `app_users` (`id`),
  CONSTRAINT `FKn3yorpjknmi88ikdmdrrkrp0g` FOREIGN KEY (`project_id`) REFERENCES `projects` (`id`),
  CONSTRAINT `FKnscsfft8auujjs1bt1vb8drs1` FOREIGN KEY (`requirement_id`) REFERENCES `compliance_requirements` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `milestone_submission_files` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `content_type` varchar(255) NOT NULL,
  `file_size` bigint(20) NOT NULL,
  `image` bit(1) NOT NULL,
  `original_filename` varchar(255) NOT NULL,
  `sha256` varchar(64) NOT NULL,
  `stored_filename` varchar(255) NOT NULL,
  `uploaded_at` datetime(6) NOT NULL,
  `submission_id` bigint(20) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ms_sub_file_submission` (`submission_id`),
  CONSTRAINT `FKkqms9uyx3hsxy2jroi3cwta66` FOREIGN KEY (`submission_id`) REFERENCES `milestone_submissions` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `milestone_submissions` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `message` varchar(3000) DEFAULT NULL,
  `review_comment` varchar(1500) DEFAULT NULL,
  `reviewed_at` datetime(6) DEFAULT NULL,
  `status` varchar(30) NOT NULL,
  `submitted_at` datetime(6) NOT NULL,
  `milestone_id` bigint(20) NOT NULL,
  `project_id` bigint(20) NOT NULL,
  `reviewed_by_id` bigint(20) DEFAULT NULL,
  `submitted_by_id` bigint(20) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ms_sub_milestone` (`milestone_id`,`submitted_at`),
  KEY `idx_ms_sub_project` (`project_id`,`submitted_at`),
  KEY `idx_ms_sub_status` (`status`,`submitted_at`),
  KEY `FKoxa8a38uni36vf8fa3drx4tdj` (`reviewed_by_id`),
  KEY `FK9wp8iftli4nij4r78gikvdy7n` (`submitted_by_id`),
  CONSTRAINT `FK9wp8iftli4nij4r78gikvdy7n` FOREIGN KEY (`submitted_by_id`) REFERENCES `app_users` (`id`),
  CONSTRAINT `FKo342dbsltkseagkje7wbywneg` FOREIGN KEY (`project_id`) REFERENCES `projects` (`id`),
  CONSTRAINT `FKoxa8a38uni36vf8fa3drx4tdj` FOREIGN KEY (`reviewed_by_id`) REFERENCES `app_users` (`id`),
  CONSTRAINT `FKqk049h986a2s62fjt4fjw6ndm` FOREIGN KEY (`milestone_id`) REFERENCES `milestones` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `milestones` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `completion_percent` int(11) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `due_date` date NOT NULL,
  `sequence_order` int(11) DEFAULT NULL,
  `status` enum('PENDING','IN_PROGRESS','COMPLETED','BLOCKED') NOT NULL,
  `title` varchar(200) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `project_id` bigint(20) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_milestone_project_due` (`project_id`,`due_date`),
  CONSTRAINT `FK2a7fp7wfu0qc1pq3wiifbksge` FOREIGN KEY (`project_id`) REFERENCES `projects` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `notifications` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `dedupe_key` varchar(220) NOT NULL,
  `message` varchar(1200) NOT NULL,
  `project_id` bigint(20) DEFAULT NULL,
  `read_at` datetime(6) DEFAULT NULL,
  `severity` varchar(30) NOT NULL,
  `title` varchar(160) NOT NULL,
  `user_id` bigint(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_notification_dedupe` (`dedupe_key`),
  KEY `idx_notification_user_read` (`user_id`,`read_at`),
  CONSTRAINT `FKkxpkwudgh8fqu6yqw1evf53u1` FOREIGN KEY (`user_id`) REFERENCES `app_users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `project_applications` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `admin_comment` varchar(2000) DEFAULT NULL,
  `applied_at` datetime(6) NOT NULL,
  `content_type` varchar(100) DEFAULT NULL,
  `file_size` bigint(20) DEFAULT NULL,
  `message` varchar(2000) DEFAULT NULL,
  `original_filename` varchar(255) DEFAULT NULL,
  `reviewed_at` datetime(6) DEFAULT NULL,
  `sha256` varchar(64) DEFAULT NULL,
  `status` enum('PENDING','APPROVED','REJECTED') NOT NULL,
  `stored_filename` varchar(255) DEFAULT NULL,
  `applicant_id` bigint(20) NOT NULL,
  `project_id` bigint(20) NOT NULL,
  `reviewed_by_id` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_project_application_applicant` (`project_id`,`applicant_id`),
  KEY `idx_project_application_status` (`project_id`,`status`),
  KEY `FKb33y4jtn6wkaq8s36lmf2eaws` (`applicant_id`),
  KEY `FKbhc1d1qf2qyqqmw6pvw25xyqf` (`reviewed_by_id`),
  CONSTRAINT `FKb33y4jtn6wkaq8s36lmf2eaws` FOREIGN KEY (`applicant_id`) REFERENCES `app_users` (`id`),
  CONSTRAINT `FKbhc1d1qf2qyqqmw6pvw25xyqf` FOREIGN KEY (`reviewed_by_id`) REFERENCES `app_users` (`id`),
  CONSTRAINT `FKc6jq10knr6gi8us7c7dvexjhd` FOREIGN KEY (`project_id`) REFERENCES `projects` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `projects` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `category` varchar(100) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(3000) NOT NULL,
  `implementation_scope` varchar(300) DEFAULT NULL,
  `preset_id` varchar(20) DEFAULT NULL,
  `priority` varchar(50) DEFAULT NULL,
  `start_date` date NOT NULL,
  `status` enum('DRAFT','ACTIVE','AT_RISK','ON_HOLD','COMPLETED','ARCHIVED') NOT NULL,
  `target_date` date NOT NULL,
  `title` varchar(200) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `agency_id` bigint(20) NOT NULL,
  `owner_id` bigint(20) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_project_status` (`status`),
  KEY `idx_project_due` (`target_date`),
  KEY `FK69bh8yc41w5a1hb5pyeud8lbt` (`agency_id`),
  KEY `FKigx4rt0cp4a2e3wqpkpiwhdox` (`owner_id`),
  CONSTRAINT `FK69bh8yc41w5a1hb5pyeud8lbt` FOREIGN KEY (`agency_id`) REFERENCES `agencies` (`id`),
  CONSTRAINT `FKigx4rt0cp4a2e3wqpkpiwhdox` FOREIGN KEY (`owner_id`) REFERENCES `app_users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `stored_file_blobs` (
  `stored_filename` varchar(255) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `data` longblob NOT NULL,
  PRIMARY KEY (`stored_filename`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
