package dev.nemeton.domain;

import java.util.Locale;
import java.util.Optional;

public enum BossType {
    WITHER("Wither", "abyss_heart", "warden_axe", "trophy_abyss", "Troféu Abissal", 7121, 16),
    ENDER_DRAGON("Dragão do End", "end_heart", "sentinel_chestplate", "trophy_end", "Troféu do Fim", 7122, 24),
    ELDER_GUARDIAN("Elder Guardian", "tidal_eye", "tidal_trident", "trophy_tidal", "Troféu das Marés", 7123, 12),
    WARDEN("Warden", "deep_echo", "echo_boots", "trophy_echo", "Troféu do Eco", 7124, 20);

    private final String displayName;
    private final String dropItemId;
    private final String relicItemId;
    private final String trophyItemId;
    private final String trophyName;
    private final int trophyModelId;
    private final int essenceDropAmount;

    BossType(String displayName, String dropItemId, String relicItemId, String trophyItemId,
             String trophyName, int trophyModelId, int essenceDropAmount) {
        this.displayName = displayName;
        this.dropItemId = dropItemId;
        this.relicItemId = relicItemId;
        this.trophyItemId = trophyItemId;
        this.trophyName = trophyName;
        this.trophyModelId = trophyModelId;
        this.essenceDropAmount = essenceDropAmount;
    }

    public String displayName() { return displayName; }
    public String dropItemId() { return dropItemId; }
    public String relicItemId() { return relicItemId; }
    public String trophyItemId() { return trophyItemId; }
    public String trophyName() { return trophyName; }
    public int trophyModelId() { return trophyModelId; }
    public int essenceDropAmount() { return essenceDropAmount; }

    public static Optional<BossType> fromTrophyId(String itemId) {
        if (itemId == null) return Optional.empty();
        for (BossType type : values()) {
            if (type.trophyItemId.equals(itemId)) return Optional.of(type);
        }
        return Optional.empty();
    }

    public static Optional<BossType> parse(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        String key = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        return switch (key) {
            case "wither", "abissal" -> Optional.of(WITHER);
            case "dragon", "ender_dragon", "dragao", "fim" -> Optional.of(ENDER_DRAGON);
            case "elder", "guardian", "elder_guardian", "mares" -> Optional.of(ELDER_GUARDIAN);
            case "warden", "eco" -> Optional.of(WARDEN);
            default -> Optional.empty();
        };
    }
}
