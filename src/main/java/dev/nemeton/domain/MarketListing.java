package dev.nemeton.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class MarketListing {
    public enum Status { ACTIVE, SOLD, CANCELLED }

    private final UUID id;
    private final UUID sellerId;
    private final String sellerName;
    private final String itemData;
    private final String itemMaterial;
    private final String itemName;
    private final int itemAmount;
    private final MarketCurrency currency;
    private final int price;
    private final Status status;
    private final UUID buyerId;
    private final String buyerName;
    private final Instant createdAt;
    private final Instant soldAt;

    public MarketListing(UUID id, UUID sellerId, String sellerName, String itemData, String itemMaterial,
                         String itemName, int itemAmount, MarketCurrency currency, int price, Status status,
                         UUID buyerId, String buyerName, Instant createdAt, Instant soldAt) {
        this.id = Objects.requireNonNull(id);
        this.sellerId = Objects.requireNonNull(sellerId);
        this.sellerName = Objects.requireNonNull(sellerName);
        this.itemData = Objects.requireNonNull(itemData);
        this.itemMaterial = Objects.requireNonNull(itemMaterial);
        this.itemName = Objects.requireNonNull(itemName);
        this.itemAmount = itemAmount;
        this.currency = Objects.requireNonNull(currency);
        this.price = price;
        this.status = Objects.requireNonNull(status);
        this.buyerId = buyerId;
        this.buyerName = buyerName;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.soldAt = soldAt;
    }

    public UUID id() { return id; }
    public UUID sellerId() { return sellerId; }
    public String sellerName() { return sellerName; }
    public String itemData() { return itemData; }
    public String itemMaterial() { return itemMaterial; }
    public String itemName() { return itemName; }
    public int itemAmount() { return itemAmount; }
    public MarketCurrency currency() { return currency; }
    public int price() { return price; }
    public Status status() { return status; }
    public UUID buyerId() { return buyerId; }
    public String buyerName() { return buyerName; }
    public Instant createdAt() { return createdAt; }
    public Instant soldAt() { return soldAt; }
}
