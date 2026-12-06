CREATE TABLE IF NOT EXISTS app_user (
 id BIGSERIAL PRIMARY KEY, username VARCHAR(60) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL, display_name VARCHAR(80) NOT NULL,
 role VARCHAR(20) NOT NULL CHECK(role IN ('STUDENT','TEACHER','ADMIN')),
 department VARCHAR(100) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS resource (
 id BIGSERIAL PRIMARY KEY, code VARCHAR(40) NOT NULL UNIQUE, name VARCHAR(100) NOT NULL,
 kind VARCHAR(20) NOT NULL CHECK(kind IN ('LAB','EQUIPMENT')), category VARCHAR(40) NOT NULL,
 location VARCHAR(120) NOT NULL, capacity INTEGER NOT NULL CHECK(capacity BETWEEN 1 AND 200),
 status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','MAINTENANCE')),
 description VARCHAR(1000) NOT NULL, features VARCHAR(400) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS reservation (
 id BIGSERIAL PRIMARY KEY, resource_id BIGINT NOT NULL REFERENCES resource(id),
 user_id BIGINT NOT NULL REFERENCES app_user(id), start_at TIMESTAMP NOT NULL, end_at TIMESTAMP NOT NULL,
 purpose VARCHAR(500) NOT NULL, participants INTEGER NOT NULL CHECK(participants > 0),
 status VARCHAR(20) NOT NULL CHECK(status IN ('PENDING','APPROVED','REJECTED','CANCELLED','BORROWED','RETURNED')),
 review_note VARCHAR(500), idempotency_key VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT reservation_time_order CHECK(start_at < end_at),
 CONSTRAINT reservation_idempotency UNIQUE(user_id,idempotency_key)
);
CREATE INDEX IF NOT EXISTS idx_reservation_resource_time ON reservation(resource_id,start_at,end_at,status);
CREATE INDEX IF NOT EXISTS idx_reservation_user_time ON reservation(user_id,start_at);
CREATE INDEX IF NOT EXISTS idx_reservation_status ON reservation(status,created_at);
CREATE TABLE IF NOT EXISTS audit_log (
 id BIGSERIAL PRIMARY KEY, actor_id BIGINT REFERENCES app_user(id), action VARCHAR(40) NOT NULL,
 entity_id BIGINT, summary VARCHAR(500) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_audit_created ON audit_log(created_at);
