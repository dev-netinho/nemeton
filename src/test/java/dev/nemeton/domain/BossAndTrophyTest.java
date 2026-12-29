package dev.nemeton.domain;

import dev.nemeton.state.ServerState;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BossAndTrophyTest {

    @Test
    void bossTypesMapTrophiesAndAliasesCleanly() {
        assertThat(BossType.fromTrophyId("trophy_tidal")).contains(BossType.ELDER_GUARDIAN);
        assertThat(BossType.fromTrophyId("trophy_echo")).contains(BossType.WARDEN);
        assertThat(BossType.fromTrophyId("unknown")).isEmpty();

        assertThat(BossType.parse("elder")).contains(BossType.ELDER_GUARDIAN);
        assertThat(BossType.parse("warden")).contains(BossType.WARDEN);
        assertThat(BossType.parse("dragao")).contains(BossType.ENDER_DRAGON);
        assertThat(BossType.parse("wither")).contains(BossType.WITHER);
        assertThat(BossType.ELDER_GUARDIAN.dropItemId()).isEqualTo("tidal_eye");
        assertThat(BossType.WARDEN.dropItemId()).isEqualTo("deep_echo");
    }

    @Test
    void aquaticAndSculkAltarsValidateStrictly() {
        List<String> prismarineRing = List.of(
                "PRISMARINE", "PRISMARINE_BRICKS", "DARK_PRISMARINE", "PRISMARINE",
                "DARK_PRISMARINE", "PRISMARINE_BRICKS", "PRISMARINE", "DARK_PRISMARINE");
        assertThat(BossRitualRules.isAquaticAltar("SEA_LANTERN", prismarineRing)).isTrue();
        assertThat(BossRitualRules.isAquaticAltar("GLOWSTONE", prismarineRing)).isFalse();
        assertThat(BossRitualRules.isAquaticAltar("SEA_LANTERN", List.of("STONE", "PRISMARINE", "PRISMARINE", "PRISMARINE", "PRISMARINE", "PRISMARINE", "PRISMARINE", "PRISMARINE"))).isFalse();

        List<String> validSculkRing = List.of(
                "SCULK", "SCULK", "SCULK", "SCULK",
                "DEEPSLATE_BRICKS", "POLISHED_DEEPSLATE", "DEEPSLATE_BRICKS", "POLISHED_DEEPSLATE");
        assertThat(BossRitualRules.isSculkAltar("SCULK_SHRIEKER", validSculkRing)).isTrue();
        assertThat(BossRitualRules.isSculkAltar("SCULK_SENSOR", validSculkRing)).isTrue();
        assertThat(BossRitualRules.isSculkAltar("SCULK_CATALYST", validSculkRing)).isFalse();

        List<String> tooLittleSculk = List.of(
                "SCULK", "SCULK", "SCULK", "DEEPSLATE_BRICKS",
                "DEEPSLATE_BRICKS", "DEEPSLATE_BRICKS", "DEEPSLATE_BRICKS", "DEEPSLATE_BRICKS");
        assertThat(BossRitualRules.isSculkAltar("SCULK_SHRIEKER", tooLittleSculk)).isFalse();
    }

    @Test
    void serverStateIndexesAndCleansClanTrophiesByPositionAndChunk() {
        ServerState state = new ServerState();
        Clan clan = new Clan(UUID.randomUUID(), "Guardiões", "GDN", UUID.randomUUID());
        ChunkPos chunk = new ChunkPos("world", 10, -5);
        clan.addClaim(chunk);
        state.addClan(clan);

        Instant now = Instant.parse("2026-12-29T12:00:00Z");
        ClanTrophy trophy = new ClanTrophy(
                UUID.randomUUID(), clan.id(), BossType.WARDEN,
                "world", 165, 70, -72, clan.owner(), now, now);
        state.addTrophy(trophy);

        assertThat(state.trophyAt("world", 165, 70, -72)).contains(trophy);
        assertThat(state.trophiesOfClan(clan.id())).containsExactly(trophy);
        assertThat(state.trophiesInChunk(chunk)).containsExactly(trophy);

        state.removeClan(clan.id());
        assertThat(state.trophyAt("world", 165, 70, -72)).isEmpty();
        assertThat(state.trophiesInChunk(chunk)).isEmpty();
    }
}
