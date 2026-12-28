package dev.nemeton.service;

import org.junit.jupiter.api.Test;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LobbyBlueprintTest {

    @Test
    void generatesArchitecturallySoundSanctuaryOnSuperflatGrid() throws IOException {
        Map<Long, String> grid = LobbyBlueprint.generate();
        assertTrue(grid.size() > 30_000, "Expected rich architectural build, got " + grid.size() + " blocks");

        // 1. Central Beacon & clear sky beam
        assertEquals("minecraft:beacon", grid.get(LobbyBlueprint.pack(0, 0, 0)));
        for (int y = 1; y <= LobbyBlueprint.MAX_BUILD_Y + 4; y++) {
            String block = grid.getOrDefault(LobbyBlueprint.pack(0, y, 0), "minecraft:air");
            assertTrue(block.equals("minecraft:air") || block.endsWith("_stained_glass"),
                    "Beacon beam blocked at y=" + y + " by " + block);
        }

        // 2. Every NPC stands on solid porch floor with a completely unobstructed 3x4x3 headroom volume
        for (LobbyBlueprint.NpcSpot npc : LobbyBlueprint.NPC_SPOTS) {
            String floor = grid.getOrDefault(LobbyBlueprint.pack(npc.dx(), 0, npc.dz()), "minecraft:air");
            assertNotEquals("minecraft:air", floor, "NPC " + npc.role() + " has no floor");
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 1; dy <= 4; dy++) {
                        String above = grid.getOrDefault(
                                LobbyBlueprint.pack(npc.dx() + dx, dy, npc.dz() + dz), "minecraft:air");
                        assertEquals("minecraft:air", above,
                                "NPC " + npc.role() + " obstructed at (" + (npc.dx() + dx) + "," + dy + "," + (npc.dz() + dz) + ") by " + above);
                    }
                }
            }
        }

        // 3. Arrival spawn plaza (0, 1, +16) is paved and clear
        assertNotEquals("minecraft:air", grid.getOrDefault(LobbyBlueprint.pack(LobbyBlueprint.SPAWN_DX, 0, LobbyBlueprint.SPAWN_DZ), "minecraft:air"));
        for (int dy = 1; dy <= 5; dy++) {
            assertEquals("minecraft:air",
                    grid.getOrDefault(LobbyBlueprint.pack(LobbyBlueprint.SPAWN_DX, dy, LobbyBlueprint.SPAWN_DZ), "minecraft:air"),
                    "Spawn obstructed at dy=" + dy);
        }

        // 4. All 4 cardinal gateway roadways are completely walk-through (width 5, height 5)
        for (LobbyBlueprint.Facing dir : LobbyBlueprint.Facing.values()) {
            int gx = dir.fx * LobbyBlueprint.WALL_APOTHEM;
            int gz = dir.fz * LobbyBlueprint.WALL_APOTHEM;
            for (int d = -2; d <= 2; d++) {
                for (int l = -2; l <= 2; l++) {
                    int x = gx + dir.fx * d + dir.rx() * l;
                    int z = gz + dir.fz * d + dir.rz() * l;
                    for (int y = 1; y <= 5; y++) {
                        String b = grid.getOrDefault(LobbyBlueprint.pack(x, y, z), "minecraft:air");
                        assertEquals("minecraft:air", b,
                                "Gateway " + dir + " blocked at (" + x + "," + y + "," + z + ") by " + b);
                    }
                }
            }
        }

        // 5. All placed blockstate strings are well-formed minecraft:* identifiers
        for (String spec : grid.values()) {
            assertTrue(spec.startsWith("minecraft:"), "Invalid blockspec: " + spec);
            assertFalse(spec.isBlank() || spec.contains(" "), "Malformed blockspec: " + spec);
        }

        // Optional superflat voxel export for 3D visual inspection when -Dnemeton.dumpVoxels=<path> is passed
        String dumpPath = System.getProperty("nemeton.dumpVoxels");
        if (dumpPath != null && !dumpPath.isBlank()) {
            Path out = Path.of(dumpPath);
            Files.createDirectories(out.getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(out)) {
                for (Map.Entry<Long, String> entry : grid.entrySet()) {
                    long k = entry.getKey();
                    int x = LobbyBlueprint.unpackX(k);
                    int y = LobbyBlueprint.unpackY(k);
                    int z = LobbyBlueprint.unpackZ(k);
                    String b = entry.getValue();
                    if (b.equals("minecraft:air") || y < 0) continue;
                    writer.write(x + "," + y + "," + z + "," + b);
                    writer.newLine();
                }
            }
        }
    }
}
