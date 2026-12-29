CREATE TABLE IF NOT EXISTS supporters (
  player_uuid CHAR(36) PRIMARY KEY,
  player_name VARCHAR(32) NOT NULL,
  discord_id VARCHAR(32) NULL,
  tier VARCHAR(16) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  started_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  expires_at TIMESTAMP(3) NULL,
  payment_provider VARCHAR(24) NOT NULL DEFAULT 'MANUAL',
  external_payment_id VARCHAR(96) NULL,
  nick_color VARCHAR(32) NOT NULL DEFAULT 'EMERALD',
  title_text VARCHAR(32) NOT NULL DEFAULT 'APOIADOR',
  particle_style VARCHAR(32) NOT NULL DEFAULT 'NONE',
  join_effect VARCHAR(32) NOT NULL DEFAULT 'CHIME',
  clan_tag_color VARCHAR(32) NOT NULL DEFAULT 'NONE',
  territory_greeting VARCHAR(64) NULL,
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_supporters_external_payment (external_payment_id)
);

CREATE INDEX IF NOT EXISTS idx_supporters_status_expires ON supporters(status, expires_at);
CREATE INDEX IF NOT EXISTS idx_supporters_discord ON supporters(discord_id);
