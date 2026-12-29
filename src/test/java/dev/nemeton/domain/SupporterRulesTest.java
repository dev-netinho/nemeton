package dev.nemeton.domain;

import dev.nemeton.service.ArmorStandPoseService;
import dev.nemeton.service.SupporterService;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SupporterRulesTest {

    @Test
    void handlesMonthlyAndLifetimeExpirationAndRenewalAccurately() {
        UUID player = UUID.randomUUID();
        Instant day0 = Instant.parse("2026-12-29T12:00:00Z");

        Supporter monthly = SupporterRules.computeGrant(
                null, player, "oLuaLascado", "123456789", SupporterTier.MONTHLY,
                PaymentProvider.MERCADOPAGO, "mp-pay-001", 30, day0);

        assertThat(monthly.tier()).isEqualTo(SupporterTier.MONTHLY);
        assertThat(monthly.expiresAt()).isEqualTo(day0.plus(30, ChronoUnit.DAYS));
        assertThat(monthly.isActiveAt(day0.plus(29, ChronoUnit.DAYS))).isTrue();
        assertThat(monthly.isExpiredAt(day0.plus(29, ChronoUnit.DAYS))).isFalse();
        assertThat(monthly.isActiveAt(day0.plus(30, ChronoUnit.DAYS))).isFalse();
        assertThat(monthly.isExpiredAt(day0.plus(30, ChronoUnit.DAYS))).isTrue();

        Supporter renewed = SupporterRules.computeGrant(
                monthly.withNickColor(SupporterCosmetics.NickColor.GRADIENT_FOREST.name(), day0),
                player, "oLuaLascado", null, SupporterTier.MONTHLY,
                PaymentProvider.MERCADOPAGO, "mp-pay-002", 30, day0.plus(10, ChronoUnit.DAYS));

        assertThat(renewed.expiresAt()).isEqualTo(day0.plus(60, ChronoUnit.DAYS));
        assertThat(renewed.nickColor()).isEqualTo(SupporterCosmetics.NickColor.GRADIENT_FOREST.name());
        assertThat(renewed.discordId()).isEqualTo("123456789");

        Supporter lifetime = SupporterRules.computeGrant(
                renewed, player, "oLuaLascado", null, SupporterTier.LIFETIME,
                PaymentProvider.MANUAL, null, 30, day0.plus(15, ChronoUnit.DAYS));

        assertThat(lifetime.tier()).isEqualTo(SupporterTier.LIFETIME);
        assertThat(lifetime.expiresAt()).isNull();
        assertThat(lifetime.isActiveAt(day0.plus(3650, ChronoUnit.DAYS))).isTrue();
        assertThat(lifetime.isExpiredAt(day0.plus(3650, ChronoUnit.DAYS))).isFalse();

        Supporter revoked = lifetime.withStatus(SupporterStatus.REVOKED, day0.plus(16, ChronoUnit.DAYS));
        assertThat(revoked.isActiveAt(day0.plus(16, ChronoUnit.DAYS))).isFalse();
        assertThat(revoked.isExpiredAt(day0.plus(16, ChronoUnit.DAYS))).isFalse();

        assertThat(SupporterTier.parse("30d")).contains(SupporterTier.MONTHLY);
        assertThat(SupporterTier.parse("vitalicio")).contains(SupporterTier.LIFETIME);
        assertThat(SupporterTier.parse("vip-infinito")).isEmpty();
    }

    @Test
    void restrictsFlyExclusivelyToHubAndOwnSanctuaryOutsideCombatAndSiege() {
        assertThat(SupporterRules.canFly(true, true, false, false, false)).isTrue();
        assertThat(SupporterRules.canFly(true, false, true, false, false)).isTrue();

        assertThat(SupporterRules.canFly(false, true, false, false, false)).isFalse();
        assertThat(SupporterRules.canFly(true, false, false, false, false)).isFalse();
        assertThat(SupporterRules.canFly(true, true, false, true, false)).isFalse();
        assertThat(SupporterRules.canFly(true, false, true, true, false)).isFalse();
        assertThat(SupporterRules.canFly(true, false, true, false, true)).isFalse();
    }

    @Test
    void blocksPortableWorkbenchesParticlesAndArmorStandsInCombatSiegeAndForbiddenZones() {
        assertThat(SupporterRules.canUsePortableWorkbench(true, false, false)).isTrue();
        assertThat(SupporterRules.canUsePortableWorkbench(false, false, false)).isFalse();
        assertThat(SupporterRules.canUsePortableWorkbench(true, true, false)).isFalse();
        assertThat(SupporterRules.canUsePortableWorkbench(true, false, true)).isFalse();

        assertThat(SupporterRules.canShowParticles(true, false, false, false)).isTrue();
        assertThat(SupporterRules.canShowParticles(true, true, false, false)).isFalse();
        assertThat(SupporterRules.canShowParticles(true, false, true, false)).isFalse();
        assertThat(SupporterRules.canShowParticles(true, false, false, true)).isFalse();

        assertThat(SupporterRules.canEditArmorStand(true, false, true, false, false)).isTrue();
        assertThat(SupporterRules.canEditArmorStand(true, false, false, true, false)).isTrue();
        assertThat(SupporterRules.canEditArmorStand(true, true, false, false, false)).isFalse();
        assertThat(SupporterRules.canEditArmorStand(true, false, false, false, false)).isFalse();
        assertThat(SupporterRules.canEditArmorStand(true, false, false, true, true)).isFalse();
        assertThat(SupporterRules.canEditArmorStand(false, false, true, false, false)).isFalse();
    }

    @Test
    void sanitizesTerritoryGreetingsAndPreventsTitleImpersonation() {
        assertThat(SupporterRules.sanitizeTerritoryGreeting(null)).isNull();
        assertThat(SupporterRules.sanitizeTerritoryGreeting("   ")).isNull();
        assertThat(SupporterRules.sanitizeTerritoryGreeting("§c&lBem-vindo   ao\trefúgio!&#123456"))
                .isEqualTo("Bem-vindo ao refúgio!");

        assertThatThrownBy(() -> SupporterRules.sanitizeTerritoryGreeting("a".repeat(65)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("64");

        assertThatThrownBy(() -> SupporterRules.sanitizeTerritoryGreeting("Venha @everyone aqui"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> SupporterRules.sanitizeTerritoryGreeting("Entre em https://spam.example"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(SupporterRules.requireApprovedTitle("guardiao")).isEqualTo(SupporterCosmetics.TitlePreset.GUARDIAO);
        assertThatThrownBy(() -> SupporterRules.requireApprovedTitle("ADMIN"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SupporterRules.requireApprovedTitle("STAFF"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validatesHatMaterialSafetyGradientsStateOrderingAndGuiTitleLengths() {
        assertThat(SupporterRules.isForbiddenHatMaterial("AIR")).isTrue();
        assertThat(SupporterRules.isForbiddenHatMaterial("BARRIER")).isTrue();
        assertThat(SupporterRules.isForbiddenHatMaterial("COMMAND_BLOCK")).isTrue();
        assertThat(SupporterRules.isForbiddenHatMaterial("PURPLE_SHULKER_BOX")).isTrue();
        assertThat(SupporterRules.isForbiddenHatMaterial("CARVED_PUMPKIN")).isFalse();
        assertThat(SupporterRules.isForbiddenHatMaterial("AMETHYST_CLUSTER")).isFalse();

        String plain = PlainTextComponentSerializer.plainText()
                .serialize(SupporterCosmetics.NickColor.GRADIENT_CRYSTAL.format("oLuaLascado"));
        assertThat(plain).isEqualTo("oLuaLascado");

        List<String> titles = List.of(
                SupporterService.TITLE_MAIN,
                SupporterService.TITLE_INFO,
                SupporterService.TITLE_NICK_COLOR,
                SupporterService.TITLE_TITLE,
                SupporterService.TITLE_PARTICLES,
                SupporterService.TITLE_JOIN_EFFECT,
                SupporterService.TITLE_CLAN_COLOR,
                SupporterService.TITLE_BORDER_COLOR,
                ArmorStandPoseService.TITLE_POSES
        );
        assertThat(SupporterCosmetics.BorderColor.DEFAULT.effectiveRgb(true)).isEqualTo(0x6EE7B7);
        assertThat(SupporterCosmetics.BorderColor.DEFAULT.effectiveRgb(false)).isEqualTo(0x7DD3FC);
        assertThat(SupporterCosmetics.BorderColor.AMETHYST.effectiveRgb(true)).isEqualTo(0xC084FC);
        assertThat(titles).allSatisfy(title -> assertThat(title.length())
                .as("GUI title '%s' must fit within %d chars", title, SupporterRules.MAX_GUI_TITLE_LENGTH)
                .isLessThanOrEqualTo(SupporterRules.MAX_GUI_TITLE_LENGTH));

        ServerState state = new ServerState();
        Instant now = Instant.parse("2026-12-29T12:00:00Z");
        state.putSupporter(SupporterRules.computeGrant(null, UUID.randomUUID(), "Zara", null, SupporterTier.MONTHLY, PaymentProvider.MANUAL, null, 30, now));
        state.putSupporter(SupporterRules.computeGrant(null, UUID.randomUUID(), "Bruno", null, SupporterTier.LIFETIME, PaymentProvider.MANUAL, null, 30, now));
        state.putSupporter(SupporterRules.computeGrant(null, UUID.randomUUID(), "Ana", null, SupporterTier.LIFETIME, PaymentProvider.MANUAL, null, 30, now));
        state.putSupporter(SupporterRules.computeGrant(null, UUID.randomUUID(), "Expirado", null, SupporterTier.MONTHLY, PaymentProvider.MANUAL, null, 1, now.minus(5, ChronoUnit.DAYS)));

        assertThat(state.activeSupporters(now))
                .extracting(Supporter::playerName)
                .containsExactly("Ana", "Bruno", "Zara");
    }
}
