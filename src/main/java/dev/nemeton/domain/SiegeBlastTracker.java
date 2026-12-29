package dev.nemeton.domain;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SiegeBlastTracker {
    public record BlockKey(String world, int x, int y, int z) {}
    public record HitResult(int hits, int threshold, boolean broken) {}

    private final Map<UUID, Map<BlockKey, Integer>> hitsBySiege = new ConcurrentHashMap<>();

    public HitResult recordHit(UUID siegeId, BlockKey block, int threshold) {
        int safeThreshold = Math.max(1, threshold);
        Map<BlockKey, Integer> blocks = hitsBySiege.computeIfAbsent(siegeId, ignored -> new ConcurrentHashMap<>());
        int next = blocks.merge(block, 1, Integer::sum);
        if (next >= safeThreshold) {
            blocks.remove(block);
            return new HitResult(safeThreshold, safeThreshold, true);
        }
        return new HitResult(next, safeThreshold, false);
    }

    public int currentHits(UUID siegeId, BlockKey block) {
        Map<BlockKey, Integer> blocks = hitsBySiege.get(siegeId);
        return blocks == null ? 0 : blocks.getOrDefault(block, 0);
    }

    public void clear(UUID siegeId) {
        hitsBySiege.remove(siegeId);
    }
}
