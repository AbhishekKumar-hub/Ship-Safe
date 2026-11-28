-- Goes up by 1 on every change to any flag of this environment. SDKs use it as the ETag and for catch-up.
ALTER TABLE environments ADD COLUMN config_version BIGINT NOT NULL DEFAULT 0;
