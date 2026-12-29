package dev.nemeton.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record SeasonChampion(
        String seasonKey,
        UUID clanId,
        String clanName,
        String clanTag,
        int totalPoints,
        List<String> memberNames,
        Instant crownedAt
) {
    public SeasonChampion {
        Objects.requireNonNull(seasonKey);
        Objects.requireNonNull(clanName);
        Objects.requireNonNull(clanTag);
        memberNames = List.copyOf(memberNames);
        Objects.requireNonNull(crownedAt);
    }
}
