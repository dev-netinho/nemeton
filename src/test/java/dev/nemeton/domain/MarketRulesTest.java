package dev.nemeton.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarketRulesTest {

    @Test
    void parsesOnlyPhysicalEmeraldAndDiamondCurrencies() {
        assertThat(MarketCurrency.parse("esmeraldas")).contains(MarketCurrency.EMERALD);
        assertThat(MarketCurrency.parse("Emerald")).contains(MarketCurrency.EMERALD);
        assertThat(MarketCurrency.parse("diamantes")).contains(MarketCurrency.DIAMOND);
        assertThat(MarketCurrency.parse("d")).contains(MarketCurrency.DIAMOND);
        assertThat(MarketCurrency.parse("coins")).isEmpty();
        assertThat(MarketCurrency.parse("ouro")).isEmpty();
        assertThat(MarketCurrency.EMERALD.format(1)).isEqualTo("1 Esmeralda");
        assertThat(MarketCurrency.DIAMOND.format(12)).isEqualTo("12 Diamantes");
    }

    @Test
    void enforcesListingLimitsAndPriceBounds() {
        MarketRules.validateCreateListing(0, 12, 64, 2304);

        assertThatThrownBy(() -> MarketRules.validateCreateListing(12, 12, 10, 2304))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limite");

        assertThatThrownBy(() -> MarketRules.validateCreateListing(0, 12, 0, 2304))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("preço");

        assertThatThrownBy(() -> MarketRules.validateCreateListing(0, 12, 5000, 2304))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("preço");
    }

    @Test
    void validatesPurchasesAgainstSelfBuyStatusAndPhysicalBalance() {
        UUID seller = UUID.randomUUID();
        UUID buyer = UUID.randomUUID();
        MarketListing active = new MarketListing(
                UUID.randomUUID(), seller, "Vendedor", "base64", "DIAMOND_SWORD",
                "Espada", 1, MarketCurrency.EMERALD, 32, MarketListing.Status.ACTIVE,
                null, null, Instant.now(), null);

        MarketRules.validatePurchase(active, buyer, 32);

        assertThatThrownBy(() -> MarketRules.validatePurchase(active, seller, 64))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("próprio");

        assertThatThrownBy(() -> MarketRules.validatePurchase(active, buyer, 31))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32 Esmeraldas");

        MarketListing sold = new MarketListing(
                active.id(), seller, "Vendedor", "base64", "DIAMOND_SWORD",
                "Espada", 1, MarketCurrency.EMERALD, 32, MarketListing.Status.SOLD,
                buyer, "Comprador", Instant.now(), Instant.now());
        assertThatThrownBy(() -> MarketRules.validatePurchase(sold, UUID.randomUUID(), 64))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("disponível");
    }

    @Test
    void computesExactStacksNeededForPhysicalCurrencyDelivery() {
        assertThat(MarketRules.requiredStacksForCurrency(0)).isZero();
        assertThat(MarketRules.requiredStacksForCurrency(1)).isEqualTo(1);
        assertThat(MarketRules.requiredStacksForCurrency(64)).isEqualTo(1);
        assertThat(MarketRules.requiredStacksForCurrency(65)).isEqualTo(2);
        assertThat(MarketRules.requiredStacksForCurrency(129)).isEqualTo(3);
    }
}
