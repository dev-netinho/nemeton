CREATE TABLE IF NOT EXISTS known_players (
  player_uuid CHAR(36) PRIMARY KEY,
  player_name VARCHAR(32) NOT NULL,
  player_name_lower VARCHAR(32) NOT NULL,
  first_seen_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  last_seen_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_known_players_name (player_name_lower)
);

CREATE TABLE IF NOT EXISTS supporter_orders (
  order_id CHAR(36) PRIMARY KEY,
  player_uuid CHAR(36) NOT NULL,
  player_name VARCHAR(32) NOT NULL,
  tier VARCHAR(16) NOT NULL,
  payment_method VARCHAR(16) NOT NULL,
  amount_brl DECIMAL(10,2) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
  mp_payment_id VARCHAR(96) NULL,
  mp_preference_id VARCHAR(96) NULL,
  payer_email VARCHAR(120) NULL,
  pix_qr_code TEXT NULL,
  pix_qr_base64 MEDIUMTEXT NULL,
  checkout_url VARCHAR(512) NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  expires_at TIMESTAMP(3) NULL,
  approved_at TIMESTAMP(3) NULL,
  fulfilled_at TIMESTAMP(3) NULL,
  UNIQUE KEY uk_supporter_orders_mp_payment (mp_payment_id),
  INDEX idx_supporter_orders_status (status, created_at),
  INDEX idx_supporter_orders_player (player_uuid, created_at)
);
