package dev.nemeton.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CrownRulesTest {

    @Test
    void computesSeasonKeysAndYearRolloverCorrectly() {
        ZoneId zone = ZoneId.of("America/Belem");
        assertThat(CrownRules.seasonKey(Instant.parse("2026-12-29T15:00:00Z"), zone)).isEqualTo("2026-12");
        assertThat(CrownRules.previousSeasonKey("2026-12")).isEqualTo("2026-11");
        assertThat(CrownRules.previousSeasonKey("2027-01")).isEqualTo("2026-12");
    }

    @Test
    void ranksClansByTotalThenTrophyThenBossAndFiltersZeroScores() {
        UUID clanA = UUID.randomUUID();
        UUID clanB = UUID.randomUUID();
        UUID clanC = UUID.randomUUID();
        UUID clanZero = UUID.randomUUID();

        SeasonScore scoreA = new SeasonScore("2026-12", clanA, 80, 100, 0, 60);
        SeasonScore scoreB = new SeasonScore("2026-12", clanB, 140, 100, 0, 0);
        SeasonScore scoreC = new SeasonScore("2026-12", clanC, 200, 100, 75, 0);
        SeasonScore scoreZero = new SeasonScore("2026-12", clanZero, 0, 0, 0, 0);

        List<SeasonScore> ranked = CrownRules.rank(List.of(scoreA, scoreZero, scoreB, scoreC));
        assertThat(ranked).extracting(SeasonScore::clanId).containsExactly(clanC, clanB, clanA);
        assertThat(scoreA.add(10, 100, 75, 0).totalPoints()).isEqualTo(425);
    }

    @Test
    void rotatesWeeklyHighlightBossAcrossAllFourBossesOverFourWeeks() {
        ZoneId zone = ZoneId.of("America/Belem");
        Instant start = Instant.parse("2026-12-29T15:00:00Z");
        Set<BossType> seen = EnumSet.noneOf(BossType.class);
        for (int week = 0; week < 4; week++) {
            seen.add(CrownRules.weeklyHighlightBoss(start.plus(week * 7L, ChronoUnit.DAYS), zone));
        }
        assertThat(seen).containsExactlyInAnyOrder(BossType.values());
    }
}
