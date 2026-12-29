package dev.nemeton.domain;

import java.util.Collection;
import java.util.Set;

public final class BossRitualRules {
    private static final Set<String> PRISMARINE_RING = Set.of(
            "PRISMARINE", "PRISMARINE_BRICKS", "DARK_PRISMARINE"
    );
    private static final Set<String> SCULK_RING_ALLOWED = Set.of(
            "SCULK", "DEEPSLATE_BRICKS", "POLISHED_DEEPSLATE", "CHISELED_DEEPSLATE", "REINFORCED_DEEPSLATE"
    );
    private static final Set<String> SCULK_CENTERS = Set.of(
            "SCULK_SHRIEKER", "SCULK_SENSOR", "CALIBRATED_SCULK_SENSOR"
    );

    private BossRitualRules() {}

    public static boolean isAquaticAltar(String centerMaterial, Collection<String> ringMaterials) {
        if (!"SEA_LANTERN".equals(centerMaterial) || ringMaterials == null || ringMaterials.size() != 8) {
            return false;
        }
        return ringMaterials.stream().allMatch(PRISMARINE_RING::contains);
    }

    public static boolean isSculkAltar(String centerMaterial, Collection<String> ringMaterials) {
        if (!SCULK_CENTERS.contains(centerMaterial) || ringMaterials == null || ringMaterials.size() != 8) {
            return false;
        }
        long sculkCount = ringMaterials.stream().filter("SCULK"::equals).count();
        return sculkCount >= 4 && ringMaterials.stream().allMatch(SCULK_RING_ALLOWED::contains);
    }
}
