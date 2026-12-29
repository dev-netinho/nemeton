package dev.nemeton.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class ClanTrophy {
    private final UUID id;
    private final UUID clanId;
    private final BossType bossType;
    private final String world;
    private final int x;
    private final int y;
    private final int z;
    private final UUID placedBy;
    private final Instant placedAt;
    private volatile Instant lastScoredAt;

    public ClanTrophy(UUID id, UUID clanId, BossType bossType, String world, int x, int y, int z,
                      UUID placedBy, Instant placedAt, Instant lastScoredAt) {
        this.id = Objects.requireNonNull(id);
        this.clanId = Objects.requireNonNull(clanId);
        this.bossType = Objects.requireNonNull(bossType);
        this.world = Objects.requireNonNull(world);
        this.x = x;
        this.y = y;
        this.z = z;
        this.placedBy = Objects.requireNonNull(placedBy);
        this.placedAt = Objects.requireNonNull(placedAt);
        this.lastScoredAt = Objects.requireNonNull(lastScoredAt);
    }

    public UUID id() { return id; }
    public UUID clanId() { return clanId; }
    public BossType bossType() { return bossType; }
    public String world() { return world; }
    public int x() { return x; }
    public int y() { return y; }
    public int z() { return z; }
    public UUID placedBy() { return placedBy; }
    public Instant placedAt() { return placedAt; }
    public Instant lastScoredAt() { return lastScoredAt; }
    public void setLastScoredAt(Instant timestamp) { this.lastScoredAt = Objects.requireNonNull(timestamp); }

    public ChunkPos chunkPos() { return new ChunkPos(world, x >> 4, z >> 4); }
    public String positionKey() { return positionKey(world, x, y, z); }

    public static String positionKey(String world, int x, int y, int z) {
        return world + ":" + x + ":" + y + ":" + z;
    }
}
