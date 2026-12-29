package dev.nemeton.domain;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.WeekFields;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

public final class CrownRules {
    public static final Comparator<SeasonScore> RANK_ORDER = Comparator
            .comparingInt(SeasonScore::totalPoints).reversed()
            .thenComparing(Comparator.comparingInt(SeasonScore::trophyPoints).reversed())
            .thenComparing(Comparator.comparingInt(SeasonScore::bossPoints).reversed())
            .thenComparing(Comparator.comparingInt(SeasonScore::siegePoints).reversed())
            .thenComparing(score -> score.clanId().toString());

    private CrownRules() {}

    public static String seasonKey(Instant instant, ZoneId zone) {
        YearMonth ym = YearMonth.from(instant.atZone(zone));
        return ym.toString();
    }

    public static String previousSeasonKey(String seasonKey) {
        return YearMonth.parse(seasonKey).minusMonths(1).toString();
    }

    public static List<SeasonScore> rank(Collection<SeasonScore> scores) {
        return scores.stream()
                .filter(score -> score.totalPoints() > 0)
                .sorted(RANK_ORDER)
                .toList();
    }

    public static BossType weeklyHighlightBoss(Instant instant, ZoneId zone) {
        ZonedDateTime dt = instant.atZone(zone);
        int week = dt.get(WeekFields.ISO.weekOfWeekBasedYear());
        int year = dt.get(WeekFields.ISO.weekBasedYear());
        int index = Math.floorMod(year * 53 + week, BossType.values().length);
        return BossType.values()[index];
    }
}
