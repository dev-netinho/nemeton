package dev.nemeton.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record TerritoryBox(UUID id, String world, int minX, int minZ, int maxX, int maxZ) {
    public TerritoryBox {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(world, "world");
        if (minX > maxX) {
            int tmp = minX;
            minX = maxX;
            maxX = tmp;
        }
        if (minZ > maxZ) {
            int tmp = minZ;
            minZ = maxZ;
            maxZ = tmp;
        }
    }

    public static TerritoryBox ofCorners(UUID id, String world, int x1, int z1, int x2, int z2) {
        return new TerritoryBox(id, world, Math.min(x1, x2), Math.min(z1, z2), Math.max(x1, x2), Math.max(z1, z2));
    }

    public static TerritoryBox fromChunk(UUID id, ChunkPos chunk) {
        int bx = chunk.x() << 4;
        int bz = chunk.z() << 4;
        return new TerritoryBox(id, chunk.world(), bx, bz, bx + 15, bz + 15);
    }

    public int width() { return maxX - minX + 1; }
    public int depth() { return maxZ - minZ + 1; }
    public long area() { return (long) width() * (long) depth(); }

    public String shortId() { return id.toString().substring(0, 8); }

    public boolean contains(String targetWorld, int x, int z) {
        return world.equals(targetWorld) && x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public boolean overlaps(TerritoryBox other) {
        if (!world.equals(other.world)) return false;
        return minX <= other.maxX && maxX >= other.minX && minZ <= other.maxZ && maxZ >= other.minZ;
    }

    public boolean touchesEdge(TerritoryBox other) {
        if (!world.equals(other.world) || overlaps(other)) return false;
        boolean xOverlap = minX <= other.maxX && maxX >= other.minX;
        boolean zOverlap = minZ <= other.maxZ && maxZ >= other.minZ;
        boolean xAdjacent = maxX + 1 == other.minX || other.maxX + 1 == minX;
        boolean zAdjacent = maxZ + 1 == other.minZ || other.maxZ + 1 == minZ;
        return (xAdjacent && zOverlap) || (zAdjacent && xOverlap);
    }

    public double distanceSquaredTo(double x, double z) {
        double clampedX = Math.max(minX, Math.min(x, maxX + 1.0));
        double clampedZ = Math.max(minZ, Math.min(z, maxZ + 1.0));
        double dx = x - clampedX;
        double dz = z - clampedZ;
        return dx * dx + dz * dz;
    }

    public List<ChunkPos> touchedChunks() {
        int cMinX = minX >> 4;
        int cMaxX = maxX >> 4;
        int cMinZ = minZ >> 4;
        int cMaxZ = maxZ >> 4;
        List<ChunkPos> result = new ArrayList<>((cMaxX - cMinX + 1) * (cMaxZ - cMinZ + 1));
        for (int cx = cMinX; cx <= cMaxX; cx++) {
            for (int cz = cMinZ; cz <= cMaxZ; cz++) {
                result.add(new ChunkPos(world, cx, cz));
            }
        }
        return result;
    }
}
