package dev.nemeton.domain;

import java.util.Locale;
import java.util.Optional;

public enum MarketCurrency {
    EMERALD("Esmeralda", "Esmeraldas", "§a"),
    DIAMOND("Diamante", "Diamantes", "§b");

    private final String singular;
    private final String plural;
    private final String color;

    MarketCurrency(String singular, String plural, String color) {
        this.singular = singular;
        this.plural = plural;
        this.color = color;
    }

    public String singular() { return singular; }
    public String plural() { return plural; }
    public String color() { return color; }

    public String format(int amount) {
        return amount + " " + (amount == 1 ? singular : plural);
    }

    public String colored(int amount) {
        return color + format(amount);
    }

    public static Optional<MarketCurrency> parse(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        String key = raw.trim().toLowerCase(Locale.ROOT);
        return switch (key) {
            case "e", "em", "emerald", "esmeralda", "esmeraldas" -> Optional.of(EMERALD);
            case "d", "di", "dia", "diamond", "diamante", "diamantes" -> Optional.of(DIAMOND);
            default -> Optional.empty();
        };
    }
}
