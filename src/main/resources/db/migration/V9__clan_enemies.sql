CREATE TABLE IF NOT EXISTS clan_enemies (
  clan_a CHAR(36) NOT NULL,
  clan_b CHAR(36) NOT NULL,
  declared_by_clan CHAR(36) NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (clan_a, clan_b),
  CONSTRAINT fk_enemy_clan_a FOREIGN KEY (clan_a) REFERENCES clans(id) ON DELETE CASCADE,
  CONSTRAINT fk_enemy_clan_b FOREIGN KEY (clan_b) REFERENCES clans(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_clan_enemies_b ON clan_enemies(clan_b);
