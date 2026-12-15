ALTER TABLE adventurers ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE adventurers ADD CONSTRAINT adventurers_version_nonnegative CHECK (version >= 0);
