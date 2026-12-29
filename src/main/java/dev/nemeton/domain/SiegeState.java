package dev.nemeton.domain;

public enum SiegeState {
    PREPARING,
    ACTIVE,
    COMPLETED,
    CANCELLED;

    public boolean terminal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
