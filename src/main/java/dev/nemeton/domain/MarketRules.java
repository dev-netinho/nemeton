package dev.nemeton.domain;

import java.util.UUID;

public final class MarketRules {
    private MarketRules() {}

    public static void validateCreateListing(int activeSellerListings, int maxPerPlayer, int price, int maxPrice) {
        if (activeSellerListings >= maxPerPlayer) {
            throw new IllegalArgumentException("Você atingiu o limite de " + maxPerPlayer + " anúncios ativos no mercado.");
        }
        if (price <= 0 || price > maxPrice) {
            throw new IllegalArgumentException("O preço deve estar entre 1 e " + maxPrice + ".");
        }
    }

    public static void validatePurchase(MarketListing listing, UUID buyerId, int buyerBalance) {
        if (listing.status() != MarketListing.Status.ACTIVE) {
            throw new IllegalArgumentException("Este anúncio não está mais disponível.");
        }
        if (listing.sellerId().equals(buyerId)) {
            throw new IllegalArgumentException("Você não pode comprar o seu próprio anúncio. Use Meus Anúncios para cancelar.");
        }
        if (buyerBalance < listing.price()) {
            throw new IllegalArgumentException("Você precisa de " + listing.currency().format(listing.price())
                    + " no inventário (possui " + buyerBalance + ").");
        }
    }

    public static int requiredStacksForCurrency(int amount) {
        if (amount <= 0) return 0;
        return (amount + 63) / 64;
    }
}
