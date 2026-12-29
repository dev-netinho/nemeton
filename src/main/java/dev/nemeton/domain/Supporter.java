package dev.nemeton.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Supporter(
        UUID playerId,
        String playerName,
        String discordId,
        SupporterTier tier,
        SupporterStatus status,
        Instant startedAt,
        Instant expiresAt,
        PaymentProvider paymentProvider,
        String externalPaymentId,
        String nickColor,
        String titleText,
        String particleStyle,
        String joinEffect,
        String clanTagColor,
        String territoryGreeting,
        String borderColor,
        Instant updatedAt
) {
    public Supporter(UUID playerId, String playerName, String discordId, SupporterTier tier, SupporterStatus status,
                     Instant startedAt, Instant expiresAt, PaymentProvider paymentProvider, String externalPaymentId,
                     String nickColor, String titleText, String particleStyle, String joinEffect,
                     String clanTagColor, String territoryGreeting, Instant updatedAt) {
        this(playerId, playerName, discordId, tier, status, startedAt, expiresAt, paymentProvider, externalPaymentId,
                nickColor, titleText, particleStyle, joinEffect, clanTagColor, territoryGreeting,
                SupporterCosmetics.BorderColor.DEFAULT.name(), updatedAt);
    }

    public Supporter {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(playerName, "playerName");
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(startedAt, "startedAt");
        Objects.requireNonNull(paymentProvider, "paymentProvider");
        Objects.requireNonNull(updatedAt, "updatedAt");
        nickColor = nickColor == null || nickColor.isBlank() ? SupporterCosmetics.NickColor.EMERALD.name() : nickColor;
        titleText = titleText == null || titleText.isBlank() ? SupporterCosmetics.TitlePreset.APOIADOR.name() : titleText;
        particleStyle = particleStyle == null || particleStyle.isBlank() ? SupporterCosmetics.ParticleStyle.NONE.name() : particleStyle;
        joinEffect = joinEffect == null || joinEffect.isBlank() ? SupporterCosmetics.JoinEffect.CHIME.name() : joinEffect;
        clanTagColor = clanTagColor == null || clanTagColor.isBlank() ? SupporterCosmetics.ClanTagColor.NONE.name() : clanTagColor;
        borderColor = borderColor == null || borderColor.isBlank() ? SupporterCosmetics.BorderColor.DEFAULT.name() : borderColor;
    }

    public boolean isActiveAt(Instant now) {
        return SupporterRules.isActive(this, now);
    }

    public boolean isExpiredAt(Instant now) {
        return SupporterRules.isExpired(this, now);
    }

    public Supporter withStatus(SupporterStatus nextStatus, Instant now) {
        return new Supporter(playerId, playerName, discordId, tier, nextStatus, startedAt, expiresAt,
                paymentProvider, externalPaymentId, nickColor, titleText, particleStyle, joinEffect,
                clanTagColor, territoryGreeting, borderColor, now);
    }

    public Supporter withIdentity(String nextName, String nextDiscordId, Instant now) {
        return new Supporter(playerId, nextName, nextDiscordId, tier, status, startedAt, expiresAt,
                paymentProvider, externalPaymentId, nickColor, titleText, particleStyle, joinEffect,
                clanTagColor, territoryGreeting, borderColor, now);
    }

    public Supporter withNickColor(String nextNickColor, Instant now) {
        return new Supporter(playerId, playerName, discordId, tier, status, startedAt, expiresAt,
                paymentProvider, externalPaymentId, nextNickColor, titleText, particleStyle, joinEffect,
                clanTagColor, territoryGreeting, borderColor, now);
    }

    public Supporter withTitleText(String nextTitleText, Instant now) {
        return new Supporter(playerId, playerName, discordId, tier, status, startedAt, expiresAt,
                paymentProvider, externalPaymentId, nickColor, nextTitleText, particleStyle, joinEffect,
                clanTagColor, territoryGreeting, borderColor, now);
    }

    public Supporter withParticleStyle(String nextParticleStyle, Instant now) {
        return new Supporter(playerId, playerName, discordId, tier, status, startedAt, expiresAt,
                paymentProvider, externalPaymentId, nickColor, titleText, nextParticleStyle, joinEffect,
                clanTagColor, territoryGreeting, borderColor, now);
    }

    public Supporter withJoinEffect(String nextJoinEffect, Instant now) {
        return new Supporter(playerId, playerName, discordId, tier, status, startedAt, expiresAt,
                paymentProvider, externalPaymentId, nickColor, titleText, particleStyle, nextJoinEffect,
                clanTagColor, territoryGreeting, borderColor, now);
    }

    public Supporter withClanTagColor(String nextClanTagColor, Instant now) {
        return new Supporter(playerId, playerName, discordId, tier, status, startedAt, expiresAt,
                paymentProvider, externalPaymentId, nickColor, titleText, particleStyle, joinEffect,
                nextClanTagColor, territoryGreeting, borderColor, now);
    }

    public Supporter withTerritoryGreeting(String nextGreeting, Instant now) {
        return new Supporter(playerId, playerName, discordId, tier, status, startedAt, expiresAt,
                paymentProvider, externalPaymentId, nickColor, titleText, particleStyle, joinEffect,
                clanTagColor, nextGreeting, borderColor, now);
    }

    public Supporter withBorderColor(String nextBorderColor, Instant now) {
        return new Supporter(playerId, playerName, discordId, tier, status, startedAt, expiresAt,
                paymentProvider, externalPaymentId, nickColor, titleText, particleStyle, joinEffect,
                clanTagColor, territoryGreeting, nextBorderColor, now);
    }
}
