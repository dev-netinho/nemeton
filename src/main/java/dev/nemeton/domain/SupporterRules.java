package dev.nemeton.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

public final class SupporterRules {
    public static final int MAX_GREETING_LENGTH = 64;
    public static final int MAX_GUI_TITLE_LENGTH = 26;

    private static final Pattern COLOR_CODES = Pattern.compile("(?i)(§[0-9a-fk-orx]|&#[0-9a-f]{6}|&[0-9a-fk-orx])");
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cc}\\p{Cf}]");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");
    private static final Set<String> FORBIDDEN_GREETING_TOKENS = Set.of(
            "@everyone", "@here", "http://", "https://", "discord.gg"
    );
    private static final Set<String> FORBIDDEN_HAT_MATERIALS = Set.of(
            "AIR", "CAVE_AIR", "VOID_AIR", "BARRIER", "LIGHT", "BEDROCK",
            "COMMAND_BLOCK", "CHAIN_COMMAND_BLOCK", "REPEATING_COMMAND_BLOCK",
            "COMMAND_BLOCK_MINECART", "STRUCTURE_BLOCK", "STRUCTURE_VOID",
            "JIGSAW", "DEBUG_STICK", "SPAWNER", "TRIAL_SPAWNER", "BUNDLE"
    );

    private SupporterRules() {}

    public static boolean isActive(Supporter supporter, Instant now) {
        if (supporter == null || supporter.status() != SupporterStatus.ACTIVE) return false;
        if (supporter.tier() == SupporterTier.LIFETIME || supporter.expiresAt() == null) return true;
        return supporter.expiresAt().isAfter(now);
    }

    public static boolean isExpired(Supporter supporter, Instant now) {
        if (supporter == null || supporter.status() != SupporterStatus.ACTIVE) return false;
        if (supporter.tier() == SupporterTier.LIFETIME || supporter.expiresAt() == null) return false;
        return !supporter.expiresAt().isAfter(now);
    }

    public static Supporter computeGrant(Supporter existing, UUID playerId, String playerName, String discordId,
                                         SupporterTier tier, PaymentProvider provider, String externalPaymentId,
                                         int monthlyDays, Instant now) {
        if (monthlyDays <= 0) throw new IllegalArgumentException("Duração mensal inválida.");
        SupporterTier effectiveTier = tier;
        Instant startedAt = (existing != null && isActive(existing, now)) ? existing.startedAt() : now;
        Instant expiresAt;
        if (effectiveTier == SupporterTier.LIFETIME) {
            expiresAt = null;
        } else {
            Instant base = (existing != null && isActive(existing, now)
                    && existing.tier() == SupporterTier.MONTHLY && existing.expiresAt() != null)
                    ? existing.expiresAt()
                    : now;
            expiresAt = base.plus(Duration.ofDays(monthlyDays));
        }

        String resolvedDiscord = (discordId != null && !discordId.isBlank())
                ? discordId
                : (existing == null ? null : existing.discordId());
        String nickColor = existing == null ? SupporterCosmetics.NickColor.EMERALD.name() : existing.nickColor();
        String titleText = existing == null ? SupporterCosmetics.TitlePreset.APOIADOR.name() : existing.titleText();
        String particleStyle = existing == null ? SupporterCosmetics.ParticleStyle.NONE.name() : existing.particleStyle();
        String joinEffect = existing == null ? SupporterCosmetics.JoinEffect.CHIME.name() : existing.joinEffect();
        String clanTagColor = existing == null ? SupporterCosmetics.ClanTagColor.NONE.name() : existing.clanTagColor();
        String greeting = existing == null ? null : existing.territoryGreeting();
        String borderColor = existing == null ? SupporterCosmetics.BorderColor.DEFAULT.name() : existing.borderColor();

        return new Supporter(playerId, playerName, resolvedDiscord, effectiveTier, SupporterStatus.ACTIVE,
                startedAt, expiresAt, provider, externalPaymentId, nickColor, titleText, particleStyle,
                joinEffect, clanTagColor, greeting, borderColor, now);
    }

    public static boolean canFly(boolean activeSupporter, boolean inHub, boolean inOwnSanctuary,
                                 boolean inCombat, boolean inActiveSiegeOrRaid) {
        return activeSupporter && (inHub || inOwnSanctuary) && !inCombat && !inActiveSiegeOrRaid;
    }

    public static boolean canUsePortableWorkbench(boolean activeSupporter, boolean inCombat,
                                                  boolean inActiveSiegeOrRaid) {
        return activeSupporter && !inCombat && !inActiveSiegeOrRaid;
    }

    public static boolean canShowParticles(boolean activeSupporter, boolean inCombat,
                                           boolean inActiveSiegeOrRaid, boolean hiddenOrSpectator) {
        return activeSupporter && !inCombat && !inActiveSiegeOrRaid && !hiddenOrSpectator;
    }

    public static boolean canEditArmorStand(boolean activeSupporter, boolean inHub, boolean inOwnSanctuary,
                                            boolean inAccessibleClan, boolean inActiveSiegeOrRaid) {
        return activeSupporter && !inHub && (inOwnSanctuary || inAccessibleClan) && !inActiveSiegeOrRaid;
    }

    public static String sanitizeTerritoryGreeting(String raw) {
        if (raw == null) return null;
        String cleaned = COLOR_CODES.matcher(raw).replaceAll("");
        cleaned = CONTROL_CHARS.matcher(cleaned).replaceAll(" ");
        cleaned = MULTI_SPACE.matcher(cleaned).replaceAll(" ").trim();
        if (cleaned.isEmpty()) return null;
        String lower = cleaned.toLowerCase(Locale.ROOT);
        for (String token : FORBIDDEN_GREETING_TOKENS) {
            if (lower.contains(token)) {
                throw new IllegalArgumentException("A mensagem não pode conter links ou menções de grupo.");
            }
        }
        if (cleaned.length() > MAX_GREETING_LENGTH) {
            throw new IllegalArgumentException("A mensagem deve ter no máximo " + MAX_GREETING_LENGTH + " caracteres.");
        }
        return cleaned;
    }

    public static SupporterCosmetics.TitlePreset requireApprovedTitle(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Escolha um título cosmético pré-aprovado.");
        }
        try {
            return SupporterCosmetics.TitlePreset.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            throw new IllegalArgumentException("Título não permitido. Use apenas títulos pré-aprovados no /apoiador.");
        }
    }

    public static boolean isForbiddenHatMaterial(String materialName) {
        if (materialName == null || materialName.isBlank()) return true;
        String upper = materialName.trim().toUpperCase(Locale.ROOT);
        return FORBIDDEN_HAT_MATERIALS.contains(upper) || upper.endsWith("_SHULKER_BOX") || upper.equals("SHULKER_BOX");
    }
}
