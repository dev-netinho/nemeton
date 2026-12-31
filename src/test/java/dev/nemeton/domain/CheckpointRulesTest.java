package dev.nemeton.domain;

import dev.nemeton.service.CheckpointService;
import dev.nemeton.state.ServerState;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CheckpointRulesTest {

    @Test
    void validatesCheckpointNamesBetweenOneAndTwentySafeCharacters() {
        assertThat(CheckpointRules.validateAndNormalizeName("casa")).isEqualTo("casa");
        assertThat(CheckpointRules.validateAndNormalizeName("  Base_Norte-01  ")).isEqualTo("Base_Norte-01");
        assertThat(CheckpointRules.normalizeKey("Mina_Sul")).isEqualTo("mina_sul");
        assertThat(CheckpointRules.validateAndNormalizeName("a".repeat(20))).hasSize(20);

        assertThatThrownBy(() -> CheckpointRules.validateAndNormalizeName(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CheckpointRules.validateAndNormalizeName("   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CheckpointRules.validateAndNormalizeName("a".repeat(21)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CheckpointRules.validateAndNormalizeName("minha casa"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CheckpointRules.validateAndNormalizeName("base!@#"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void enforcesEqualFiveCheckpointLimitWhileAllowingOverwriteOfExistingName() {
        assertThat(CheckpointRules.canSaveCheckpoint(0, false, 5)).isTrue();
        assertThat(CheckpointRules.canSaveCheckpoint(4, false, 5)).isTrue();
        assertThat(CheckpointRules.canSaveCheckpoint(5, false, 5)).isFalse();
        assertThat(CheckpointRules.canSaveCheckpoint(5, true, 5)).isTrue();

        assertThatThrownBy(() -> CheckpointRules.ensureCanSaveCheckpoint(5, false, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5");
        CheckpointRules.ensureCanSaveCheckpoint(5, true, 5);
    }

    @Test
    void allowsOverworldNetherAndTheEndOnly() {
        assertThat(CheckpointRules.isAllowedEnvironment(World.Environment.NORMAL)).isTrue();
        assertThat(CheckpointRules.isAllowedEnvironment(World.Environment.NETHER)).isTrue();
        assertThat(CheckpointRules.isAllowedEnvironment(World.Environment.THE_END)).isTrue();
        assertThat(CheckpointRules.isAllowedEnvironment(World.Environment.CUSTOM)).isFalse();
        assertThat(CheckpointRules.isAllowedEnvironment(null)).isFalse();

        assertThat(CheckpointRules.dimensionLabel(World.Environment.NORMAL)).isEqualTo("Overworld");
        assertThat(CheckpointRules.dimensionLabel(World.Environment.NETHER)).isEqualTo("Nether");
        assertThat(CheckpointRules.dimensionLabel(World.Environment.THE_END)).isEqualTo("The End");
    }

    @Test
    void blocksCheckpointsAndTpaDuringCombatSiegeRaidForeignTerritoryOrUnsafeDestination() {
        assertThat(CheckpointRules.canMarkCheckpoint(false, false, true, true)).isTrue();
        assertThat(CheckpointRules.canMarkCheckpoint(true, false, true, true)).isFalse();
        assertThat(CheckpointRules.canMarkCheckpoint(false, true, true, true)).isFalse();
        assertThat(CheckpointRules.canMarkCheckpoint(false, false, false, true)).isFalse();
        assertThat(CheckpointRules.canMarkCheckpoint(false, false, true, false)).isFalse();

        assertThat(CheckpointRules.canTeleportToCheckpoint(false, false, false, true, true, true)).isTrue();
        assertThat(CheckpointRules.canTeleportToCheckpoint(true, false, false, true, true, true)).isFalse();
        assertThat(CheckpointRules.canTeleportToCheckpoint(false, true, false, true, true, true)).isFalse();
        assertThat(CheckpointRules.canTeleportToCheckpoint(false, false, true, true, true, true)).isFalse();
        assertThat(CheckpointRules.canTeleportToCheckpoint(false, false, false, false, true, true)).isFalse();
        assertThat(CheckpointRules.canTeleportToCheckpoint(false, false, false, true, false, true)).isFalse();
        assertThat(CheckpointRules.canTeleportToCheckpoint(false, false, false, true, true, false)).isFalse();

        assertThat(CheckpointRules.canUseTpa(false, false, false, false, true, true, true)).isTrue();
        assertThat(CheckpointRules.canUseTpa(true, false, false, false, true, true, true)).isFalse();
        assertThat(CheckpointRules.canUseTpa(false, true, false, false, true, true, true)).isFalse();
        assertThat(CheckpointRules.canUseTpa(false, false, true, false, true, true, true)).isFalse();
        assertThat(CheckpointRules.canUseTpa(false, false, false, true, true, true, true)).isFalse();
        assertThat(CheckpointRules.canUseTpa(false, false, false, false, false, true, true)).isFalse();
        assertThat(CheckpointRules.canUseTpa(false, false, false, false, true, false, true)).isFalse();
        assertThat(CheckpointRules.canUseTpa(false, false, false, false, true, true, false)).isFalse();
    }

    @Test
    void keepsGuiTitlesWithinTwentySixCharactersAndCachesCheckpointsInServerState() {
        List<String> titles = List.of(
                CheckpointService.TITLE_CHECKPOINTS,
                CheckpointService.TITLE_CONFIRM_DELETE,
                CheckpointService.TITLE_TPA_PICKER,
                CheckpointService.TITLE_TPAHERE_PICKER
        );
        assertThat(titles).allSatisfy(title -> assertThat(title.length())
                .as("GUI title '%s' must fit within %d chars", title, CheckpointRules.MAX_GUI_TITLE_LENGTH)
                .isLessThanOrEqualTo(CheckpointRules.MAX_GUI_TITLE_LENGTH));

        ServerState state = new ServerState();
        UUID player = UUID.randomUUID();
        Instant t1 = Instant.parse("2026-12-30T10:00:00Z");
        Instant t2 = Instant.parse("2026-12-30T11:00:00Z");
        Instant t3 = Instant.parse("2026-12-30T12:00:00Z");

        PlayerCheckpoint casa = PlayerCheckpoint.create(player, "Casa", "world", 10.5, 72.0, 20.5, 0f, 0f, null, t1);
        PlayerCheckpoint nether = PlayerCheckpoint.create(player, "Fortaleza", "world_nether", 50.5, 64.0, -30.5, 90f, 0f, null, t2);
        state.putCheckpoint(nether);
        state.putCheckpoint(casa);

        assertThat(state.checkpointCount(player)).isEqualTo(2);
        assertThat(state.checkpointsOf(player)).extracting(PlayerCheckpoint::displayName).containsExactly("Casa", "Fortaleza");
        assertThat(state.checkpoint(player, "CASA")).contains(casa);

        PlayerCheckpoint casaMoved = PlayerCheckpoint.create(player, "CASA", "world_the_end", 0.5, 65.0, 0.5, 180f, 0f, casa.createdAt(), t3);
        state.putCheckpoint(casaMoved);
        assertThat(state.checkpointCount(player)).isEqualTo(2);
        assertThat(state.checkpoint(player, "casa")).contains(casaMoved);

        assertThat(state.removeCheckpoint(player, "Fortaleza")).contains(nether);
        assertThat(state.checkpointCount(player)).isEqualTo(1);
    }
}
