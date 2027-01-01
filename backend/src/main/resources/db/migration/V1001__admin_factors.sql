CREATE TABLE admin_factors (
  principal_id UUID PRIMARY KEY REFERENCES residents(id) ON DELETE CASCADE,
  ciphertext VARCHAR(256) NOT NULL,
  recovery_hash VARCHAR(64) NOT NULL,
  last_step BIGINT NOT NULL
);

CREATE TABLE sign_in_history (
  id UUID PRIMARY KEY,
  principal_id UUID NOT NULL REFERENCES residents(id) ON DELETE CASCADE,
  happened_at BIGINT NOT NULL
);
CREATE INDEX sign_in_recent ON sign_in_history(principal_id, happened_at DESC);
