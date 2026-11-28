CREATE TABLE organizations (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    created_at DATETIME(6)  NOT NULL
);

CREATE TABLE memberships (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    org_id     BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    role       VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE (org_id, user_id),
    FOREIGN KEY (org_id) REFERENCES organizations (id),
    FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE projects (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    org_id      BIGINT       NOT NULL,
    name        VARCHAR(100) NOT NULL,
    project_key VARCHAR(40)  NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    UNIQUE (org_id, project_key),
    FOREIGN KEY (org_id) REFERENCES organizations (id)
);

-- org_id is repeated here so every query can be limited to one organization
CREATE TABLE environments (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    org_id     BIGINT      NOT NULL,
    project_id BIGINT      NOT NULL,
    name       VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE (project_id, name),
    FOREIGN KEY (org_id) REFERENCES organizations (id),
    FOREIGN KEY (project_id) REFERENCES projects (id)
);

CREATE TABLE api_keys (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    org_id         BIGINT       NOT NULL,
    environment_id BIGINT       NOT NULL,
    name           VARCHAR(100) NOT NULL,
    key_prefix     VARCHAR(12)  NOT NULL,
    key_hash       CHAR(64)     NOT NULL UNIQUE,
    revoked        BIT          NOT NULL,
    created_at     DATETIME(6)  NOT NULL,
    FOREIGN KEY (org_id) REFERENCES organizations (id),
    FOREIGN KEY (environment_id) REFERENCES environments (id)
);
