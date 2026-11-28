CREATE TABLE invites (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    org_id      BIGINT       NOT NULL,
    email       VARCHAR(255) NOT NULL,
    role        VARCHAR(20)  NOT NULL,
    token_hash  CHAR(64)     NOT NULL UNIQUE,
    invited_by  BIGINT       NOT NULL,
    expires_at  DATETIME(6)  NOT NULL,
    accepted_at DATETIME(6)  NULL,
    created_at  DATETIME(6)  NOT NULL,
    FOREIGN KEY (org_id) REFERENCES organizations (id),
    FOREIGN KEY (invited_by) REFERENCES users (id)
);
