-- Project Track PH database structure (PostgreSQL) - this is the one used on the website (Aiven).
-- Made from the live app tables on 2026-12-11.
-- You usually do NOT need to run this: the app creates these tables by itself on first start.


CREATE TABLE public.agencies (
    id bigint NOT NULL,
    acronym character varying(30),
    address character varying(255),
    created_at timestamp(6) without time zone NOT NULL,
    name character varying(180) NOT NULL
);

CREATE SEQUENCE public.agencies_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.agencies_id_seq OWNED BY public.agencies.id;

CREATE TABLE public.app_users (
    id bigint NOT NULL,
    approved boolean NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    department character varying(120),
    email character varying(180) NOT NULL,
    enabled boolean NOT NULL,
    full_name character varying(120) NOT NULL,
    password_hash character varying(255) NOT NULL,
    role character varying(20) NOT NULL,
    updated_at timestamp(6) without time zone NOT NULL,
    agency_id bigint,
    CONSTRAINT app_users_role_check CHECK (((role)::text = ANY ((ARRAY['ADMIN'::character varying, 'USER'::character varying])::text[])))
);

CREATE SEQUENCE public.app_users_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.app_users_id_seq OWNED BY public.app_users.id;

CREATE TABLE public.audit_logs (
    id bigint NOT NULL,
    action character varying(60) NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    description character varying(1000) NOT NULL,
    entity_id bigint,
    entity_type character varying(120),
    ip_address character varying(45),
    user_id bigint
);

CREATE SEQUENCE public.audit_logs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.audit_logs_id_seq OWNED BY public.audit_logs.id;

CREATE TABLE public.compliance_requirements (
    id bigint NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    description character varying(1000) NOT NULL,
    due_date date NOT NULL,
    expiry_date date,
    mandatory boolean NOT NULL,
    name character varying(200) NOT NULL,
    notes character varying(1000),
    required_document_type character varying(120) NOT NULL,
    status character varying(30) NOT NULL,
    updated_at timestamp(6) without time zone NOT NULL,
    project_id bigint NOT NULL,
    CONSTRAINT compliance_requirements_status_check CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'SUBMITTED'::character varying, 'COMPLIANT'::character varying, 'NON_COMPLIANT'::character varying, 'OVERDUE'::character varying])::text[])))
);

CREATE SEQUENCE public.compliance_requirements_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.compliance_requirements_id_seq OWNED BY public.compliance_requirements.id;

CREATE TABLE public.documents (
    id bigint NOT NULL,
    content_type character varying(100) NOT NULL,
    expiry_date date,
    file_size bigint NOT NULL,
    original_filename character varying(255) NOT NULL,
    review_comment character varying(1500),
    reviewed_at timestamp(6) without time zone,
    sha256 character varying(64) NOT NULL,
    status character varying(30) NOT NULL,
    stored_filename character varying(255) NOT NULL,
    uploaded_at timestamp(6) without time zone NOT NULL,
    version integer NOT NULL,
    project_id bigint NOT NULL,
    requirement_id bigint,
    uploaded_by_id bigint NOT NULL,
    CONSTRAINT documents_status_check CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'APPROVED'::character varying, 'REJECTED'::character varying, 'EXPIRED'::character varying])::text[])))
);

CREATE SEQUENCE public.documents_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.documents_id_seq OWNED BY public.documents.id;

CREATE TABLE public.milestone_submission_files (
    id bigint NOT NULL,
    content_type character varying(255) NOT NULL,
    file_size bigint NOT NULL,
    image boolean NOT NULL,
    original_filename character varying(255) NOT NULL,
    sha256 character varying(64) NOT NULL,
    stored_filename character varying(255) NOT NULL,
    uploaded_at timestamp(6) without time zone NOT NULL,
    submission_id bigint NOT NULL
);

CREATE SEQUENCE public.milestone_submission_files_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.milestone_submission_files_id_seq OWNED BY public.milestone_submission_files.id;

CREATE TABLE public.milestone_submissions (
    id bigint NOT NULL,
    message character varying(3000),
    review_comment character varying(1500),
    reviewed_at timestamp(6) without time zone,
    status character varying(30) NOT NULL,
    submitted_at timestamp(6) without time zone NOT NULL,
    milestone_id bigint NOT NULL,
    project_id bigint NOT NULL,
    reviewed_by_id bigint,
    submitted_by_id bigint NOT NULL
);

CREATE SEQUENCE public.milestone_submissions_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.milestone_submissions_id_seq OWNED BY public.milestone_submissions.id;

CREATE TABLE public.milestones (
    id bigint NOT NULL,
    completion_percent integer NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    description character varying(1000),
    due_date date NOT NULL,
    sequence_order integer,
    status character varying(30) NOT NULL,
    title character varying(200) NOT NULL,
    updated_at timestamp(6) without time zone NOT NULL,
    project_id bigint NOT NULL,
    CONSTRAINT milestones_status_check CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'IN_PROGRESS'::character varying, 'COMPLETED'::character varying, 'BLOCKED'::character varying])::text[])))
);

CREATE SEQUENCE public.milestones_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.milestones_id_seq OWNED BY public.milestones.id;

CREATE TABLE public.notifications (
    id bigint NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    dedupe_key character varying(220) NOT NULL,
    message character varying(1200) NOT NULL,
    project_id bigint,
    read_at timestamp(6) without time zone,
    severity character varying(30) NOT NULL,
    title character varying(160) NOT NULL,
    user_id bigint NOT NULL
);

CREATE SEQUENCE public.notifications_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.notifications_id_seq OWNED BY public.notifications.id;

CREATE TABLE public.project_applications (
    id bigint NOT NULL,
    admin_comment character varying(2000),
    applied_at timestamp(6) without time zone NOT NULL,
    content_type character varying(100),
    file_size bigint,
    message character varying(2000),
    original_filename character varying(255),
    reviewed_at timestamp(6) without time zone,
    sha256 character varying(64),
    status character varying(20) NOT NULL,
    stored_filename character varying(255),
    applicant_id bigint NOT NULL,
    project_id bigint NOT NULL,
    reviewed_by_id bigint,
    CONSTRAINT project_applications_status_check CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'APPROVED'::character varying, 'REJECTED'::character varying])::text[])))
);

CREATE SEQUENCE public.project_applications_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.project_applications_id_seq OWNED BY public.project_applications.id;

CREATE TABLE public.projects (
    id bigint NOT NULL,
    category character varying(100),
    created_at timestamp(6) without time zone NOT NULL,
    description character varying(3000) NOT NULL,
    implementation_scope character varying(300),
    preset_id character varying(20),
    priority character varying(50),
    start_date date NOT NULL,
    status character varying(30) NOT NULL,
    target_date date NOT NULL,
    title character varying(200) NOT NULL,
    updated_at timestamp(6) without time zone NOT NULL,
    agency_id bigint NOT NULL,
    owner_id bigint NOT NULL,
    CONSTRAINT projects_status_check CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'AT_RISK'::character varying, 'ON_HOLD'::character varying, 'COMPLETED'::character varying, 'ARCHIVED'::character varying])::text[])))
);

CREATE SEQUENCE public.projects_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.projects_id_seq OWNED BY public.projects.id;

CREATE TABLE public.stored_file_blobs (
    stored_filename character varying(255) NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    data bytea NOT NULL
);

ALTER TABLE ONLY public.agencies ALTER COLUMN id SET DEFAULT nextval('public.agencies_id_seq'::regclass);

ALTER TABLE ONLY public.app_users ALTER COLUMN id SET DEFAULT nextval('public.app_users_id_seq'::regclass);

ALTER TABLE ONLY public.audit_logs ALTER COLUMN id SET DEFAULT nextval('public.audit_logs_id_seq'::regclass);

ALTER TABLE ONLY public.compliance_requirements ALTER COLUMN id SET DEFAULT nextval('public.compliance_requirements_id_seq'::regclass);

ALTER TABLE ONLY public.documents ALTER COLUMN id SET DEFAULT nextval('public.documents_id_seq'::regclass);

ALTER TABLE ONLY public.milestone_submission_files ALTER COLUMN id SET DEFAULT nextval('public.milestone_submission_files_id_seq'::regclass);

ALTER TABLE ONLY public.milestone_submissions ALTER COLUMN id SET DEFAULT nextval('public.milestone_submissions_id_seq'::regclass);

ALTER TABLE ONLY public.milestones ALTER COLUMN id SET DEFAULT nextval('public.milestones_id_seq'::regclass);

ALTER TABLE ONLY public.notifications ALTER COLUMN id SET DEFAULT nextval('public.notifications_id_seq'::regclass);

ALTER TABLE ONLY public.project_applications ALTER COLUMN id SET DEFAULT nextval('public.project_applications_id_seq'::regclass);

ALTER TABLE ONLY public.projects ALTER COLUMN id SET DEFAULT nextval('public.projects_id_seq'::regclass);

ALTER TABLE ONLY public.agencies
    ADD CONSTRAINT agencies_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.app_users
    ADD CONSTRAINT app_users_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.audit_logs
    ADD CONSTRAINT audit_logs_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.compliance_requirements
    ADD CONSTRAINT compliance_requirements_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.documents
    ADD CONSTRAINT documents_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.agencies
    ADD CONSTRAINT idx_agency_name UNIQUE (name);

ALTER TABLE ONLY public.notifications
    ADD CONSTRAINT idx_notification_dedupe UNIQUE (dedupe_key);

ALTER TABLE ONLY public.app_users
    ADD CONSTRAINT idx_user_email UNIQUE (email);

ALTER TABLE ONLY public.milestone_submission_files
    ADD CONSTRAINT milestone_submission_files_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.milestone_submissions
    ADD CONSTRAINT milestone_submissions_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.milestones
    ADD CONSTRAINT milestones_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.notifications
    ADD CONSTRAINT notifications_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.project_applications
    ADD CONSTRAINT project_applications_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.projects
    ADD CONSTRAINT projects_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.stored_file_blobs
    ADD CONSTRAINT stored_file_blobs_pkey PRIMARY KEY (stored_filename);

ALTER TABLE ONLY public.project_applications
    ADD CONSTRAINT uk_project_application_applicant UNIQUE (project_id, applicant_id);

CREATE INDEX idx_audit_action ON public.audit_logs USING btree (action);

CREATE INDEX idx_audit_created ON public.audit_logs USING btree (created_at);

CREATE INDEX idx_audit_user ON public.audit_logs USING btree (user_id);

CREATE INDEX idx_doc_project_status ON public.documents USING btree (project_id, status);

CREATE INDEX idx_doc_requirement ON public.documents USING btree (requirement_id);

CREATE INDEX idx_doc_uploaded ON public.documents USING btree (uploaded_at);

CREATE INDEX idx_milestone_project_due ON public.milestones USING btree (project_id, due_date);

CREATE INDEX idx_ms_sub_file_submission ON public.milestone_submission_files USING btree (submission_id);

CREATE INDEX idx_ms_sub_milestone ON public.milestone_submissions USING btree (milestone_id, submitted_at);

CREATE INDEX idx_ms_sub_project ON public.milestone_submissions USING btree (project_id, submitted_at);

CREATE INDEX idx_ms_sub_status ON public.milestone_submissions USING btree (status, submitted_at);

CREATE INDEX idx_notification_user_read ON public.notifications USING btree (user_id, read_at);

CREATE INDEX idx_project_application_status ON public.project_applications USING btree (project_id, status);

CREATE INDEX idx_project_due ON public.projects USING btree (target_date);

CREATE INDEX idx_project_status ON public.projects USING btree (status);

CREATE INDEX idx_req_due ON public.compliance_requirements USING btree (due_date);

CREATE INDEX idx_req_project_status ON public.compliance_requirements USING btree (project_id, status);

CREATE INDEX idx_user_role ON public.app_users USING btree (role);

ALTER TABLE ONLY public.milestones
    ADD CONSTRAINT fk2a7fp7wfu0qc1pq3wiifbksge FOREIGN KEY (project_id) REFERENCES public.projects(id);

ALTER TABLE ONLY public.projects
    ADD CONSTRAINT fk69bh8yc41w5a1hb5pyeud8lbt FOREIGN KEY (agency_id) REFERENCES public.agencies(id);

ALTER TABLE ONLY public.app_users
    ADD CONSTRAINT fk8j2d7ncsv6q1k4ogf4jl6erjf FOREIGN KEY (agency_id) REFERENCES public.agencies(id);

ALTER TABLE ONLY public.documents
    ADD CONSTRAINT fk9pc205y5b7i3u133y1clfh9r1 FOREIGN KEY (uploaded_by_id) REFERENCES public.app_users(id);

ALTER TABLE ONLY public.milestone_submissions
    ADD CONSTRAINT fk9wp8iftli4nij4r78gikvdy7n FOREIGN KEY (submitted_by_id) REFERENCES public.app_users(id);

ALTER TABLE ONLY public.project_applications
    ADD CONSTRAINT fkb33y4jtn6wkaq8s36lmf2eaws FOREIGN KEY (applicant_id) REFERENCES public.app_users(id);

ALTER TABLE ONLY public.project_applications
    ADD CONSTRAINT fkbhc1d1qf2qyqqmw6pvw25xyqf FOREIGN KEY (reviewed_by_id) REFERENCES public.app_users(id);

ALTER TABLE ONLY public.project_applications
    ADD CONSTRAINT fkc6jq10knr6gi8us7c7dvexjhd FOREIGN KEY (project_id) REFERENCES public.projects(id);

ALTER TABLE ONLY public.projects
    ADD CONSTRAINT fkigx4rt0cp4a2e3wqpkpiwhdox FOREIGN KEY (owner_id) REFERENCES public.app_users(id);

ALTER TABLE ONLY public.milestone_submission_files
    ADD CONSTRAINT fkkqms9uyx3hsxy2jroi3cwta66 FOREIGN KEY (submission_id) REFERENCES public.milestone_submissions(id);

ALTER TABLE ONLY public.notifications
    ADD CONSTRAINT fkkxpkwudgh8fqu6yqw1evf53u1 FOREIGN KEY (user_id) REFERENCES public.app_users(id);

ALTER TABLE ONLY public.documents
    ADD CONSTRAINT fkn3yorpjknmi88ikdmdrrkrp0g FOREIGN KEY (project_id) REFERENCES public.projects(id);

ALTER TABLE ONLY public.documents
    ADD CONSTRAINT fknscsfft8auujjs1bt1vb8drs1 FOREIGN KEY (requirement_id) REFERENCES public.compliance_requirements(id);

ALTER TABLE ONLY public.milestone_submissions
    ADD CONSTRAINT fko342dbsltkseagkje7wbywneg FOREIGN KEY (project_id) REFERENCES public.projects(id);

ALTER TABLE ONLY public.milestone_submissions
    ADD CONSTRAINT fkoxa8a38uni36vf8fa3drx4tdj FOREIGN KEY (reviewed_by_id) REFERENCES public.app_users(id);

ALTER TABLE ONLY public.milestone_submissions
    ADD CONSTRAINT fkqk049h986a2s62fjt4fjw6ndm FOREIGN KEY (milestone_id) REFERENCES public.milestones(id);

ALTER TABLE ONLY public.audit_logs
    ADD CONSTRAINT fkqtxpcyjfyvcehqtn8n73di8du FOREIGN KEY (user_id) REFERENCES public.app_users(id);

ALTER TABLE ONLY public.compliance_requirements
    ADD CONSTRAINT fkrkggoa08wgjus9k29kq6cu3xl FOREIGN KEY (project_id) REFERENCES public.projects(id);

