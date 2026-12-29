package dev.nemeton.domain;

import java.util.*;

public final class TerritoryRules {
    public static final int BLOCKS_PER_CHUNK = 256;
    public static final int MIN_SIDE_LENGTH = 5;

    private TerritoryRules() {}

    public static long sanctuaryMaxBlocks(int sanctuaryChunkLimit) {
        return (long) Math.max(1, sanctuaryChunkLimit) * BLOCKS_PER_CHUNK;
    }

    public static long clanMaxBlocks(int clanChunkLimit) {
        return (long) Math.max(1, clanChunkLimit) * BLOCKS_PER_CHUNK;
    }

    public static long totalArea(Collection<TerritoryBox> areas) {
        long sum = 0L;
        for (TerritoryBox area : areas) sum += area.area();
        return sum;
    }

    public static void validateNewArea(TerritoryBox candidate, Collection<TerritoryBox> ownExisting,
                                       long maxBlocks, boolean overlapsAnyProtected, boolean overlapsHub) {
        if (candidate.width() < MIN_SIDE_LENGTH || candidate.depth() < MIN_SIDE_LENGTH) {
            throw new IllegalArgumentException("A seleção mínima é de " + MIN_SIDE_LENGTH + "×" + MIN_SIDE_LENGTH + " blocos.");
        }
        if (overlapsHub) {
            throw new IllegalArgumentException("Não é possível demarcar terreno perto da Clareira (Hub).");
        }
        if (overlapsAnyProtected) {
            throw new IllegalArgumentException("A seleção sobrepõe um terreno já protegido.");
        }
        long used = totalArea(ownExisting);
        if (used + candidate.area() > maxBlocks) {
            long remaining = Math.max(0L, maxBlocks - used);
            throw new IllegalArgumentException("Área excede seu limite (" + candidate.area() + " blocos² pedidos; restam "
                    + remaining + " de " + maxBlocks + " blocos²).");
        }
        if (!ownExisting.isEmpty() && ownExisting.stream().noneMatch(candidate::touchesEdge)) {
            throw new IllegalArgumentException("A nova área precisa encostar lateralmente em uma área que você já possui.");
        }
    }

    public static boolean areConnected(Collection<TerritoryBox> areas) {
        if (areas.size() <= 1) return true;
        List<TerritoryBox> list = new ArrayList<>(areas);
        Set<UUID> visited = new HashSet<>();
        Deque<TerritoryBox> queue = new ArrayDeque<>();
        queue.add(list.getFirst());
        visited.add(list.getFirst().id());
        while (!queue.isEmpty()) {
            TerritoryBox current = queue.remove();
            for (TerritoryBox other : list) {
                if (!visited.contains(other.id()) && (current.touchesEdge(other) || current.overlaps(other))) {
                    visited.add(other.id());
                    queue.add(other);
                }
            }
        }
        return visited.size() == list.size();
    }

    public static List<BorderPoint> externalPerimeterNear(Collection<TerritoryBox> areas, String world,
                                                          double viewerX, double viewerZ, int maxRadius) {
        if (areas.isEmpty()) return List.of();
        List<TerritoryBox> sameWorld = areas.stream().filter(a -> a.world().equals(world)).toList();
        if (sameWorld.isEmpty()) return List.of();

        double maxDistSq = (double) maxRadius * maxRadius;
        int minViewX = (int) Math.floor(viewerX) - maxRadius;
        int maxViewX = (int) Math.ceil(viewerX) + maxRadius;
        int minViewZ = (int) Math.floor(viewerZ) - maxRadius;
        int maxViewZ = (int) Math.ceil(viewerZ) + maxRadius;

        Map<Long, BorderPoint> dedup = new LinkedHashMap<>();
        for (TerritoryBox box : sameWorld) {
            if (box.maxX() < minViewX || box.minX() > maxViewX || box.maxZ() < minViewZ || box.minZ() > maxViewZ) {
                continue;
            }
            int xStart = Math.max(box.minX(), minViewX);
            int xEnd = Math.min(box.maxX(), maxViewX);
            int zStart = Math.max(box.minZ(), minViewZ);
            int zEnd = Math.min(box.maxZ(), maxViewZ);

            for (int x = xStart; x <= xEnd; x++) {
                if (!containsAny(sameWorld, world, x, box.minZ() - 1)) {
                    boolean corner = (x == box.minX() && !containsAny(sameWorld, world, x - 1, box.minZ()))
                            || (x == box.maxX() && !containsAny(sameWorld, world, x + 1, box.minZ()));
                    addPoint(dedup, x + 0.5, box.minZ() + 0.04, corner, viewerX, viewerZ, maxDistSq);
                }
                if (!containsAny(sameWorld, world, x, box.maxZ() + 1)) {
                    boolean corner = (x == box.minX() && !containsAny(sameWorld, world, x - 1, box.maxZ()))
                            || (x == box.maxX() && !containsAny(sameWorld, world, x + 1, box.maxZ()));
                    addPoint(dedup, x + 0.5, box.maxZ() + 0.96, corner, viewerX, viewerZ, maxDistSq);
                }
            }
            for (int z = zStart; z <= zEnd; z++) {
                if (!containsAny(sameWorld, world, box.minX() - 1, z)) {
                    boolean corner = (z == box.minZ() && !containsAny(sameWorld, world, box.minX(), z - 1))
                            || (z == box.maxZ() && !containsAny(sameWorld, world, box.minX(), z + 1));
                    addPoint(dedup, box.minX() + 0.04, z + 0.5, corner, viewerX, viewerZ, maxDistSq);
                }
                if (!containsAny(sameWorld, world, box.maxX() + 1, z)) {
                    boolean corner = (z == box.minZ() && !containsAny(sameWorld, world, box.maxX(), z - 1))
                            || (z == box.maxZ() && !containsAny(sameWorld, world, box.maxX(), z + 1));
                    addPoint(dedup, box.maxX() + 0.96, z + 0.5, corner, viewerX, viewerZ, maxDistSq);
                }
            }
        }
        return new ArrayList<>(dedup.values());
    }

    private static boolean containsAny(List<TerritoryBox> areas, String world, int x, int z) {
        for (TerritoryBox box : areas) {
            if (box.contains(world, x, z)) return true;
        }
        return false;
    }

    private static void addPoint(Map<Long, BorderPoint> dedup, double px, double pz, boolean corner,
                                 double viewerX, double viewerZ, double maxDistSq) {
        double dx = px - viewerX;
        double dz = pz - viewerZ;
        if (dx * dx + dz * dz > maxDistSq) return;
        long key = (Math.round(px * 4.0) << 32) ^ (Math.round(pz * 4.0) & 0xFFFFFFFFL);
        BorderPoint existing = dedup.get(key);
        if (existing == null || (corner && !existing.corner())) {
            dedup.put(key, new BorderPoint(px, pz, corner));
        }
    }

    public record BorderPoint(double x, double z, boolean corner) {}
}
