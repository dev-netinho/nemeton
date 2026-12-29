package dev.nemeton.domain;

import java.util.Objects;
import java.util.UUID;

public record SeasonScore(
        String seasonKey,
        UUID clanId,
        int trophyPoints,
        int bossPoints,
        int siegePoints,
        int defensePoints
) {
    public SeasonScore {
        Objects.requireNonNull(seasonKey);
        Objects.requireNonNull(clanId);
    }

    public int totalPoints() {
        return trophyPoints + bossPoints + siegePoints + defensePoints;
    }

    public SeasonScore add(int trophyDelta, int bossDelta, int siegeDelta, int defenseDelta) {
        return new SeasonScore(
                seasonKey,
                clanId,
                trophyPoints + trophyDelta,
                bossPoints + bossDelta,
                siegePoints + siegeDelta,
                defensePoints + defenseDelta);
    }
}
