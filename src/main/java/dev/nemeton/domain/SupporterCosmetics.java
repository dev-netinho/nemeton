package dev.nemeton.domain;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;

import java.util.Locale;

public final class SupporterCosmetics {
    private SupporterCosmetics() {}

    public enum NickColor {
        EMERALD("Esmeralda", 0x4ADE80, 0x4ADE80, "&a", "§a"),
        GOLD("Âmbar Solar", 0xF5B349, 0xF5B349, "&6", "§6"),
        AQUA("Cristal Celeste", 0x38BDF8, 0x38BDF8, "&b", "§b"),
        AMETHYST("Ametista", 0xC084FC, 0xC084FC, "&d", "§d"),
        ROSE("Pétala Rosa", 0xFB7185, 0xFB7185, "&c", "§c"),
        GRADIENT_FOREST("Gradiente Floresta", 0x4ADE80, 0x2DD4BF, "&a", "§a"),
        GRADIENT_SUNSET("Gradiente Crepúsculo", 0xF5B349, 0xF472B6, "&6", "§6"),
        GRADIENT_CRYSTAL("Gradiente Cristal", 0x38BDF8, 0xC084FC, "&b", "§b");

        private final String displayName;
        private final int startRgb;
        private final int endRgb;
        private final String lpColor;
        private final String legacyColor;

        NickColor(String displayName, int startRgb, int endRgb, String lpColor, String legacyColor) {
            this.displayName = displayName;
            this.startRgb = startRgb;
            this.endRgb = endRgb;
            this.lpColor = lpColor;
            this.legacyColor = legacyColor;
        }

        public String displayName() { return displayName; }
        public String lpColor() { return lpColor; }
        public String legacyColor() { return legacyColor; }
        public boolean isGradient() { return startRgb != endRgb; }

        public Component format(String text) {
            if (text == null || text.isEmpty()) return Component.empty();
            if (!isGradient() || text.length() == 1) {
                return Component.text(text, TextColor.color(startRgb));
            }
            TextComponent.Builder builder = Component.text();
            int len = text.length();
            int sr = (startRgb >> 16) & 0xFF, sg = (startRgb >> 8) & 0xFF, sb = startRgb & 0xFF;
            int er = (endRgb >> 16) & 0xFF, eg = (endRgb >> 8) & 0xFF, eb = endRgb & 0xFF;
            for (int i = 0; i < len; i++) {
                double ratio = (double) i / (len - 1);
                int r = (int) Math.round(sr + (er - sr) * ratio);
                int g = (int) Math.round(sg + (eg - sg) * ratio);
                int b = (int) Math.round(sb + (eb - sb) * ratio);
                builder.append(Component.text(String.valueOf(text.charAt(i)), TextColor.color(r, g, b)));
            }
            return builder.build();
        }

        public static NickColor resolve(String raw) {
            if (raw == null || raw.isBlank()) return EMERALD;
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return EMERALD;
            }
        }
    }

    public enum TitlePreset {
        NONE("Sem título", "", ""),
        APOIADOR("Apoiador", "✨ Apoiador", " &8[&e✨ Apoiador&8]"),
        GUARDIAO("Guardião da Clareira", "🌿 Guardião", " &8[&a🌿 Guardião&8]"),
        PATRONO("Patrono da Árvore", "🌳 Patrono", " &8[&2🌳 Patrono&8]"),
        EXPLORADOR("Explorador Ancestral", "🧭 Explorador", " &8[&b🧭 Explorador&8]"),
        ARTESAO("Mestre Artesão", "⚒ Artesão", " &8[&6⚒ Artesão&8]"),
        ESTRELA("Estrela do Nemeton", "★ Estrela", " &8[&d★ Estrela&8]");

        private final String displayName;
        private final String badge;
        private final String lpSuffix;

        TitlePreset(String displayName, String badge, String lpSuffix) {
            this.displayName = displayName;
            this.badge = badge;
            this.lpSuffix = lpSuffix;
        }

        public String displayName() { return displayName; }
        public String badge() { return badge; }
        public String lpSuffix() { return lpSuffix; }

        public static TitlePreset resolve(String raw) {
            if (raw == null || raw.isBlank()) return NONE;
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return APOIADOR;
            }
        }
    }

    public enum ParticleStyle {
        NONE("Desligado"),
        EMERALD_SPARK("Centelhas Esmeralda"),
        AMETHYST_GLOW("Brilho Ametista"),
        CHERRY_PETALS("Pétalas de Cerejeira"),
        SOUL_EMBER("Brasa Azul"),
        ARCANE_RUNES("Runas Arcanas"),
        GOLDEN_NOTES("Notas Musicais");

        private final String displayName;

        ParticleStyle(String displayName) { this.displayName = displayName; }
        public String displayName() { return displayName; }

        public static ParticleStyle resolve(String raw) {
            if (raw == null || raw.isBlank()) return NONE;
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return NONE;
            }
        }
    }

    public enum JoinEffect {
        NONE("Desligado"),
        CHIME("Sino de Ametista"),
        BLOSSOM("Brisa de Cerejeira"),
        AURORA("Aurora Esmeralda"),
        STARLIGHT("Estrela Cadente");

        private final String displayName;

        JoinEffect(String displayName) { this.displayName = displayName; }
        public String displayName() { return displayName; }

        public static JoinEffect resolve(String raw) {
            if (raw == null || raw.isBlank()) return CHIME;
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return CHIME;
            }
        }
    }

    public enum ClanTagColor {
        NONE("Padrão (Ciano)", "§b", 0x55FFFF),
        EMERALD("Esmeralda", "§a", 0x4ADE80),
        GOLD("Ouro", "§6", 0xF5B349),
        AMETHYST("Ametista", "§d", 0xC084FC),
        ROSE("Rubi", "§c", 0xFB7185),
        WHITE("Neve", "§f", 0xF8FAFC);

        private final String displayName;
        private final String legacyCode;
        private final int rgb;

        ClanTagColor(String displayName, String legacyCode, int rgb) {
            this.displayName = displayName;
            this.legacyCode = legacyCode;
            this.rgb = rgb;
        }

        public String displayName() { return displayName; }
        public String legacyCode() { return legacyCode; }
        public int rgb() { return rgb; }

        public static ClanTagColor resolve(String raw) {
            if (raw == null || raw.isBlank()) return NONE;
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return NONE;
            }
        }
    }

    public enum BorderColor {
        DEFAULT("Padrão Sutil", "§a", -1),
        EMERALD("Poeira Esmeralda", "§a", 0x4ADE80),
        GOLD("Poeira Âmbar", "§6", 0xF5B349),
        AQUA("Poeira Celeste", "§b", 0x38BDF8),
        AMETHYST("Poeira Ametista", "§d", 0xC084FC),
        ROSE("Poeira Rosa", "§c", 0xFB7185),
        SNOW("Poeira Neve", "§f", 0xE2E8F0);

        private final String displayName;
        private final String legacyCode;
        private final int rgb;

        BorderColor(String displayName, String legacyCode, int rgb) {
            this.displayName = displayName;
            this.legacyCode = legacyCode;
            this.rgb = rgb;
        }

        public String displayName() { return displayName; }
        public String legacyCode() { return legacyCode; }
        public int rgb() { return rgb; }

        public int effectiveRgb(boolean sanctuary) {
            if (rgb >= 0) return rgb;
            return sanctuary ? 0x6EE7B7 : 0x7DD3FC;
        }

        public static BorderColor resolve(String raw) {
            if (raw == null || raw.isBlank()) return DEFAULT;
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return DEFAULT;
            }
        }
    }
}
