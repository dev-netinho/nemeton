CREATE TABLE IF NOT EXISTS clan_trophies (
  id CHAR(36) PRIMARY KEY,
  clan_id CHAR(36) NOT NULL,
  boss_type VARCHAR(24) NOT NULL,
  world_name VARCHAR(64) NOT NULL,
  block_x INT NOT NULL,
  block_y INT NOT NULL,
  block_z INT NOT NULL,
  placed_by CHAR(36) NOT NULL,
  placed_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  last_scored_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_trophy_pos (world_name, block_x, block_y, block_z),
  CONSTRAINT fk_trophy_clan FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS market_listings (
  id CHAR(36) PRIMARY KEY,
  seller_uuid CHAR(36) NOT NULL,
  seller_name VARCHAR(32) NOT NULL,
  item_data MEDIUMTEXT NOT NULL,
  item_material VARCHAR(64) NOT NULL,
  item_name VARCHAR(128) NOT NULL,
  item_amount INT NOT NULL,
  currency VARCHAR(16) NOT NULL,
  price INT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  buyer_uuid CHAR(36) NULL,
  buyer_name VARCHAR(32) NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  sold_at TIMESTAMP(3) NULL
);

CREATE TABLE IF NOT EXISTS market_deliveries (
  id CHAR(36) PRIMARY KEY,
  player_uuid CHAR(36) NOT NULL,
  delivery_type VARCHAR(16) NOT NULL,
  currency VARCHAR(16) NULL,
  currency_amount INT NOT NULL DEFAULT 0,
  item_data MEDIUMTEXT NULL,
  summary VARCHAR(160) NOT NULL,
  claimed BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  claimed_at TIMESTAMP(3) NULL
);

CREATE TABLE IF NOT EXISTS season_scores (
  season_key VARCHAR(7) NOT NULL,
  clan_id CHAR(36) NOT NULL,
  trophy_points INT NOT NULL DEFAULT 0,
  boss_points INT NOT NULL DEFAULT 0,
  siege_points INT NOT NULL DEFAULT 0,
  defense_points INT NOT NULL DEFAULT 0,
  total_points INT NOT NULL DEFAULT 0,
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (season_key, clan_id),
  CONSTRAINT fk_season_score_clan FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS season_champions (
  season_key VARCHAR(7) PRIMARY KEY,
  clan_id CHAR(36) NULL,
  clan_name VARCHAR(32) NOT NULL,
  clan_tag VARCHAR(8) NOT NULL,
  total_points INT NOT NULL,
  member_names TEXT NOT NULL,
  crowned_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

CREATE TABLE IF NOT EXISTS boss_kills (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  boss_type VARCHAR(24) NOT NULL,
  killer_uuid CHAR(36) NULL,
  killer_name VARCHAR(32) NOT NULL,
  clan_id CHAR(36) NULL,
  participants TEXT NOT NULL,
  world_name VARCHAR(64) NOT NULL,
  killed_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

CREATE INDEX IF NOT EXISTS idx_trophies_clan ON clan_trophies(clan_id);
CREATE INDEX IF NOT EXISTS idx_market_status_created ON market_listings(status, created_at);
CREATE INDEX IF NOT EXISTS idx_market_seller ON market_listings(seller_uuid, status);
CREATE INDEX IF NOT EXISTS idx_deliveries_player ON market_deliveries(player_uuid, claimed);
CREATE INDEX IF NOT EXISTS idx_season_ranking ON season_scores(season_key, total_points);
CREATE INDEX IF NOT EXISTS idx_boss_kills_time ON boss_kills(killed_at);
