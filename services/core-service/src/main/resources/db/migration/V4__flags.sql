CREATE TABLE flags (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    org_id      BIGINT       NOT NULL,
    project_id  BIGINT       NOT NULL,
    flag_key    VARCHAR(100) NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500) NULL,
    created_at  DATETIME(6)  NOT NULL,
    UNIQUE (project_id, flag_key),
    FOREIGN KEY (org_id) REFERENCES organizations (id),
    FOREIGN KEY (project_id) REFERENCES projects (id)
);

CREATE TABLE flag_variants (
    flag_id     BIGINT      NOT NULL,
    sort_order  INT         NOT NULL,
    variant_key VARCHAR(50) NOT NULL,
    PRIMARY KEY (flag_id, sort_order),
    UNIQUE (flag_id, variant_key),
    FOREIGN KEY (flag_id) REFERENCES flags (id)
);

-- one row per flag per environment; version is the optimistic lock
CREATE TABLE flag_configs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    org_id          BIGINT      NOT NULL,
    flag_id         BIGINT      NOT NULL,
    environment_id  BIGINT      NOT NULL,
    enabled         BIT         NOT NULL,
    default_variant VARCHAR(50) NOT NULL,
    off_variant     VARCHAR(50) NOT NULL,
    salt            VARCHAR(32) NOT NULL,
    allow_list_json LONGTEXT    NOT NULL,
    rules_json      LONGTEXT    NOT NULL,
    version         BIGINT      NOT NULL,
    updated_at      DATETIME(6) NOT NULL,
    UNIQUE (flag_id, environment_id),
    FOREIGN KEY (org_id) REFERENCES organizations (id),
    FOREIGN KEY (flag_id) REFERENCES flags (id),
    FOREIGN KEY (environment_id) REFERENCES environments (id)
);
