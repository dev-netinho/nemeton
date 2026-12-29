CREATE TABLE IF NOT EXISTS sanctuary_areas (
  id CHAR(36) PRIMARY KEY,
  owner_uuid CHAR(36) NOT NULL,
  world_name VARCHAR(64) NOT NULL,
  min_x INT NOT NULL,
  min_z INT NOT NULL,
  max_x INT NOT NULL,
  max_z INT NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
);

CREATE TABLE IF NOT EXISTS clan_claim_areas (
  id CHAR(36) PRIMARY KEY,
  clan_id CHAR(36) NOT NULL,
  world_name VARCHAR(64) NOT NULL,
  min_x INT NOT NULL,
  min_z INT NOT NULL,
  max_x INT NOT NULL,
  max_z INT NOT NULL,
  created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_clan_area_clan FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_sanctuary_areas_owner ON sanctuary_areas(owner_uuid);
CREATE INDEX IF NOT EXISTS idx_sanctuary_areas_world ON sanctuary_areas(world_name, min_x, max_x, min_z, max_z);
CREATE INDEX IF NOT EXISTS idx_clan_areas_clan ON clan_claim_areas(clan_id);
CREATE INDEX IF NOT EXISTS idx_clan_areas_world ON clan_claim_areas(world_name, min_x, max_x, min_z, max_z);

ALTER TABLE supporters
  ADD COLUMN IF NOT EXISTS border_color VARCHAR(32) NOT NULL DEFAULT 'DEFAULT';

INSERT INTO sanctuary_areas (id, owner_uuid, world_name, min_x, min_z, max_x, max_z)
SELECT UUID(), s.owner_uuid, s.world_name, s.chunk_x * 16, s.chunk_z * 16, s.chunk_x * 16 + 15, s.chunk_z * 16 + 15
FROM sanctuaries s
WHERE NOT EXISTS (
  SELECT 1 FROM sanctuary_areas a
  WHERE a.owner_uuid = s.owner_uuid
    AND a.world_name = s.world_name
    AND a.min_x = s.chunk_x * 16
    AND a.min_z = s.chunk_z * 16
    AND a.max_x = s.chunk_x * 16 + 15
    AND a.max_z = s.chunk_z * 16 + 15
);

INSERT INTO clan_claim_areas (id, clan_id, world_name, min_x, min_z, max_x, max_z)
SELECT UUID(), c.clan_id, c.world_name, c.chunk_x * 16, c.chunk_z * 16, c.chunk_x * 16 + 15, c.chunk_z * 16 + 15
FROM clan_claims c
WHERE NOT EXISTS (
  SELECT 1 FROM clan_claim_areas a
  WHERE a.clan_id = c.clan_id
    AND a.world_name = c.world_name
    AND a.min_x = c.chunk_x * 16
    AND a.min_z = c.chunk_z * 16
    AND a.max_x = c.chunk_x * 16 + 15
    AND a.max_z = c.chunk_z * 16 + 15
);
