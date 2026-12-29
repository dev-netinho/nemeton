package dev.nemeton.service;

import java.util.*;

/**
 * Pure-Java architectural voxel blueprint for the Nemeton Sanctuary.
 *
 * <p>Coordinates are relative to the sanctuary center {@code (0, 0, 0)} where {@code dy = 0}
 * is the finished ground surface ({@code baseY}) and {@code dy = 1} is player foot level.
 * South is {@code +Z} (grand arrival side, spawn looking North {@code -Z} into the Crystal Heart).</p>
 */
public final class LobbyBlueprint {
    public static final int WALL_APOTHEM = 38;
    public static final int WALL_DIAG_SUM = 55;
    public static final int CLEAR_RADIUS = 48;
    public static final int MAX_BUILD_Y = 74;
    public static final int SPAWN_DX = 0;
    public static final int SPAWN_DY = 1;
    public static final int SPAWN_DZ = 16;
    public static final float SPAWN_YAW = 180.0f;

    public record Placement(int dx, int dy, int dz, String blockData) { }

    public record NpcSpot(
            String role,
            String skinName,
            String displayName,
            int dx,
            int dy,
            int dz,
            float yaw,
            String commandLine,
            String subtitle,
            String accentColor
    ) { }

    public record LabelSpot(
            String id,
            int dx,
            double dy,
            int dz,
            float scale
    ) { }

    public record CottageSpec(
            String id,
            int cx,
            int cz,
            Facing front,
            String accentWool,
            String accentBanner,
            String roofMain,
            String roofTrim,
            String wallFill,
            String workstation,
            String secondaryBlock,
            boolean arcaneRoof
    ) { }

    public enum Facing {
        NORTH(0, -1, "north", "south", "east", "west", 180f),
        SOUTH(0, 1, "south", "north", "west", "east", 0f),
        EAST(1, 0, "east", "west", "south", "north", -90f),
        WEST(-1, 0, "west", "east", "north", "south", 90f);

        public final int fx, fz;
        public final String name, opposite, right, left;
        public final float yaw;

        Facing(int fx, int fz, String name, String opposite, String right, String left, float yaw) {
            this.fx = fx;
            this.fz = fz;
            this.name = name;
            this.opposite = opposite;
            this.right = right;
            this.left = left;
            this.yaw = yaw;
        }

        /** Right-hand lateral unit vector when looking in this facing direction. */
        public int rx() { return -fz; }
        public int rz() { return fx; }
    }

    public static final List<NpcSpot> NPC_SPOTS = List.of(
            new NpcSpot("guide", "Eira", "§aEira • Guia", -13, 1, 21, -90f,
                    "/guia  /kit  /coroa", "primeiros passos e ranking", "green"),
            new NpcSpot("trade", "Mara", "§6Mara • Mercado", 13, 1, 21, 90f,
                    "/mercado  /troca", "esmeraldas e diamantes", "gold"),
            new NpcSpot("clans", "amenic", "§cBorin • Clãs", -20, 1, 10, -90f,
                    "/clan  /cerco  /coroa", "guerra, troféus e ranking", "red"),
            new NpcSpot("wilds", "Tarin", "§bTarin • Exploração", 20, 1, 10, 90f,
                    "/santuario  /lapide  /mochila", "base segura e supply drops", "aqua"),
            new NpcSpot("mods", "Nara", "§dNara • Nemeton+", 18, 1, -16, 0f,
                    "/mods  /mods itens", "receitas 3×3, bosses e rituais", "light_purple")
    );

    public static final List<CottageSpec> COTTAGES = List.of(
            new CottageSpec("guide", -18, 21, Facing.EAST,
                    "minecraft:lime_wool", "minecraft:lime_wall_banner",
                    "minecraft:spruce", "minecraft:dark_oak", "minecraft:white_terracotta",
                    "minecraft:cartography_table", "minecraft:bookshelf", false),
            new CottageSpec("trade", 18, 21, Facing.WEST,
                    "minecraft:yellow_wool", "minecraft:yellow_wall_banner",
                    "minecraft:spruce", "minecraft:dark_oak", "minecraft:calcite",
                    "minecraft:barrel", "minecraft:crafting_table", false),
            new CottageSpec("clans", -25, 10, Facing.EAST,
                    "minecraft:red_wool", "minecraft:red_wall_banner",
                    "minecraft:deepslate_tile", "minecraft:dark_oak", "minecraft:cobblestone",
                    "minecraft:smithing_table", "minecraft:anvil", false),
            new CottageSpec("wilds", 25, 10, Facing.WEST,
                    "minecraft:light_blue_wool", "minecraft:light_blue_wall_banner",
                    "minecraft:spruce", "minecraft:dark_oak", "minecraft:stripped_oak_log[axis=y]",
                    "minecraft:fletching_table", "minecraft:barrel", false),
            new CottageSpec("mods", 18, -21, Facing.SOUTH,
                    "minecraft:purple_wool", "minecraft:purple_wall_banner",
                    "minecraft:deepslate_tile", "minecraft:dark_oak", "minecraft:calcite",
                    "minecraft:enchanting_table", "minecraft:brewing_stand", true)
    );

    public static final List<LabelSpot> EXIT_LABELS = List.of(
            new LabelSpot("label:exit:norte", 0, 5.2, -33, 2.2f),
            new LabelSpot("label:exit:sul", 0, 5.2, 33, 2.2f),
            new LabelSpot("label:exit:oeste", -33, 5.2, 0, 2.2f),
            new LabelSpot("label:exit:leste", 33, 5.2, 0, 2.2f)
    );

    private final Map<Long, String> blocks = new LinkedHashMap<>();

    private LobbyBlueprint() { }

    /** Generates the complete sanctuary block map in deterministic build order. */
    public static Map<Long, String> generate() {
        LobbyBlueprint bp = new LobbyBlueprint();
        bp.buildFoundationAndPlaza();
        bp.buildPerimeterWallAndGateways();
        bp.buildGazebo(-18, -21);
        for (CottageSpec cottage : COTTAGES) {
            bp.buildCottage(cottage);
        }
        bp.buildSacredTreeAndCrystalHeart();
        bp.buildStreetLampsAndGardens();
        bp.enforceClearZones();
        return Collections.unmodifiableMap(bp.blocks);
    }

    public static List<Placement> generatePlacements() {
        Map<Long, String> map = generate();
        List<Placement> list = new ArrayList<>(map.size());
        for (Map.Entry<Long, String> entry : map.entrySet()) {
            long key = entry.getKey();
            list.add(new Placement(unpackX(key), unpackY(key), unpackZ(key), entry.getValue()));
        }
        return list;
    }

    public static long pack(int x, int y, int z) {
        return (((long) (x + 512) & 0x3FFL) << 20)
                | (((long) (y + 128) & 0x3FFL) << 10)
                | ((long) (z + 512) & 0x3FFL);
    }

    public static int unpackX(long key) { return (int) ((key >> 20) & 0x3FFL) - 512; }
    public static int unpackY(long key) { return (int) ((key >> 10) & 0x3FFL) - 128; }
    public static int unpackZ(long key) { return (int) (key & 0x3FFL) - 512; }

    public static boolean insideOctagon(int x, int z, int apothem, int diagSum) {
        return Math.abs(x) <= apothem && Math.abs(z) <= apothem && (Math.abs(x) + Math.abs(z)) <= diagSum;
    }

    private void set(int x, int y, int z, String data) {
        blocks.put(pack(x, y, z), data);
    }

    private void setIfEmpty(int x, int y, int z, String data) {
        String cur = blocks.get(pack(x, y, z));
        if (cur == null || cur.equals("minecraft:air")) {
            blocks.put(pack(x, y, z), data);
        }
    }

    private String get(int x, int y, int z) {
        return blocks.getOrDefault(pack(x, y, z), "minecraft:air");
    }

    private static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 2147483647;
        h = (h ^ (h >> 13)) * 1274126177;
        return h ^ (h >> 16);
    }

    private static int mod(int x, int y, int z, int m) {
        return Math.floorMod(hash(x, y, z), m);
    }

    private static double noise3D(double x, double y, double z) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
        double xf = x - xi, yf = y - yi, zf = z - zi;
        double u = xf * xf * (3 - 2 * xf);
        double v = yf * yf * (3 - 2 * yf);
        double w = zf * zf * (3 - 2 * zf);
        double c000 = corner(xi, yi, zi), c100 = corner(xi + 1, yi, zi);
        double c010 = corner(xi, yi + 1, zi), c110 = corner(xi + 1, yi + 1, zi);
        double c001 = corner(xi, yi, zi + 1), c101 = corner(xi + 1, yi, zi + 1);
        double c011 = corner(xi, yi + 1, zi + 1), c111 = corner(xi + 1, yi + 1, zi + 1);
        double x00 = lerp(c000, c100, u), x10 = lerp(c010, c110, u);
        double x01 = lerp(c001, c101, u), x11 = lerp(c011, c111, u);
        return lerp(lerp(x00, x10, v), lerp(x01, x11, v), w);
    }

    private static double corner(int x, int y, int z) {
        return (mod(x, y, z, 1024) / 1024.0) * 2.0 - 1.0;
    }

    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    private String stoneMix(int x, int y, int z, boolean mossy) {
        int r = mod(x, y, z, 12);
        if (mossy && r <= 2) return "minecraft:mossy_stone_bricks";
        if (r == 3 || r == 4) return "minecraft:cracked_stone_bricks";
        if (r == 5) return "minecraft:cobblestone";
        return "minecraft:stone_bricks";
    }

    private String cobbleRoad(int x, int z) {
        int r = mod(x, 0, z, 16);
        if (r <= 4) return "minecraft:stone_bricks";
        if (r <= 7) return "minecraft:cracked_stone_bricks";
        if (r <= 9) return "minecraft:mossy_stone_bricks";
        if (r <= 11) return "minecraft:cobblestone";
        if (r <= 13) return "minecraft:andesite";
        return "minecraft:gravel";
    }

    private String meadowSurface(int x, int z) {
        int r = mod(x, 0, z, 18);
        if (r <= 2) return "minecraft:moss_block";
        if (r == 3) return "minecraft:rooted_dirt";
        return "minecraft:grass_block";
    }

    // -------------------------------------------------------------------------
    // 1. Foundation, Radial Courtyard, Amphitheater Dais & 4 Grand Avenues
    // -------------------------------------------------------------------------
    private void buildFoundationAndPlaza() {
        for (int x = -WALL_APOTHEM - 5; x <= WALL_APOTHEM + 5; x++) {
            for (int z = -WALL_APOTHEM - 5; z <= WALL_APOTHEM + 5; z++) {
                boolean inside = insideOctagon(x, z, WALL_APOTHEM + 2, WALL_DIAG_SUM + 3);
                if (!inside && Math.hypot(x, z) > CLEAR_RADIUS - 3) continue;

                double dist = Math.hypot(x, z);
                // Solid foundation under the sanctuary
                set(x, -1, z, "minecraft:dirt");
                set(x, -2, z, "minecraft:stone");

                boolean onNS = Math.abs(x) <= 3 && Math.abs(z) <= WALL_APOTHEM + 4;
                boolean onEW = Math.abs(z) <= 3 && Math.abs(x) <= WALL_APOTHEM + 4;
                boolean curbNS = Math.abs(x) == 4 && Math.abs(z) <= WALL_APOTHEM + 2 && dist > 13.5;
                boolean curbEW = Math.abs(z) == 4 && Math.abs(x) <= WALL_APOTHEM + 2 && dist > 13.5;
                boolean ringWalk = dist >= 13.2 && dist <= 17.5 && insideOctagon(x, z, WALL_APOTHEM - 1, WALL_DIAG_SUM - 1);

                // Courtyard linking alleys to cottages
                boolean swAlley = (x >= -14 && x <= -4 && z >= 19 && z <= 23)
                        || (x >= -21 && x <= -4 && z >= 8 && z <= 12);
                boolean seAlley = (x >= 4 && x <= 14 && z >= 19 && z <= 23)
                        || (x >= 4 && x <= 21 && z >= 8 && z <= 12);
                boolean nwAlley = (x >= -20 && x <= -16 && z >= -18 && z <= -4)
                        || (x >= -15 && x <= -4 && z >= -23 && z <= -19);
                boolean neAlley = (x >= 16 && x <= 20 && z >= -18 && z <= -4)
                        || (x >= 4 && x <= 15 && z >= -23 && z <= -19);

                if (dist <= 6.2) {
                    // Inner recessed Crystal Heart Amphitheater dais
                    if (dist <= 2.4) {
                        set(x, 0, z, "minecraft:polished_deepslate");
                    } else if (dist <= 4.3) {
                        boolean glow = (Math.abs(x) == 3 && z == 0) || (Math.abs(z) == 3 && x == 0)
                                || (Math.abs(x) == 2 && Math.abs(z) == 2);
                        if (glow) {
                            set(x, -1, z, "minecraft:sea_lantern");
                            set(x, 0, z, "minecraft:cyan_stained_glass");
                        } else {
                            set(x, 0, z, mod(x, 0, z, 3) == 0 ? "minecraft:amethyst_block" : "minecraft:deepslate_tiles");
                        }
                    } else {
                        set(x, 0, z, mod(x, 0, z, 4) == 0 ? "minecraft:cracked_deepslate_tiles" : "minecraft:deepslate_tiles");
                    }
                } else if (dist <= 7.4) {
                    // Ceremonial stepped stone ring around the Crystal Sanctum
                    set(x, 0, z, "minecraft:polished_deepslate");
                    if (z >= 4 || Math.abs(x) <= 2 || Math.abs(z) <= 2) {
                        set(x, 1, z, "minecraft:air");
                    } else {
                        set(x, 1, z, "minecraft:polished_deepslate_slab[type=bottom]");
                    }
                } else if (dist <= 13.5) {
                    // Grand central ceremonial stone plaza
                    boolean ringAccent = Math.abs(dist - 10.5) < 0.65 || Math.abs(dist - 13.0) < 0.6;
                    if (ringAccent) {
                        set(x, 0, z, "minecraft:polished_deepslate");
                    } else if (((Math.abs(x) == 7 && Math.abs(z) == 7) || (Math.abs(x) == 9 && z == 0) || (x == 0 && Math.abs(z) == 9))) {
                        set(x, -1, z, "minecraft:sea_lantern");
                        set(x, 0, z, "minecraft:purple_stained_glass");
                    } else {
                        set(x, 0, z, cobbleRoad(x, z));
                    }
                } else if (onNS || onEW) {
                    // Cardinal avenues with inlaid central runner
                    boolean centerLine = (onNS && x == 0) || (onEW && z == 0);
                    boolean hiddenLight = (onNS && x == 0 && Math.floorMod(z, 6) == 0)
                            || (onEW && z == 0 && Math.floorMod(x, 6) == 0);
                    if (hiddenLight) {
                        set(x, -1, z, "minecraft:sea_lantern");
                        set(x, 0, z, "minecraft:gray_stained_glass");
                    } else if (centerLine) {
                        set(x, 0, z, "minecraft:polished_deepslate");
                    } else {
                        set(x, 0, z, cobbleRoad(x, z));
                    }
                } else if (curbNS || curbEW) {
                    set(x, 0, z, mod(x, 0, z, 3) == 0 ? "minecraft:mossy_stone_bricks" : "minecraft:polished_deepslate");
                } else if (ringWalk || swAlley || seAlley || nwAlley || neAlley) {
                    set(x, 0, z, cobbleRoad(x, z));
                } else {
                    set(x, 0, z, meadowSurface(x, z));
                }
            }
        }

        // Hidden 4-tier Beacon Pyramid directly under (0, 0, 0)
        String[] layers = {
                "minecraft:iron_block", "minecraft:gold_block",
                "minecraft:emerald_block", "minecraft:diamond_block"
        };
        for (int layer = 0; layer < 4; layer++) {
            int half = 4 - layer;
            int y = -4 + layer;
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    set(dx, y, dz, layers[layer]);
                }
            }
        }
        set(0, 0, 0, "minecraft:beacon");
    }

    // -------------------------------------------------------------------------
    // 2. Octagonal Crenellated Sanctuary Wall & 4 Grand Twin-Tower Gateways
    // -------------------------------------------------------------------------
    private void buildPerimeterWallAndGateways() {
        for (int x = -WALL_APOTHEM - 1; x <= WALL_APOTHEM + 1; x++) {
            for (int z = -WALL_APOTHEM - 1; z <= WALL_APOTHEM + 1; z++) {
                boolean outer = insideOctagon(x, z, WALL_APOTHEM, WALL_DIAG_SUM);
                boolean inner = insideOctagon(x, z, WALL_APOTHEM - 3, WALL_DIAG_SUM - 4);
                if (!outer || inner) continue;

                // Leave wide opening for the 4 cardinal gateways (handled by buildGateway)
                if ((Math.abs(x) <= 9 && Math.abs(z) >= WALL_APOTHEM - 3)
                        || (Math.abs(z) <= 9 && Math.abs(x) >= WALL_APOTHEM - 3)) {
                    continue;
                }

                boolean outerEdge = !insideOctagon(x, z, WALL_APOTHEM - 1, WALL_DIAG_SUM - 1);
                boolean innerEdge = !insideOctagon(x, z, WALL_APOTHEM - 2, WALL_DIAG_SUM - 3) && !outerEdge;
                int distAlong = Math.abs(x) + Math.abs(z);

                // Base wall body (height 3, parapet 4, merlons 5)
                set(x, 0, z, "minecraft:stone_bricks");
                for (int y = 1; y <= 3; y++) {
                    set(x, y, z, y == 1 ? "minecraft:deepslate_bricks" : stoneMix(x, y, z, true));
                }

                if (outerEdge) {
                    set(x, 4, z, stoneMix(x, 4, z, true));
                    boolean merlon = Math.floorMod(x + z, 2) == 0;
                    if (merlon) {
                        set(x, 5, z, "minecraft:stone_bricks");
                        set(x, 6, z, "minecraft:stone_brick_slab[type=bottom]");
                    }
                    // Warm lantern pillar every ~10 blocks along the wall
                    boolean cornerPier = (Math.abs(x) == WALL_APOTHEM && Math.abs(z) == WALL_DIAG_SUM - WALL_APOTHEM)
                            || (Math.abs(z) == WALL_APOTHEM && Math.abs(x) == WALL_DIAG_SUM - WALL_APOTHEM);
                    if (cornerPier || (Math.floorMod(x, 10) == 0 && Math.abs(z) == WALL_APOTHEM)
                            || (Math.floorMod(z, 10) == 0 && Math.abs(x) == WALL_APOTHEM)) {
                        set(x, 5, z, "minecraft:chiseled_stone_bricks");
                        set(x, 6, z, "minecraft:stone_brick_wall");
                        set(x, 7, z, "minecraft:lantern[hanging=false]");
                    }
                } else if (innerEdge) {
                    set(x, 4, z, "minecraft:stone_brick_slab[type=bottom]");
                } else {
                    set(x, 4, z, "minecraft:stone_bricks");
                    if (mod(x, 4, z, 9) == 0 && distAlong % 3 == 0) {
                        set(x, 5, z, "minecraft:azalea_leaves[persistent=true]");
                    }
                }
            }
        }

        // 8 Corner Bastion Pillars at the octagon vertices for crisp fortress punctuation
        int c = WALL_DIAG_SUM - WALL_APOTHEM; // 17
        int[][] corners = {
                {WALL_APOTHEM - 1, c}, {WALL_APOTHEM - 1, -c},
                {-WALL_APOTHEM + 1, c}, {-WALL_APOTHEM + 1, -c},
                {c, WALL_APOTHEM - 1}, {-c, WALL_APOTHEM - 1},
                {c, -WALL_APOTHEM + 1}, {-c, -WALL_APOTHEM + 1}
        };
        for (int[] pt : corners) {
            buildCornerWatchPier(pt[0], pt[1]);
        }

        // 4 Grand Twin-Tower Cardinal Gateways
        buildGateway(Facing.NORTH);
        buildGateway(Facing.SOUTH);
        buildGateway(Facing.EAST);
        buildGateway(Facing.WEST);
    }

    private void buildCornerWatchPier(int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
                for (int y = 1; y <= 6; y++) {
                    set(cx + dx, y, cz + dz, y <= 2 ? "minecraft:deepslate_bricks" : stoneMix(cx + dx, y, cz + dz, true));
                }
                if (corner) {
                    set(cx + dx, 7, cz + dz, "minecraft:stone_bricks");
                    set(cx + dx, 8, cz + dz, "minecraft:stone_brick_slab[type=bottom]");
                } else if (dx == 0 && dz == 0) {
                    set(cx, 7, cz, "minecraft:chiseled_stone_bricks");
                    set(cx, 8, cz, "minecraft:lantern[hanging=false]");
                } else {
                    set(cx + dx, 7, cz + dz, "minecraft:stone_brick_wall");
                }
            }
        }
    }

    private void buildGateway(Facing dir) {
        int gx = dir.fx * WALL_APOTHEM;
        int gz = dir.fz * WALL_APOTHEM;
        int rx = dir.rx(), rz = dir.rz();

        // Clear road corridor through the gateway first
        for (int d = -4; d <= 4; d++) {
            for (int l = -3; l <= 3; l++) {
                int x = gx + dir.fx * d + rx * l;
                int z = gz + dir.fz * d + rz * l;
                for (int y = 1; y <= 14; y++) {
                    set(x, y, z, "minecraft:air");
                }
            }
        }

        // Twin flanking 5x5 Bastion Towers at lateral = -6 and +6
        for (int side : new int[]{-6, 6}) {
            int tx = gx + rx * side;
            int tz = gz + rz * side;
            buildGateTower(tx, tz, dir);
        }

        // Central Stone Archway & Overhead Rampart Bridge (lateral = -3..+3, depth = -2..+2)
        for (int d = -2; d <= 2; d++) {
            for (int l = -3; l <= 3; l++) {
                int x = gx + dir.fx * d + rx * l;
                int z = gz + dir.fz * d + rz * l;
                int al = Math.abs(l);
                boolean faceEdge = Math.abs(d) == 2;

                // Side arch piers (l = ±3)
                if (al == 3) {
                    for (int y = 1; y <= 7; y++) {
                        set(x, y, z, y == 1 ? "minecraft:deepslate_bricks" : stoneMix(x, y, z, true));
                    }
                }
                // Stepped Gothic stone arch voussoirs
                if (al == 2) {
                    set(x, 6, z, "minecraft:stone_brick_stairs[facing=" + (l < 0 ? dir.left : dir.right) + ",half=top]");
                    set(x, 7, z, stoneMix(x, 7, z, false));
                }
                if (al == 1) {
                    set(x, 7, z, "minecraft:stone_brick_stairs[facing=" + (l < 0 ? dir.left : dir.right) + ",half=top]");
                }
                // Overhead timber & stone bridge deck (y = 8..9)
                set(x, 8, z, faceEdge ? "minecraft:deepslate_bricks" : "minecraft:dark_oak_planks");
                set(x, 9, z, faceEdge ? stoneMix(x, 9, z, true) : "minecraft:stone_bricks");
                // Bridge battlements on front & back edges (y = 10..11)
                if (faceEdge) {
                    if (al == 0 || al == 2) {
                        set(x, 10, z, "minecraft:stone_bricks");
                        set(x, 11, z, al == 0 ? "minecraft:lantern[hanging=false]" : "minecraft:stone_brick_slab[type=bottom]");
                    } else {
                        set(x, 10, z, "minecraft:stone_brick_wall");
                    }
                }
            }
        }

        // Portcullis iron bars teeth & central hanging lantern inside the arch
        for (int l = -2; l <= 2; l++) {
            int x = gx + rx * l;
            int z = gz + rz * l;
            if (Math.abs(l) <= 1) {
                set(x, 7, z, "minecraft:iron_bars");
            }
        }
        set(gx, 7, gz, "minecraft:iron_chain[axis=y]");
        set(gx, 6, gz, "minecraft:lantern[hanging=true]");

        // Warm wall lanterns flanking outer & inner gateway piers
        for (int side : new int[]{-3, 3}) {
            for (int d : new int[]{-3, 3}) {
                int lx = gx + dir.fx * d + rx * side;
                int lz = gz + dir.fz * d + rz * side;
                set(lx, 4, lz, "minecraft:dark_oak_fence");
                set(lx, 5, lz, "minecraft:lantern[hanging=false]");
            }
        }
    }

    private void buildGateTower(int cx, int cz, Facing dir) {
        // Tower plinth & core shaft (5x5, y = 1..11)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx, z = cz + dz;
                int adx = Math.abs(dx), adz = Math.abs(dz);
                boolean edge = adx == 2 || adz == 2;
                boolean corner = adx == 2 && adz == 2;

                set(x, 0, z, "minecraft:deepslate_bricks");
                for (int y = 1; y <= 11; y++) {
                    if (!edge) {
                        // Warm lit interior behind arrow-slit windows
                        if (y == 6 && dx == 0 && dz == 0) {
                            set(x, y, z, "minecraft:shroomlight");
                        } else if (y == 10) {
                            set(x, y, z, "minecraft:stone_bricks");
                        } else {
                            set(x, y, z, "minecraft:air");
                        }
                        continue;
                    }
                    // Base flared deepslate plinth
                    if (y <= 2) {
                        set(x, y, z, "minecraft:deepslate_bricks");
                    } else if (corner) {
                        set(x, y, z, y % 3 == 0 ? "minecraft:deepslate_bricks" : "minecraft:stone_bricks");
                    } else if (y >= 5 && y <= 8 && (dx == 0 || dz == 0)) {
                        // Recessed warm arrow-slit window
                        set(x, y, z, (y == 6 || y == 7) ? "minecraft:iron_bars" : "minecraft:deepslate_brick_wall");
                    } else if (y == 10) {
                        set(x, y, z, "minecraft:deepslate_bricks");
                    } else {
                        set(x, y, z, stoneMix(x, y, z, y <= 4));
                    }
                }
            }
        }

        // Cantilevered corbel crown (7x7 perimeter ring at y = 11..13) with glowing corner lanterns
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int adx = Math.abs(dx), adz = Math.abs(dz);
                if (adx < 3 && adz < 3) continue;
                int x = cx + dx, z = cz + dz;
                boolean corner = adx == 3 && adz == 3;
                if (corner) {
                    set(x, 11, z, "minecraft:deepslate_bricks");
                    set(x, 12, z, "minecraft:stone_bricks");
                    set(x, 13, z, "minecraft:chiseled_stone_bricks");
                    set(x, 14, z, "minecraft:lantern[hanging=false]");
                } else if (dx == 0 || dz == 0) {
                    String stairFace = dx == -3 ? "east" : dx == 3 ? "west" : dz == -3 ? "south" : "north";
                    set(x, 11, z, "minecraft:stone_brick_stairs[facing=" + stairFace + ",half=top]");
                    set(x, 12, z, "minecraft:stone_bricks");
                    set(x, 13, z, "minecraft:stone_brick_wall");
                } else {
                    String stairFace = adx == 3 ? (dx < 0 ? "east" : "west") : (dz < 0 ? "south" : "north");
                    set(x, 11, z, "minecraft:stone_brick_stairs[facing=" + stairFace + ",half=top]");
                    set(x, 12, z, "minecraft:stone_bricks");
                    set(x, 13, z, "minecraft:stone_bricks");
                    set(x, 14, z, "minecraft:stone_brick_slab[type=bottom]");
                }
            }
        }
        // Central tower brazier lantern on rooftop
        set(cx, 11, cz, "minecraft:deepslate_bricks");
        set(cx, 12, cz, "minecraft:campfire[lit=true]");
    }

    // -------------------------------------------------------------------------
    // 3. Handcrafted Medieval Timber-Framed Cottages (5 NPCs + Symmetrical Gazebo)
    // -------------------------------------------------------------------------
    private void buildCottage(CottageSpec spec) {
        Facing f = spec.front();
        int fx = f.fx, fz = f.fz;
        int rx = f.rx(), rz = f.rz();

        // Local coordinate transform:
        // l = lateral (-4..+4, width 9)
        // d = forward-depth (-3 = back wall .. +3 = front wall; +4..+5 = covered front porch)
        // First clear entire cottage volume cleanly so ZERO terrain/leaves clip inside
        for (int l = -5; l <= 5; l++) {
            for (int d = -4; d <= 6; d++) {
                int wx = spec.cx() + rx * l + fx * d;
                int wz = spec.cz() + rz * l + fz * d;
                set(wx, -1, wz, "minecraft:dirt");
                if (d >= -3 && d <= 3 && Math.abs(l) <= 4) {
                    set(wx, 0, wz, "minecraft:spruce_planks");
                } else if (d >= 4 && d <= 5 && Math.abs(l) <= 3) {
                    set(wx, 0, wz, cobbleRoad(wx, wz));
                }
                for (int y = 1; y <= 13; y++) {
                    set(wx, y, wz, "minecraft:air");
                }
            }
        }

        // Walls (l = -3..+3, d = -2..+2, height y = 1..5)
        for (int l = -3; l <= 3; l++) {
            for (int d = -2; d <= 2; d++) {
                boolean corner = Math.abs(l) == 3 && Math.abs(d) == 2;
                boolean edge = Math.abs(l) == 3 || Math.abs(d) == 2;
                int wx = spec.cx() + rx * l + fx * d;
                int wz = spec.cz() + rz * l + fz * d;

                if (!edge) {
                    // Cozy ceiling beam & warm hanging chandelier (floor space stays 100% walkable for themed interiors!)
                    if (l == 0 && d == 0) {
                        set(wx, 5, wz, "minecraft:spruce_planks");
                        set(wx, 4, wz, "minecraft:lantern[hanging=true]");
                    } else if (Math.abs(l) == 2 && d == 0) {
                        set(wx, 4, wz, "minecraft:lantern[hanging=true]");
                    }
                    continue;
                }

                for (int y = 1; y <= 5; y++) {
                    // Front doorway opening (d == +2, l == 0, y = 1..2)
                    if (d == 2 && l == 0 && y <= 2) {
                        set(wx, y, wz, "minecraft:air");
                        continue;
                    }
                    // Timber frame pillars at corners & mid-beams
                    if (corner) {
                        set(wx, y, wz, y == 1 ? "minecraft:cobblestone" : "minecraft:dark_oak_log[axis=y]");
                    } else if (y == 1) {
                        // Cobblestone / mossy stone plinth
                        set(wx, y, wz, mod(wx, y, wz, 3) == 0 ? "minecraft:mossy_cobblestone" : "minecraft:cobblestone");
                    } else if (y == 5) {
                        // Horizontal timber top plate
                        String axis = Math.abs(l) == 3 ? (Math.abs(fz) == 1 ? "z" : "x") : (Math.abs(rz) == 1 ? "z" : "x");
                        set(wx, y, wz, "minecraft:dark_oak_log[axis=" + axis + "]");
                    } else if (y == 2 || y == 3) {
                        // Warm amber recessed glowing windows on front, sides, and back
                        boolean frontWin = d == 2 && Math.abs(l) == 2;
                        boolean sideWin = Math.abs(l) == 3 && d == 0;
                        boolean backWin = d == -2 && Math.abs(l) <= 1;
                        if (frontWin || sideWin || backWin) {
                            set(wx, y, wz, spec.arcaneRoof() && y == 3
                                    ? "minecraft:purple_stained_glass_pane"
                                    : "minecraft:orange_stained_glass_pane");
                        } else {
                            set(wx, y, wz, spec.wallFill());
                        }
                    } else {
                        set(wx, y, wz, spec.wallFill());
                    }
                }
            }
        }

        // Gable triangular end walls (l = -3 and +3, tucked cleanly underneath the pitched stairs)
        for (int l : new int[]{-3, 3}) {
            for (int d = -1; d <= 1; d++) {
                int topY = (d == 0) ? 7 : 6;
                for (int y = 6; y <= topY; y++) {
                    int wx = spec.cx() + rx * l + fx * d;
                    int wz = spec.cz() + rz * l + fz * d;
                    if (y == 6 && d == 0) {
                        set(wx, y, wz, spec.arcaneRoof() ? "minecraft:purple_stained_glass_pane" : "minecraft:yellow_stained_glass_pane");
                    } else {
                        set(wx, y, wz, spec.wallFill());
                    }
                }
            }
        }

        // Steep Overhanging A-Frame Pitched Gable Roof (ridge runs laterally along l = -4..+4, slopes along d = -3..+3)
        for (int l = -4; l <= 4; l++) {
            boolean gableEdge = Math.abs(l) == 4;
            String mat = gableEdge ? spec.roofTrim() : spec.roofMain();
            for (int step = 0; step <= 2; step++) {
                int y = 5 + step;
                // Back slope (d = -3 + step)
                int bd = -3 + step;
                int bwx = spec.cx() + rx * l + fx * bd;
                int bwz = spec.cz() + rz * l + fz * bd;
                set(bwx, y, bwz, mat + "_stairs[facing=" + f.name + ",half=bottom]");
                if (gableEdge && step > 0) {
                    set(bwx, y - 1, bwz, mat + "_stairs[facing=" + f.opposite + ",half=top]");
                }
                // Front slope (d = +3 - step)
                int fd = 3 - step;
                int fwx = spec.cx() + rx * l + fx * fd;
                int fwz = spec.cz() + rz * l + fz * fd;
                set(fwx, y, fwz, mat + "_stairs[facing=" + f.opposite + ",half=bottom]");
                if (gableEdge && step > 0) {
                    set(fwx, y - 1, fwz, mat + "_stairs[facing=" + f.name + ",half=top]");
                }
            }
            // Clean continuous ridge cap at d = 0, y = 8 (no protruding prongs!)
            int rwx = spec.cx() + rx * l;
            int rwz = spec.cz() + rz * l;
            set(rwx, 8, rwz, (gableEdge ? spec.roofTrim() : spec.roofMain()) + "_slab[type=bottom]");
            if (gableEdge) {
                set(rwx, 7, rwz, spec.roofTrim() + "_slab[type=top]");
            }
        }

        // Cozy window flower boxes & shutters flanking the side walls (l = ±4, d = 0)
        for (int side : new int[]{-4, 4}) {
            int fxw = spec.cx() + rx * side;
            int fzw = spec.cz() + rz * side;
            set(fxw, 1, fzw, "minecraft:moss_block");
            set(fxw, 2, fzw, side < 0 ? "minecraft:poppy" : "minecraft:cornflower");
        }

        // Stone-brick Chimney with cozy lit campfire smoke on back corner (l = -2, d = -2)
        int chx = spec.cx() + rx * (-2) + fx * (-2);
        int chz = spec.cz() + rz * (-2) + fz * (-2);
        for (int y = 6; y <= 9; y++) {
            set(chx, y, chz, y == 9 ? "minecraft:cobblestone_wall" : "minecraft:stone_bricks");
        }
        set(chx, 10, chz, "minecraft:campfire[lit=true]");

        // Covered Front Porch Awning & Pillars (d = +3..+4, l = -2..+2; NPC stands at d = +5, l = 0 — 100% OPEN AIR!)
        for (int l : new int[]{-2, 2}) {
            int px = spec.cx() + rx * l + fx * 4;
            int pz = spec.cz() + rz * l + fz * 4;
            set(px, 1, pz, "minecraft:cobblestone_wall");
            set(px, 2, pz, "minecraft:spruce_fence");
            set(px, 3, pz, "minecraft:spruce_fence");
        }
        for (int l = -2; l <= 2; l++) {
            int ax1 = spec.cx() + rx * l + fx * 3;
            int az1 = spec.cz() + rz * l + fz * 3;
            int ax2 = spec.cx() + rx * l + fx * 4;
            int az2 = spec.cz() + rz * l + fz * 4;
            if (spec.id().equals("trade")) {
                // Striped market stall awning for Mara
                String stripe = Math.floorMod(l, 2) == 0 ? spec.accentWool() : "minecraft:white_wool";
                set(ax1, 4, az1, stripe);
                set(ax2, 4, az2, "minecraft:spruce_slab[type=bottom]");
            } else {
                set(ax1, 4, az1, "minecraft:spruce_stairs[facing=" + f.opposite + ",half=bottom]");
                set(ax2, 4, az2, "minecraft:spruce_slab[type=bottom]");
            }
        }
        // Hanging porch lantern + accent role banners + workstations on porch flanks
        int lnx = spec.cx() + fx * 4;
        int lnz = spec.cz() + fz * 4;
        set(lnx, 3, lnz, "minecraft:lantern[hanging=true]");

        for (int l : new int[]{-1, 1}) {
            int bx = spec.cx() + rx * l + fx * 3;
            int bz = spec.cz() + rz * l + fz * 3;
            set(bx, 3, bz, spec.accentBanner() + "[facing=" + f.name + "]");
        }
        // Workstations neatly tucked on the porch corners (l = ±3, d = +3) so doorway & NPC spot stay completely clear
        set(spec.cx() + rx * (-3) + fx * 3, 1, spec.cz() + rz * (-3) + fz * 3, spec.workstation());
        set(spec.cx() + rx * 3 + fx * 3, 1, spec.cz() + rz * 3 + fz * 3, spec.secondaryBlock());

        // Arcane amethyst crystal spires next to Nara's workshop
        if (spec.arcaneRoof()) {
            int ax = spec.cx() + rx * 4 + fx * 1;
            int az = spec.cz() + rz * 4 + fz * 1;
            set(ax, 1, az, "minecraft:amethyst_block");
            set(ax, 2, az, "minecraft:budding_amethyst");
            set(ax, 3, az, "minecraft:amethyst_cluster[facing=up]");
        }

        // Handcrafted themed interior inside each cottage (100% walkable through the front doorway)
        buildCottageInterior(spec);
    }

    private void buildCottageInterior(CottageSpec spec) {
        Facing f = spec.front();
        int fx = f.fx, fz = f.fz;
        int rx = f.rx(), rz = f.rz();

        // Helper coordinates: place(l, y, d, block)
        String carpet = switch (spec.id()) {
            case "guide" -> "minecraft:lime_carpet";
            case "trade" -> "minecraft:yellow_carpet";
            case "clans" -> "minecraft:red_carpet";
            case "wilds" -> "minecraft:light_blue_carpet";
            case "mods" -> "minecraft:purple_carpet";
            default -> "minecraft:white_carpet";
        };
        // Woven central rug (l = -1..+1, d = 0..+1, y = 1)
        for (int l = -1; l <= 1; l++) {
            for (int d = 0; d <= 1; d++) {
                int wx = spec.cx() + rx * l + fx * d;
                int wz = spec.cz() + rz * l + fz * d;
                set(wx, 1, wz, (l == 0 && d == 0) ? "minecraft:white_carpet" : carpet);
            }
        }

        switch (spec.id()) {
            case "guide" -> {
                // Eira: Cartographer's library & cozy reading study
                for (int l = -2; l <= 2; l++) {
                    int wx = spec.cx() + rx * l - fx;
                    int wz = spec.cz() + rz * l - fz;
                    set(wx, 1, wz, "minecraft:bookshelf");
                    if (Math.abs(l) == 2) set(wx, 2, wz, "minecraft:bookshelf");
                }
                set(spec.cx() - fx, 2, spec.cz() - fz, "minecraft:lantern[hanging=false]");
                set(spec.cx() + rx * (-2) + fx, 1, spec.cz() + rz * (-2) + fz, "minecraft:cartography_table");
                set(spec.cx() + rx * 2 + fx, 1, spec.cz() + rz * 2 + fz, "minecraft:lectern[facing=" + f.name + "]");
                set(spec.cx() + rx * (-2), 1, spec.cz() + rz * (-2), "minecraft:spruce_stairs[facing=" + f.left + ",half=bottom]");
            }
            case "trade" -> {
                // Mara: Warm timber emporium with barrels, display shelf & counter
                for (int l = -2; l <= 2; l++) {
                    int wx = spec.cx() + rx * l - fx;
                    int wz = spec.cz() + rz * l - fz;
                    set(wx, 1, wz, Math.abs(l) == 1 ? "minecraft:chest[facing=" + f.name + "]" : "minecraft:barrel");
                }
                set(spec.cx() + rx * (-2) - fx, 2, spec.cz() + rz * (-2) - fz, "minecraft:lantern[hanging=false]");
                set(spec.cx() + rx * 2 - fx, 2, spec.cz() + rz * 2 - fz, "minecraft:emerald_block");
                set(spec.cx() + rx * (-2) + fx, 1, spec.cz() + rz * (-2) + fz, "minecraft:crafting_table");
                set(spec.cx() + rx * 2 + fx, 1, spec.cz() + rz * 2 + fz, "minecraft:barrel");
            }
            case "clans" -> {
                // Borin: Blacksmith war hall with glowing forge hearth, anvil & armor corner
                set(spec.cx() + rx * (-2) - fx, 1, spec.cz() + rz * (-2) - fz, "minecraft:blast_furnace[facing=" + f.name + ",lit=true]");
                set(spec.cx() + rx * (-1) - fx, 1, spec.cz() + rz * (-1) - fz, "minecraft:furnace[facing=" + f.name + ",lit=true]");
                set(spec.cx() - fx, 1, spec.cz() - fz, "minecraft:cauldron");
                set(spec.cx() + rx * 1 - fx, 1, spec.cz() + rz * 1 - fz, "minecraft:smithing_table");
                set(spec.cx() + rx * 2 - fx, 1, spec.cz() + rz * 2 - fz, "minecraft:anvil[facing=" + f.name + "]");
                set(spec.cx() + rx * (-2) + fx, 1, spec.cz() + rz * (-2) + fz, "minecraft:grindstone[face=floor,facing=" + f.name + "]");
                set(spec.cx() + rx * 2 + fx, 1, spec.cz() + rz * 2 + fz, "minecraft:barrel");
            }
            case "wilds" -> {
                // Tarin: Scout & expedition lodge with supply crates, smoker & map desk
                set(spec.cx() + rx * (-2) - fx, 1, spec.cz() + rz * (-2) - fz, "minecraft:smoker[facing=" + f.name + ",lit=true]");
                set(spec.cx() + rx * (-1) - fx, 1, spec.cz() + rz * (-1) - fz, "minecraft:barrel");
                set(spec.cx() - fx, 1, spec.cz() - fz, "minecraft:crafting_table");
                set(spec.cx() + rx * 1 - fx, 1, spec.cz() + rz * 1 - fz, "minecraft:chest[facing=" + f.name + "]");
                set(spec.cx() + rx * 2 - fx, 1, spec.cz() + rz * 2 - fz, "minecraft:barrel");
                set(spec.cx() + rx * (-2) + fx, 1, spec.cz() + rz * (-2) + fz, "minecraft:fletching_table");
                set(spec.cx() + rx * 2 + fx, 1, spec.cz() + rz * 2 + fz, "minecraft:cartography_table");
            }
            case "mods" -> {
                // Nara: Arcane alchemy & enchanting sanctum with bookshelves, enchanting table & crystals
                for (int l = -2; l <= 2; l++) {
                    int wx = spec.cx() + rx * l - fx;
                    int wz = spec.cz() + rz * l - fz;
                    set(wx, 1, wz, "minecraft:bookshelf");
                    set(wx, 2, wz, (l == 0) ? "minecraft:amethyst_cluster[facing=up]" : "minecraft:bookshelf");
                }
                set(spec.cx(), 1, spec.cz(), "minecraft:enchanting_table");
                set(spec.cx() + rx * (-2) + fx, 1, spec.cz() + rz * (-2) + fz, "minecraft:brewing_stand");
                set(spec.cx() + rx * 2 + fx, 1, spec.cz() + rz * 2 + fz, "minecraft:budding_amethyst");
                set(spec.cx() + rx * 2 + fx, 2, spec.cz() + rz * 2 + fz, "minecraft:amethyst_cluster[facing=up]");
            }
            default -> { }
        }
    }

    /** Cozy medieval wishing well & campfire gazebo mirroring Nara in the NW quadrant. */
    private void buildGazebo(int cx, int cz) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (Math.hypot(dx, dz) > 4.4) continue;
                set(cx + dx, -1, cz + dz, "minecraft:dirt");
                set(cx + dx, 0, cz + dz, cobbleRoad(cx + dx, cz + dz));
                for (int y = 1; y <= 10; y++) set(cx + dx, y, cz + dz, "minecraft:air");
            }
        }
        // Central stone well filled with water
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    set(cx, 0, cz, "minecraft:sea_lantern");
                    set(cx, 1, cz, "minecraft:water");
                } else {
                    set(cx + dx, 1, cz + dz, "minecraft:mossy_stone_bricks");
                }
            }
        }
        // 4 corner timber pillars + overhanging pitched pavilion roof
        for (int sx : new int[]{-2, 2}) {
            for (int sz : new int[]{-2, 2}) {
                set(cx + sx, 1, cz + sz, "minecraft:stone_brick_wall");
                set(cx + sx, 2, cz + sz, "minecraft:spruce_fence");
                set(cx + sx, 3, cz + sz, "minecraft:spruce_fence");
                set(cx + sx, 4, cz + sz, "minecraft:dark_oak_log[axis=y]");
            }
        }
        // Public community utilities neatly arranged around the Wishing Well Gazebo
        set(cx + 3, 1, cz, "minecraft:ender_chest[facing=east]");
        set(cx, 1, cz + 3, "minecraft:crafting_table");
        set(cx - 3, 1, cz, "minecraft:grindstone[face=floor,facing=west]");
        set(cx, 1, cz - 3, "minecraft:anvil[facing=north]");
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                if (ring == 3) set(cx + dx, 4, cz + dz, "minecraft:spruce_slab[type=bottom]");
                else if (ring == 2) set(cx + dx, 5, cz + dz, "minecraft:dark_oak_slab[type=bottom]");
                else if (ring == 1) set(cx + dx, 5, cz + dz, "minecraft:spruce_planks");
                else {
                    set(cx, 6, cz, "minecraft:dark_oak_slab[type=bottom]");
                    set(cx, 4, cz, "minecraft:iron_chain[axis=y]");
                    set(cx, 3, cz, "minecraft:lantern[hanging=true]");
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. Monumental Gnarled Sacred Tree, Crystal Heart Grotto & Hanging Lanterns
    // -------------------------------------------------------------------------
    private void buildSacredTreeAndCrystalHeart() {
        // A. 8 Sweeping LOW-ARCHED Concave Buttress Roots framing the Crystal Heart Grotto
        // Sweeping gracefully low and wide (matching nemeton-welcome.png) instead of a steep tent cone
        double[] rootAnglesDeg = {26, 54, 126, 154, 206, 234, 306, 334};
        for (int i = 0; i < rootAnglesDeg.length; i++) {
            double rad = Math.toRadians(rootAnglesDeg[i]);
            double cos = Math.cos(rad), sin = Math.sin(rad);
            double endR = (i % 2 == 0) ? 18.2 : 16.0;
            // Dramatic concave sweep: hugs trunk at y=13, drops sharply outward to y=4 at r=10, then creeps over mossy ground to r=16..18
            drawBezierTube(
                    cos * 4.4, 13.5, sin * 4.4,
                    cos * 6.8, 7.2, sin * 6.8,
                    cos * 11.8, 2.8, sin * 11.8,
                    cos * endR, 0.0, sin * endR,
                    2.15, 0.82, 34, true
            );
            // Low secondary branching root knuckle gripping the mossy sanctuary floor
            double sideRad = rad + (i % 2 == 0 ? 0.24 : -0.24);
            double sc = Math.cos(sideRad), ss = Math.sin(sideRad);
            drawBezierTube(
                    cos * 9.8, 3.8, sin * 9.8,
                    sc * 12.2, 2.2, ss * 12.2,
                    sc * 14.5, 0.9, ss * 14.5,
                    sc * 16.8, 0.0, ss * 16.8,
                    1.15, 0.62, 18, true
            );
        }

        // B. Tall Majestic Fluted Gnarled Trunk (y = 7..38) with open vaulted Crystal Heart Grotto below
        for (int y = 7; y <= 38; y++) {
            double t = (y - 7.0) / 31.0; // 0..1
            // Sculpted hourglass: wide mossy buttress base (6.6) -> tall slender gnarled waist (4.4 at y=22) -> dramatic crown flare (7.2 at y=38)
            double baseR;
            if (t < 0.45) {
                double u = t / 0.45;
                baseR = 6.6 - 2.2 * Math.sin(u * Math.PI * 0.5);
            } else {
                double u = (t - 0.45) / 0.55;
                baseR = 4.4 + Math.pow(u, 1.9) * 3.0;
            }
            int limit = (int) Math.ceil(baseR + 2.5);

            for (int dx = -limit; dx <= limit; dx++) {
                for (int dz = -limit; dz <= limit; dz++) {
                    double r = Math.hypot(dx, dz);
                    double angle = Math.atan2(dz, dx);
                    double swirl = angle + y * 0.045;
                    // 8 crisp organic vertical bark ridges spiraling gently up the trunk
                    double flute = Math.sin(swirl * 8.0) * 0.75 + Math.cos(swirl * 4.0 - y * 0.03) * 0.42;
                    double outerR = baseR + flute;
                    if (r > outerR) continue;

                    // Keep central 1x1 beacon sky chimney clear all the way up
                    if (dx == 0 && dz == 0) continue;

                    // Open vaulted Gothic Crystal Heart grotto at y <= 14
                    if (y <= 14) {
                        double innerCave = 4.8 - Math.max(0, (y - 8.0) * 0.65);
                        if (r < innerCave) continue;
                        // Tall arched front entrance facing South (+Z) framing the crystal shrine
                        if (dz > 0 && Math.abs(dx) <= (y <= 10 ? 3.5 : 3.5 - (y - 10) * 0.85)) continue;
                        // Side & rear root arches (y <= 8)
                        if (y <= 8 && (Math.abs(dx) <= 1.7 || Math.abs(dz) <= 1.7)) continue;
                    }

                    // Organic glowing amethyst rift tapering softly up the front bark (y = 12..21) — no harsh straight stripe!
                    if (y >= 12 && y <= 21 && dz > 1 && r >= outerR - 1.4) {
                        double fissureX = Math.sin(y * 0.55) * 0.6;
                        double distFissure = Math.abs(dx - fissureX);
                        double fissureHalfWidth = Math.max(0.45, 1.5 - (y - 12) * 0.12);
                        if (distFissure <= fissureHalfWidth) {
                            if (distFissure <= 0.45 && (y == 13 || y == 16 || y == 19)) {
                                set(dx, y, dz, "minecraft:amethyst_cluster[facing=south]");
                            } else if (distFissure <= 0.65 && y <= 18) {
                                set(dx, y, dz, mod(dx, y, dz, 3) == 0 ? "minecraft:magenta_stained_glass" : "minecraft:purple_stained_glass");
                            } else {
                                set(dx, y, dz, mod(dx, y, dz, 2) == 0 ? "minecraft:crying_obsidian" : "minecraft:amethyst_block");
                            }
                            continue;
                        }
                    }

                    set(dx, y, dz, barkBlock(dx, y, dz));
                }
            }
        }

        // C. Glowing Crystal Heart Sanctum Inside the Hollow Base (y = 1..14)
        buildCrystalHeartSanctum();

        // D. 8 Monumental Sweeping Primary Boughs + 16 Secondary Limbs (clearly separated, visible beneath canopy!)
        List<int[]> canopyAnchors = new ArrayList<>();
        List<int[]> lanternAnchors = new ArrayList<>();

        for (int i = 0; i < 8; i++) {
            double deg = i * 45.0 + 22.5; // intercardinal + diagonal spread for sweeping visibility
            double rad = Math.toRadians(deg);
            double cos = Math.cos(rad), sin = Math.sin(rad);
            double startY = 33.5 + (i % 2) * 2.5;
            double reach = (i % 2 == 0) ? 31.0 : 26.5;
            double tipY = 47.0 + (i % 3) * 2.8;

            // Graceful sweeping curved limb: rises out of the crown flare, arcs out horizontally, lifts at the tips
            drawBezierTube(
                    cos * 4.2, startY, sin * 4.2,
                    cos * (reach * 0.38), startY + 6.5, sin * (reach * 0.38),
                    cos * (reach * 0.76), tipY - 4.0, sin * (reach * 0.76),
                    cos * reach, tipY, sin * reach,
                    2.15, 0.75, 38, false
            );

            // Billowy volumetric canopy clouds anchored on the upper side of each bough
            canopyAnchors.add(new int[]{(int) Math.round(cos * reach), (int) Math.round(tipY + 3), (int) Math.round(sin * reach), 8});
            canopyAnchors.add(new int[]{(int) Math.round(cos * (reach * 0.68)), (int) Math.round(tipY + 5), (int) Math.round(sin * (reach * 0.68)), 9});
            canopyAnchors.add(new int[]{(int) Math.round(cos * (reach * 0.42)), (int) Math.round(tipY + 7), (int) Math.round(sin * (reach * 0.42)), 8});

            // 2-3 iconic hanging lantern chains suspended cleanly beneath the open sweeping boughs
            double lr1 = reach * 0.50;
            double lr2 = reach * 0.80;
            lanternAnchors.add(new int[]{(int) Math.round(cos * lr1), (int) Math.round(startY + 5), (int) Math.round(sin * lr1), 7 + (i % 4) * 3, 0});
            lanternAnchors.add(new int[]{(int) Math.round(cos * lr2), (int) Math.round(tipY - 3), (int) Math.round(sin * lr2), 9 + ((i + 1) % 5) * 3, 0});

            // Fork 2 graceful secondary branches left & right
            for (int fork : new int[]{-1, 1}) {
                double fRad = rad + fork * 0.36;
                double fc = Math.cos(fRad), fs = Math.sin(fRad);
                double fStartR = reach * 0.50;
                double fEndR = reach + (fork > 0 ? 3.5 : 1.0);
                double fEndY = tipY + (fork > 0 ? 5.5 : 2.5);
                drawBezierTube(
                        cos * fStartR, startY + 8.0, sin * fStartR,
                        fc * (fStartR + 5.5), tipY + 0.5, fs * (fStartR + 5.5),
                        fc * (fEndR - 3.0), fEndY - 1.5, fs * (fEndR - 3.0),
                        fc * fEndR, fEndY, fs * fEndR,
                        1.25, 0.62, 24, false
                );
                canopyAnchors.add(new int[]{(int) Math.round(fc * fEndR), (int) Math.round(fEndY + 3), (int) Math.round(fs * fEndR), 7});
            }
        }

        // Upper Crown Limbs rising into the grand dome (y = 37..61)
        for (int i = 0; i < 6; i++) {
            double rad = Math.toRadians(i * 60.0 + 12.0);
            double cos = Math.cos(rad), sin = Math.sin(rad);
            drawBezierTube(
                    cos * 3.2, 37.0, sin * 3.2,
                    cos * 9.5, 48.0, sin * 9.5,
                    cos * 15.0, 56.0, sin * 15.0,
                    cos * 19.5, 60.0, sin * 19.5,
                    1.55, 0.72, 24, false
            );
            canopyAnchors.add(new int[]{(int) Math.round(cos * 17.5), 61, (int) Math.round(sin * 17.5), 9});
            canopyAnchors.add(new int[]{(int) Math.round(cos * 9.5), 64, (int) Math.round(sin * 9.5), 8});
        }
        // Central crowning summit canopy dome (preserving 3x3 beacon skylight at center)
        canopyAnchors.add(new int[]{0, 66, 0, 10});

        // E. Layered Volumetric Organic Leaf Canopy
        for (int[] anchor : canopyAnchors) {
            placeOrganicLeafCloud(anchor[0], anchor[1], anchor[2], anchor[3]);
        }

        // F. Iconic Dangling Lantern Chains under the sweeping boughs
        for (int[] la : lanternAnchors) {
            int x = la[0], startY = la[1], z = la[2], drop = la[3];
            boolean soul = la[4] == 1;
            int anchorY = -1;
            for (int y = startY + 8; y >= startY - 4; y--) {
                String b = get(x, y, z);
                if (b.contains("wood") || b.contains("leaves")) {
                    anchorY = y;
                    break;
                }
            }
            if (anchorY < 32) anchorY = startY + 4;
            int minLanternY = Math.max(19, anchorY - drop);
            for (int y = anchorY - 1; y > minLanternY; y--) {
                setIfEmpty(x, y, z, "minecraft:iron_chain[axis=y]");
            }
            set(x, minLanternY, z, soul ? "minecraft:soul_lantern[hanging=true]" : "minecraft:lantern[hanging=true]");
        }
    }

    private void buildCrystalHeartSanctum() {
        // Stained-glass gradient rings around the central beacon beam
        set(0, 2, 0, "minecraft:light_blue_stained_glass");
        set(0, 4, 0, "minecraft:cyan_stained_glass");
        set(0, 6, 0, "minecraft:purple_stained_glass");
        set(0, 8, 0, "minecraft:magenta_stained_glass");

        // Sculpted glowing amethyst + cyan crystal pillars hugging the inner grotto arc (back & sides)
        int[][] crystalSpires = {
                {-3, -2, 7}, {3, -2, 7},
                {-2, -3, 9}, {2, -3, 9},
                {0, -4, 11},
                {-4, 0, 6}, {4, 0, 6},
                {-3, 2, 5}, {3, 2, 5}
        };
        for (int[] spire : crystalSpires) {
            int sx = spire[0], sz = spire[1], h = spire[2];
            for (int y = 1; y <= h; y++) {
                String mat;
                if (y == h) {
                    mat = "minecraft:amethyst_cluster[facing=up]";
                } else if (y == 1) {
                    mat = "minecraft:crying_obsidian";
                } else if (y % 3 == 0) {
                    mat = (Math.abs(sx) <= 2) ? "minecraft:sea_lantern" : "minecraft:magenta_stained_glass";
                } else {
                    mat = (y % 2 == 0) ? "minecraft:amethyst_block" : "minecraft:purple_stained_glass";
                }
                set(sx, y, sz, mat);
            }
        }

        // Low glowing crystal clusters around the beacon pedestal (r = 1.4..2.2, keeping South front open!)
        int[][] lowCrystals = {
                {-2, -1}, {2, -1}, {-1, -2}, {1, -2}, {0, -2}, {-2, 1}, {2, 1}
        };
        for (int[] pt : lowCrystals) {
            set(pt[0], 1, pt[1], "minecraft:amethyst_block");
            set(pt[0], 2, pt[1], "minecraft:light_blue_stained_glass");
            set(pt[0], 3, pt[1], "minecraft:amethyst_cluster[facing=up]");
        }
        // Subtle soul lanterns illuminating the inner crystal arch
        set(-2, 1, 2, "minecraft:soul_lantern[hanging=false]");
        set(2, 1, 2, "minecraft:soul_lantern[hanging=false]");
    }

    private void drawBezierTube(
            double x0, double y0, double z0,
            double x1, double y1, double z1,
            double x2, double y2, double z2,
            double x3, double y3, double z3,
            double rStart, double rEnd, int steps, boolean rootMoss
    ) {
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double u = 1.0 - t;
            double px = u * u * u * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * x3;
            double py = u * u * u * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * y3;
            double pz = u * u * u * z0 + 3 * u * u * t * z1 + 3 * u * t * t * z2 + t * t * t * z3;
            double rad = lerp(rStart, rEnd, t);
            int rCeil = (int) Math.ceil(rad);
            int cx = (int) Math.round(px), cy = (int) Math.round(py), cz = (int) Math.round(pz);

            for (int dx = -rCeil; dx <= rCeil; dx++) {
                for (int dy = -rCeil; dy <= rCeil; dy++) {
                    for (int dz = -rCeil; dz <= rCeil; dz++) {
                        int bx = cx + dx, by = cy + dy, bz = cz + dz;
                        if (by < 0) continue;
                        if (bx == 0 && bz == 0) continue; // protect beacon beam
                        double d = Math.hypot(Math.hypot(bx - px, bz - pz), by - py);
                        if (d > rad + 0.15) continue;
                        set(bx, by, bz, barkBlock(bx, by, bz));
                        if (rootMoss && dy == rCeil && by >= 1 && by <= 10 && mod(bx, by, bz, 3) == 0) {
                            setIfEmpty(bx, by + 1, bz, mod(bx, by + 1, bz, 4) == 0
                                    ? "minecraft:azalea"
                                    : "minecraft:moss_carpet");
                        }
                    }
                }
            }
        }
    }

    private String barkBlock(int x, int y, int z) {
        int r = mod(x, y, z, 14);
        if (r == 0) return "minecraft:stripped_dark_oak_wood[axis=y]";
        if (r <= 2) return "minecraft:spruce_wood[axis=y]";
        if (r == 3 && y <= 14) return "minecraft:mangrove_roots";
        return "minecraft:dark_oak_wood[axis=y]";
    }

    private void placeOrganicLeafCloud(int cx, int cy, int cz, int rx) {
        int ry = Math.max(4, (int) Math.round(rx * 0.56));
        for (int dx = -rx - 1; dx <= rx + 1; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rx - 1; dz <= rx + 1; dz++) {
                    int x = cx + dx, y = cy + dy, z = cz + dz;
                    if (y < 30 || y > MAX_BUILD_Y) continue;
                    // Preserve central beacon sky shaft
                    if (Math.abs(x) <= 1 && Math.abs(z) <= 1) continue;

                    double nx = dx / (double) rx;
                    double ny = dy / (double) ry;
                    double nz = dz / (double) rx;
                    double ellip = nx * nx + ny * ny + nz * nz;
                    double n = noise3D(x * 0.14, y * 0.18, z * 0.14) * 0.34;
                    if (ellip + n > 1.0) continue;

                    // Do not overwrite wooden branches inside the canopy
                    String existing = get(x, y, z);
                    if (existing.contains("wood") || existing.contains("log")) continue;

                    String leaf;
                    if (dy <= -ry + 1) {
                        leaf = mod(x, y, z, 3) == 0 ? "minecraft:spruce_leaves[persistent=true]" : "minecraft:dark_oak_leaves[persistent=true]";
                    } else if (dy >= ry - 2) {
                        int r = mod(x, y, z, 7);
                        leaf = r == 0 ? "minecraft:flowering_azalea_leaves[persistent=true]"
                                : r <= 2 ? "minecraft:azalea_leaves[persistent=true]"
                                : "minecraft:oak_leaves[persistent=true]";
                    } else {
                        int r = mod(x, y, z, 9);
                        leaf = r <= 2 ? "minecraft:dark_oak_leaves[persistent=true]"
                                : r <= 5 ? "minecraft:oak_leaves[persistent=true]"
                                : r <= 7 ? "minecraft:azalea_leaves[persistent=true]"
                                : "minecraft:spruce_leaves[persistent=true]";
                    }
                    set(x, y, z, leaf);

                    // Subtle dappled canopy glowberries/hanging roots on lowest fringes
                    if (dy == -ry && mod(x, y, z, 29) == 0) {
                        int hang = 1 + mod(x, y - 1, z, 3);
                        for (int h = 1; h <= hang; h++) {
                            setIfEmpty(x, y - h, z, h == hang
                                    ? "minecraft:cave_vines[berries=true]"
                                    : "minecraft:hanging_roots");
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 5. Warm Streetlamps, Courtyard Bollards, Gardens & Flowerbeds
    // -------------------------------------------------------------------------
    private void buildStreetLampsAndGardens() {
        // Warm medieval lantern posts along the 4 grand avenues
        int[] roadOffsets = {14, 24, 32};
        for (int dist : roadOffsets) {
            for (int side : new int[]{-5, 5}) {
                placeLampPost(side, dist);
                placeLampPost(side, -dist);
                placeLampPost(dist, side);
                placeLampPost(-dist, side);
            }
        }

        // Low ceremonial lantern bollards framing the inner circular amphitheater (r = 10)
        int[][] bollards = {
                {-6, 8}, {6, 8}, {-8, -6}, {8, -6}, {-10, 0}, {10, 0}
        };
        for (int[] b : bollards) {
            set(b[0], 1, b[1], "minecraft:deepslate_brick_wall");
            set(b[0], 2, b[1], "minecraft:lantern[hanging=false]");
        }

        // Public community Ender Chest & Crafting Table right beside the South Arrival Plaza
        set(-5, 1, 17, "minecraft:ender_chest[facing=east]");
        set(5, 1, 17, "minecraft:crafting_table");

        // 4 Cozy Wooden Viewing Benches flanking the South & North approaches facing the Crystal Heart
        placeBench(-7, 16, "south", "west", "east");
        placeBench(6, 16, "south", "west", "east");
        placeBench(-7, -16, "north", "west", "east");
        placeBench(6, -16, "north", "west", "east");

        // 2 Illuminated Mossy Sanctuary Ponds in the open NW & NE lawn corners
        buildSanctuaryPond(-27, -11);
        buildSanctuaryPond(27, -11);

        // 6 Handcrafted Natural Framing Trees outside the diagonal walls to blend seamlessly into the plains
        int[][] exteriorTrees = {
                {-34, 34, 11}, {34, 34, 12}, {-34, -34, 11}, {34, -34, 10},
                {-44, -13, 10}, {44, -13, 11}
        };
        for (int[] t : exteriorTrees) {
            buildFramingTree(t[0], t[1], t[2]);
        }

        // Curated sculpted garden hedges & subtle flower accents in open meadow pockets
        int[][] gardenShrubs = {
                {-28, 22}, {28, 22}, {-30, -14}, {30, -14},
                {-10, 30}, {10, 30}, {-10, -30}, {10, -30},
                {-28, -22}, {28, -22}
        };
        for (int[] s : gardenShrubs) {
            if (!get(s[0], 1, s[1]).equals("minecraft:air")) continue;
            set(s[0], 1, s[1], "minecraft:azalea_leaves[persistent=true]");
            set(s[0], 2, s[1], "minecraft:flowering_azalea_leaves[persistent=true]");
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (get(s[0] + o[0], 1, s[1] + o[1]).equals("minecraft:air") && mod(s[0] + o[0], 1, s[1] + o[1], 2) == 0) {
                    set(s[0] + o[0], 1, s[1] + o[1], "minecraft:oak_leaves[persistent=true]");
                }
            }
        }

        // Curated lush greenery & subtle wildflower accents in meadow pockets (clean, not noisy)
        String[] flora = {
                "minecraft:short_grass", "minecraft:short_grass", "minecraft:short_grass",
                "minecraft:azalea", "minecraft:flowering_azalea",
                "minecraft:dandelion", "minecraft:poppy", "minecraft:cornflower", "minecraft:oxeye_daisy"
        };
        for (int x = -WALL_APOTHEM + 4; x <= WALL_APOTHEM - 4; x++) {
            for (int z = -WALL_APOTHEM + 4; z <= WALL_APOTHEM - 4; z++) {
                if (!insideOctagon(x, z, WALL_APOTHEM - 4, WALL_DIAG_SUM - 5)) continue;
                String ground = get(x, 0, z);
                if (!ground.equals("minecraft:grass_block") && !ground.equals("minecraft:moss_block")) continue;
                if (!get(x, 1, z).equals("minecraft:air")) continue;
                if (mod(x, 1, z, 11) == 0) {
                    set(x, 1, z, flora[mod(x, 7, z, flora.length)]);
                }
            }
        }
    }

    private void placeLampPost(int x, int z) {
        // Skip if colliding with a cottage or gazebo
        if (!get(x, 2, z).equals("minecraft:air")) return;
        set(x, 1, z, "minecraft:mossy_stone_brick_wall");
        set(x, 2, z, "minecraft:spruce_fence");
        set(x, 3, z, "minecraft:spruce_fence");
        set(x, 4, z, "minecraft:lantern[hanging=false]");
    }

    private void placeBench(int cx, int cz, String stairFacing, String leftArm, String rightArm) {
        if (!get(cx, 1, cz).equals("minecraft:air")) return;
        set(cx, 1, cz, "minecraft:spruce_stairs[facing=" + stairFacing + ",half=bottom]");
        set(cx + 1, 1, cz, "minecraft:spruce_stairs[facing=" + stairFacing + ",half=bottom]");
        set(cx - 1, 1, cz, "minecraft:spruce_trapdoor[facing=" + leftArm + ",half=bottom,open=true]");
        set(cx + 2, 1, cz, "minecraft:spruce_trapdoor[facing=" + rightArm + ",half=bottom,open=true]");
    }

    private void buildSanctuaryPond(int cx, int cz) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double d = Math.hypot(dx / 3.6, dz / 2.7);
                int x = cx + dx, z = cz + dz;
                if (d <= 0.85) {
                    set(x, -2, z, "minecraft:clay");
                    set(x, -1, z, (dx == 0 && dz == 0) ? "minecraft:sea_lantern" : "minecraft:moss_block");
                    set(x, 0, z, "minecraft:water");
                    set(x, 1, z, (Math.abs(dx) == 1 && dz == 0) ? "minecraft:lily_pad" : "minecraft:air");
                } else if (d <= 1.18) {
                    set(x, 0, z, mod(x, 0, z, 2) == 0 ? "minecraft:moss_block" : "minecraft:mossy_cobblestone");
                    if (mod(x, 1, z, 5) == 0) {
                        set(x, 1, z, mod(x, 2, z, 2) == 0 ? "minecraft:azalea" : "minecraft:moss_carpet");
                    }
                }
            }
        }
        // Mossy rock lantern perched by the water's edge
        set(cx + 3, 1, cz - 2, "minecraft:mossy_cobblestone_wall");
        set(cx + 3, 2, cz - 2, "minecraft:lantern[hanging=false]");
    }

    private void buildFramingTree(int cx, int cz, int height) {
        // Organic sculpted oak/spruce accent tree outside the walls (deeply grounded so it never floats on sloped meadow)
        for (int y = -4; y <= 0; y++) {
            set(cx, y, cz, y == 0 ? "minecraft:moss_block" : "minecraft:dirt");
        }
        for (int y = 1; y <= height - 3; y++) {
            set(cx, y, cz, y % 3 == 0 ? "minecraft:spruce_wood[axis=y]" : "minecraft:dark_oak_wood[axis=y]");
        }
        // Subtle 4-way root flare deeply anchored into ground
        for (int[] r : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            set(cx + r[0], 1, cz + r[1], "minecraft:dark_oak_wood[axis=y]");
            for (int y = -3; y <= 0; y++) {
                set(cx + r[0], y, cz + r[1], y == 0 ? "minecraft:moss_block" : "minecraft:dirt");
            }
        }
        // Layered irregular canopy
        int top = height;
        for (int dy = -3; dy <= 2; dy++) {
            int rad = (dy == 2) ? 1 : (dy == 1 || dy == -3) ? 2 : 3;
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (Math.hypot(dx, dz) > rad + 0.35) continue;
                    if (dx == 0 && dz == 0 && dy < 0) continue;
                    int x = cx + dx, y = top - 2 + dy, z = cz + dz;
                    int h = mod(x, y, z, 5);
                    String leaf = h == 0 ? "minecraft:azalea_leaves[persistent=true]"
                            : h <= 2 ? "minecraft:oak_leaves[persistent=true]"
                            : "minecraft:dark_oak_leaves[persistent=true]";
                    setIfEmpty(x, y, z, leaf);
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 6. Strict Post-Build Clear-Zone Guarantees (ZERO buried NPCs / blocked paths)
    // -------------------------------------------------------------------------
    private void enforceClearZones() {
        // 1. Guarantee every NPC porch spot has solid ground at dy=0 and a 3x4x3 clear air pocket above
        for (NpcSpot npc : NPC_SPOTS) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (get(npc.dx() + dx, 0, npc.dz() + dz).equals("minecraft:air")) {
                        set(npc.dx() + dx, 0, npc.dz() + dz, "minecraft:stone_bricks");
                    }
                    for (int dy = 1; dy <= 4; dy++) {
                        set(npc.dx() + dx, dy, npc.dz() + dz, "minecraft:air");
                    }
                }
            }
        }

        // 2. Guarantee the arrival spawn plaza (0, 1, +16) is completely clear & paved
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 1; dy <= 5; dy++) {
                    set(SPAWN_DX + dx, dy, SPAWN_DZ + dz, "minecraft:air");
                }
            }
        }

        // 3. Guarantee central beacon beam (0, dy, 0) has ONLY stained glass or air all the way to sky
        for (int y = 1; y <= MAX_BUILD_Y + 4; y++) {
            String cur = get(0, y, 0);
            if (!cur.equals("minecraft:air") && !cur.endsWith("_stained_glass")) {
                set(0, y, 0, "minecraft:air");
            }
        }
    }
}
