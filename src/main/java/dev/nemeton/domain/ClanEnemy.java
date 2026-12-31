package dev.nemeton.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ClanEnemy(UUID clanA, UUID clanB, UUID declaredByClan, Instant createdAt) {
    public ClanEnemy {
        Objects.requireNonNull(clanA);
        Objects.requireNonNull(clanB);
        Objects.requireNonNull(declaredByClan);
        Objects.requireNonNull(createdAt);
        if (clanA.equals(clanB)) {
            throw new IllegalArgumentException("Um clã não pode ser inimigo de si mesmo.");
        }
        if (clanA.compareTo(clanB) > 0) {
            UUID swap = clanA;
            clanA = clanB;
            clanB = swap;
        }
    }

    public static ClanEnemy of(UUID first, UUID second, UUID declaredByClan, Instant createdAt) {
        return new ClanEnemy(first, second, declaredByClan, createdAt);
    }

    public boolean includes(UUID clanId) {
        return clanA.equals(clanId) || clanB.equals(clanId);
    }

    public UUID other(UUID clanId) {
        return clanA.equals(clanId) ? clanB : clanA;
    }
}
