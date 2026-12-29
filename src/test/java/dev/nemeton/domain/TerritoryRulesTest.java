package dev.nemeton.domain;

import dev.nemeton.state.ServerState;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TerritoryRulesTest {

    @Test
    void normalizesCornersComputesExactAreaAndEdgeAdjacency() {
        TerritoryBox first = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 20, 30, 10, 15);
        assertThat(first.minX()).isEqualTo(10);
        assertThat(first.maxX()).isEqualTo(20);
        assertThat(first.minZ()).isEqualTo(15);
        assertThat(first.maxZ()).isEqualTo(30);
        assertThat(first.width()).isEqualTo(11);
        assertThat(first.depth()).isEqualTo(16);
        assertThat(first.area()).isEqualTo(176L);
        assertThat(first.contains("world", 10, 15)).isTrue();
        assertThat(first.contains("world", 20, 30)).isTrue();
        assertThat(first.contains("world", 21, 30)).isFalse();

        TerritoryBox eastTouch = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 21, 20, 30, 28);
        assertThat(first.touchesEdge(eastTouch)).isTrue();
        assertThat(first.overlaps(eastTouch)).isFalse();

        TerritoryBox diagonalCornerOnly = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 21, 31, 30, 40);
        assertThat(first.touchesEdge(diagonalCornerOnly)).isFalse();

        TerritoryBox overlapping = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 20, 20, 30, 28);
        assertThat(first.overlaps(overlapping)).isTrue();
        assertThat(first.touchesEdge(overlapping)).isFalse();
    }

    @Test
    void enforcesBlockBudgetMinimumSizeConnectivityAndProtectionRules() {
        long maxSanctuary = TerritoryRules.sanctuaryMaxBlocks(4);
        assertThat(maxSanctuary).isEqualTo(1024L);

        TerritoryBox tooSmall = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 0, 0, 3, 10);
        assertThatThrownBy(() -> TerritoryRules.validateNewArea(tooSmall, List.of(), maxSanctuary, false, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5×5");

        TerritoryBox base = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 0, 0, 19, 19);
        TerritoryRules.validateNewArea(base, List.of(), maxSanctuary, false, false);

        TerritoryBox disconnected = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 30, 0, 39, 9);
        assertThatThrownBy(() -> TerritoryRules.validateNewArea(disconnected, List.of(base), maxSanctuary, false, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("encostar");

        TerritoryBox overBudget = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 20, 0, 59, 19);
        assertThatThrownBy(() -> TerritoryRules.validateNewArea(overBudget, List.of(base), maxSanctuary, false, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limite");

        TerritoryBox adjacentValid = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 20, 0, 39, 19);
        TerritoryRules.validateNewArea(adjacentValid, List.of(base), maxSanctuary, false, false);

        assertThatThrownBy(() -> TerritoryRules.validateNewArea(adjacentValid, List.of(base), maxSanctuary, true, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sobrepõe");

        assertThatThrownBy(() -> TerritoryRules.validateNewArea(adjacentValid, List.of(base), maxSanctuary, false, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Clareira");

        TerritoryBox bridge = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 40, 0, 49, 19);
        assertThat(TerritoryRules.areConnected(List.of(base, adjacentValid, bridge))).isTrue();
        assertThat(TerritoryRules.areConnected(List.of(base, bridge))).isFalse();
    }

    @Test
    void computesExternalPerimeterOnlyOmittingSharedInteriorEdges() {
        TerritoryBox left = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 0, 0, 9, 9);
        TerritoryBox right = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 10, 0, 19, 9);

        List<TerritoryRules.BorderPoint> points = TerritoryRules.externalPerimeterNear(
                List.of(left, right), "world", 10.0, 5.0, 30);

        assertThat(points).isNotEmpty();
        assertThat(points).noneMatch(p -> Math.abs(p.x() - 9.96) < 0.05 && p.z() > 0.1 && p.z() < 9.9);
        assertThat(points).noneMatch(p -> Math.abs(p.x() - 10.04) < 0.05 && p.z() > 0.1 && p.z() < 9.9);
        assertThat(points).anyMatch(p -> Math.abs(p.x() - 0.04) < 0.05);
        assertThat(points).anyMatch(p -> Math.abs(p.x() - 19.96) < 0.05);
    }

    @Test
    void serverStateIndexesBlockExactSanctuariesAndClanAreasWithoutChunkBleeding() {
        ServerState state = new ServerState();
        UUID owner = UUID.randomUUID();
        TerritoryBox sanctuary = TerritoryBox.ofCorners(UUID.randomUUID(), "world", 100, 100, 109, 109);
        state.addSanctuaryArea(sanctuary, owner);

        assertThat(state.sanctuaryOwnerAt("world", 100, 100)).contains(owner);
        assertThat(state.sanctuaryOwnerAt("world", 109, 109)).contains(owner);
        assertThat(state.sanctuaryOwnerAt("world", 110, 100)).isEmpty();
        assertThat(state.sanctuaryOwnerAt("world", 99, 100)).isEmpty();

        assertThat(state.overlapsAnyTerritory(TerritoryBox.ofCorners(UUID.randomUUID(), "world", 109, 109, 115, 115))).isTrue();
        assertThat(state.overlapsAnyTerritory(TerritoryBox.ofCorners(UUID.randomUUID(), "world", 110, 100, 115, 109))).isFalse();

        state.removeSanctuaryArea(sanctuary.id());
        assertThat(state.sanctuaryOwnerAt("world", 105, 105)).isEmpty();
    }
}
