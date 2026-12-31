CREATE TABLE IF NOT EXISTS player_checkpoints (
  player_uuid CHAR(36) NOT NULL,
  name_lower VARCHAR(24) NOT NULL,
  display_name VARCHAR(24) NOT NULL,
  world_name VARCHAR(64) NOT NULL,
  x DOUBLE NOT NULL,
  y DOUBLE NOT NULL,
  z DOUBLE NOT NULL,
  yaw FLOAT NOT NULL,
  pitch FLOAT NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (player_uuid, name_lower),
  INDEX idx_player_checkpoints_player (player_uuid, created_at)
);
