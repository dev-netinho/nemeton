package dev.nemeton.domain;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

public record PlayerCheckpoint(
        UUID playerId,
        String nameLower,
        String displayName,
        String world,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        Instant createdAt,
        Instant updatedAt
) {
    public static PlayerCheckpoint create(UUID playerId, String displayName, String world,
                                          double x, double y, double z, float yaw, float pitch,
                                          Instant existingCreatedAt, Instant now) {
        String clean = CheckpointRules.validateAndNormalizeName(displayName);
        String lower = clean.toLowerCase(Locale.ROOT);
        Instant created = existingCreatedAt != null ? existingCreatedAt : now;
        return new PlayerCheckpoint(playerId, lower, clean, world, x, y, z, yaw, pitch, created, now);
    }

    public int blockX() {
        return (int) Math.floor(x);
    }

    public int blockY() {
        return (int) Math.floor(y);
    }

    public int blockZ() {
        return (int) Math.floor(z);
    }
}
