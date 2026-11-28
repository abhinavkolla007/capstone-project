-- Versioned initial schema. UUIDs supplied by Java.



CREATE TABLE users (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    email varchar(255),
    password_hash varchar(255),
    role varchar(255),
    enabled boolean
);

CREATE TABLE cloud_services (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    name varchar(255),
    metric_name varchar(255),
    environment varchar(255),
    description varchar(255),
    source varchar(255),
    enabled boolean
);

CREATE TABLE telemetry_metrics (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    service_id uuid REFERENCES cloud_services(id),
    window_start timestamptz,
    window_end timestamptz,
    source varchar(255),
    quality varchar(255),
    coverage double precision,
    requests double precision,
    failures double precision,
    p50 double precision,
    p95 double precision,
    p99 double precision,
    cpu double precision,
    memory double precision,
    disk double precision,
    network double precision,
    database_latency double precision,
    uptime double precision,
    healthy_containers integer,
    total_containers integer,
    ready_pods integer,
    total_pods integer,
    buckets text
);

CREATE TABLE slos (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    service_id uuid REFERENCES cloud_services(id),
    kind varchar(255),
    target double precision,
    latency_threshold double precision,
    window_days integer,
    status varchar(255),
    training_source varchar(255),
    training_start timestamptz,
    training_end timestamptz,
    sample_count integer,
    algorithm varchar(255),
    explanation text,
    approved_by uuid REFERENCES users(id),
    approved_at timestamptz
);

CREATE TABLE reliability_evaluations (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    service_id uuid REFERENCES cloud_services(id),
    slo_id uuid REFERENCES slos(id),
    window_start timestamptz,
    window_end timestamptz,
    quality varchar(255),
    availability double precision,
    error_rate double precision,
    latency_success double precision,
    allowed double precision,
    consumed double precision,
    remaining double precision,
    remaining_percent double precision,
    burn_rate double precision,
    burn_window_minutes integer,
    health varchar(255)
);

CREATE TABLE incidents (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    service_id uuid REFERENCES cloud_services(id),
    title varchar(255),
    status varchar(255),
    resolved_at timestamptz
);

CREATE TABLE alerts (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    service_id uuid REFERENCES cloud_services(id),
    incident_id uuid REFERENCES incidents(id),
    condition_key varchar(255),
    severity varchar(255),
    status varchar(255),
    message text,
    evidence text,
    last_seen timestamptz,
    acknowledged_by uuid REFERENCES users(id),
    acknowledged_at timestamptz,
    resolved_at timestamptz,
    healthy_streak integer
);

CREATE TABLE recommendations (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    service_id uuid REFERENCES cloud_services(id),
    incident_id uuid REFERENCES incidents(id),
    possible_cause varchar(255),
    evidence text,
    action text,
    confidence varchar(255),
    status varchar(255),
    reviewed_by uuid REFERENCES users(id),
    reviewed_at timestamptz
);

CREATE TABLE cloud_resources (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    service_id uuid REFERENCES cloud_services(id),
    provider varchar(255),
    resource_type varchar(255),
    external_id varchar(255),
    region varchar(255)
);

CREATE TABLE slo_policies (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    service_id uuid REFERENCES cloud_services(id),
    history_days integer,
    safety_margin double precision,
    warning_burn double precision,
    critical_burn double precision,
    min_requests integer,
    min_coverage double precision,
    recovery_streak integer
);

CREATE TABLE service_assignments (service_id uuid REFERENCES cloud_services(id), user_id uuid REFERENCES users(id), PRIMARY KEY(service_id,user_id));
CREATE UNIQUE INDEX users_email ON users(email);
CREATE UNIQUE INDEX service_metric_name ON cloud_services(metric_name);
CREATE UNIQUE INDEX service_policy ON slo_policies(service_id);
CREATE UNIQUE INDEX telemetry_window ON telemetry_metrics(service_id, source, window_end);
CREATE INDEX telemetry_history ON telemetry_metrics(service_id, source, window_end DESC);
CREATE INDEX evaluation_history ON reliability_evaluations(service_id, created_at DESC);
CREATE UNIQUE INDEX active_slo ON slos(service_id,kind) WHERE status='ACTIVE';
CREATE UNIQUE INDEX active_alert ON alerts(service_id,condition_key) WHERE status IN ('OPEN','ACKNOWLEDGED');
ALTER TABLE users ADD CONSTRAINT valid_role CHECK(role IN ('ADMIN','SRE','DEVELOPER'));
ALTER TABLE slos ADD CONSTRAINT valid_target CHECK(target > 0 AND target < 100);
ALTER TABLE telemetry_metrics ADD CONSTRAINT valid_window CHECK(window_end > window_start);
ALTER TABLE telemetry_metrics ADD CONSTRAINT valid_counts CHECK(requests >= 0 AND failures >= 0 AND failures <= requests);
ALTER TABLE users ALTER COLUMN email SET NOT NULL;
ALTER TABLE users ALTER COLUMN password_hash SET NOT NULL;
ALTER TABLE users ALTER COLUMN role SET NOT NULL;
ALTER TABLE cloud_services ALTER COLUMN name SET NOT NULL;
ALTER TABLE cloud_services ALTER COLUMN metric_name SET NOT NULL;
ALTER TABLE telemetry_metrics ALTER COLUMN service_id SET NOT NULL;
ALTER TABLE telemetry_metrics ALTER COLUMN window_start SET NOT NULL;
ALTER TABLE telemetry_metrics ALTER COLUMN window_end SET NOT NULL;
ALTER TABLE telemetry_metrics ADD CONSTRAINT coverage_range CHECK(coverage BETWEEN 0 AND 100);
ALTER TABLE slos ADD CONSTRAINT slo_kind CHECK(kind IN ('AVAILABILITY','LATENCY'));
ALTER TABLE slos ADD CONSTRAINT slo_status CHECK(status IN ('PROPOSED','ACTIVE','RETIRED','REJECTED'));
ALTER TABLE slos ADD CONSTRAINT latency_threshold_required CHECK(kind <> 'LATENCY' OR latency_threshold > 0);
ALTER TABLE alerts ADD CONSTRAINT alert_status CHECK(status IN ('OPEN','ACKNOWLEDGED','RESOLVED'));
ALTER TABLE slo_policies ADD CONSTRAINT burn_order CHECK(critical_burn > warning_burn AND warning_burn > 0);
