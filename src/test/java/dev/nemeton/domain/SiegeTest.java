package dev.nemeton.domain;

import dev.nemeton.state.ServerState;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SiegeTest {

    @Test
    void obsidianBreaksExactlyOnFifthExplosionHit() {
        SiegeBlastTracker tracker = new SiegeBlastTracker();
        UUID siegeId = UUID.randomUUID();
        SiegeBlastTracker.BlockKey obsidian = new SiegeBlastTracker.BlockKey("world", 100, 64, 200);

        for (int hit = 1; hit <= 4; hit++) {
            SiegeBlastTracker.HitResult res = tracker.recordHit(siegeId, obsidian, 5);
            assertThat(res.broken()).isFalse();
            assertThat(res.hits()).isEqualTo(hit);
            assertThat(tracker.currentHits(siegeId, obsidian)).isEqualTo(hit);
        }

        SiegeBlastTracker.HitResult fifth = tracker.recordHit(siegeId, obsidian, 5);
        assertThat(fifth.broken()).isTrue();
        assertThat(fifth.hits()).isEqualTo(5);
        assertThat(tracker.currentHits(siegeId, obsidian)).isZero();
    }

    @Test
    void cryingObsidianBreaksOnSixthHitAndClearsCleanly() {
        SiegeBlastTracker tracker = new SiegeBlastTracker();
        UUID siegeId = UUID.randomUUID();
        SiegeBlastTracker.BlockKey block = new SiegeBlastTracker.BlockKey("world", 10, 70, 20);

        tracker.recordHit(siegeId, block, 6);
        tracker.recordHit(siegeId, block, 6);
        assertThat(tracker.currentHits(siegeId, block)).isEqualTo(2);

        tracker.clear(siegeId);
        assertThat(tracker.currentHits(siegeId, block)).isZero();
    }

    @Test
    void siegeLifecycleAndTwelveHourShieldTrackCorrectlyInServerState() {
        ServerState state = new ServerState();
        Clan defender = new Clan(UUID.randomUUID(), "Cupeludo", "CUP", UUID.randomUUID());
        ChunkPos claim = new ChunkPos("world", 12, -8);
        defender.addClaim(claim);
        state.addClan(defender);

        Instant now = Instant.parse("2026-12-29T05:00:00Z");
        Instant activeAt = now.plusSeconds(180);
        Instant endsAt = activeAt.plusSeconds(1800);
        Instant shieldUntil = endsAt.plusSeconds(43200);

        Siege siege = new Siege(
                UUID.randomUUID(), defender.id(), UUID.randomUUID(), "Joaozinho", null,
                SiegeState.PREPARING, "world", 192, 70, -128,
                now, activeAt, endsAt, shieldUntil, 0, 0);
        state.addSiege(siege);

        assertThat(state.openSiegeForClan(defender.id())).contains(siege);
        assertThat(state.activeSiegeAt("world", 192, -128)).isEmpty();
        assertThat(siege.secondsUntilActive(now)).isEqualTo(180);

        siege.activate();
        assertThat(state.activeSiegeAt("world", 192, -128)).contains(siege);
        siege.recordBreach();
        siege.recordCofferLoot(12);
        assertThat(siege.breaches()).isEqualTo(1);
        assertThat(siege.cofferLooted()).isEqualTo(12);

        siege.complete();
        state.setSiegeShield(defender.id(), shieldUntil);
        assertThat(state.openSiegeForClan(defender.id())).isEmpty();
        assertThat(state.activeSiegeAt("world", 192, -128)).isEmpty();
        assertThat(state.hasSiegeShield(defender.id(), endsAt.plusSeconds(60))).isTrue();
        assertThat(state.hasSiegeShield(defender.id(), shieldUntil.plusSeconds(1))).isFalse();
    }
}
