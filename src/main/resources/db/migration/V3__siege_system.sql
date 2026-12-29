CREATE TABLE IF NOT EXISTS clan_sieges (
  id CHAR(36) PRIMARY KEY,
  defender_clan_id CHAR(36) NOT NULL,
  attacker_uuid CHAR(36) NOT NULL,
  attacker_name VARCHAR(32) NOT NULL,
  attacker_clan_id CHAR(36) NULL,
  state VARCHAR(16) NOT NULL,
  origin_world VARCHAR(64) NOT NULL,
  origin_x INT NOT NULL,
  origin_y INT NOT NULL,
  origin_z INT NOT NULL,
  declared_at TIMESTAMP(3) NOT NULL,
  active_at TIMESTAMP(3) NOT NULL,
  ends_at TIMESTAMP(3) NOT NULL,
  shield_until TIMESTAMP(3) NOT NULL,
  breaches INT NOT NULL DEFAULT 0,
  coffer_looted INT NOT NULL DEFAULT 0,
  CONSTRAINT fk_siege_defender FOREIGN KEY (defender_clan_id) REFERENCES clans(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS clan_siege_shields (
  clan_id CHAR(36) PRIMARY KEY,
  shield_until TIMESTAMP(3) NOT NULL,
  CONSTRAINT fk_shield_clan FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_sieges_defender_state ON clan_sieges(defender_clan_id, state);
