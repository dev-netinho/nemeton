package dev.nemeton.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class MarketDelivery {
    public enum Type { PAYMENT, ITEM }

    private final UUID id;
    private final UUID playerId;
    private final Type type;
    private final MarketCurrency currency;
    private final int currencyAmount;
    private final String itemData;
    private final String summary;
    private final boolean claimed;
    private final Instant createdAt;

    public MarketDelivery(UUID id, UUID playerId, Type type, MarketCurrency currency, int currencyAmount,
                          String itemData, String summary, boolean claimed, Instant createdAt) {
        this.id = Objects.requireNonNull(id);
        this.playerId = Objects.requireNonNull(playerId);
        this.type = Objects.requireNonNull(type);
        this.currency = currency;
        this.currencyAmount = currencyAmount;
        this.itemData = itemData;
        this.summary = Objects.requireNonNull(summary);
        this.claimed = claimed;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public UUID id() { return id; }
    public UUID playerId() { return playerId; }
    public Type type() { return type; }
    public MarketCurrency currency() { return currency; }
    public int currencyAmount() { return currencyAmount; }
    public String itemData() { return itemData; }
    public String summary() { return summary; }
    public boolean claimed() { return claimed; }
    public Instant createdAt() { return createdAt; }
}
