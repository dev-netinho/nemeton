package dev.nemeton.domain;

import java.util.Locale;
import java.util.Optional;

public enum SupporterTier {
    MONTHLY("Mensal (30d)"),
    LIFETIME("Vitalício");

    private final String displayName;

    SupporterTier(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public static Optional<SupporterTier> parse(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "30d", "30", "mensal", "monthly", "mes", "mês" -> Optional.of(MONTHLY);
            case "vitalicio", "vitalício", "lifetime", "perm", "permanente", "eterno" -> Optional.of(LIFETIME);
            default -> Optional.empty();
        };
    }
}
