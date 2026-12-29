package dev.nemeton.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public final class Siege {
    private final UUID id;
    private final UUID defenderClanId;
    private final UUID attackerId;
    private final String attackerName;
    private final UUID attackerClanId;
    private final String originWorld;
    private final int originX;
    private final int originY;
    private final int originZ;
    private final Instant declaredAt;
    private final Instant activeAt;
    private final Instant endsAt;
    private final Instant shieldUntil;
    private SiegeState state;
    private int breaches;
    private int cofferLooted;

    public Siege(UUID id, UUID defenderClanId, UUID attackerId, String attackerName, UUID attackerClanId,
                 SiegeState state, String originWorld, int originX, int originY, int originZ,
                 Instant declaredAt, Instant activeAt, Instant endsAt, Instant shieldUntil,
                 int breaches, int cofferLooted) {
        this.id = id;
        this.defenderClanId = defenderClanId;
        this.attackerId = attackerId;
        this.attackerName = attackerName;
        this.attackerClanId = attackerClanId;
        this.state = state;
        this.originWorld = originWorld;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.declaredAt = declaredAt;
        this.activeAt = activeAt;
        this.endsAt = endsAt;
        this.shieldUntil = shieldUntil;
        this.breaches = breaches;
        this.cofferLooted = cofferLooted;
    }

    public UUID id() { return id; }
    public UUID defenderClanId() { return defenderClanId; }
    public UUID attackerId() { return attackerId; }
    public String attackerName() { return attackerName; }
    public UUID attackerClanId() { return attackerClanId; }
    public SiegeState state() { return state; }
    public String originWorld() { return originWorld; }
    public int originX() { return originX; }
    public int originY() { return originY; }
    public int originZ() { return originZ; }
    public Instant declaredAt() { return declaredAt; }
    public Instant activeAt() { return activeAt; }
    public Instant endsAt() { return endsAt; }
    public Instant shieldUntil() { return shieldUntil; }
    public int breaches() { return breaches; }
    public int cofferLooted() { return cofferLooted; }

    public void activate() {
        if (state != SiegeState.PREPARING) throw new IllegalStateException("Cerco não está em preparo.");
        this.state = SiegeState.ACTIVE;
    }

    public void complete() {
        if (state.terminal()) return;
        this.state = SiegeState.COMPLETED;
    }

    public void cancel() {
        if (state.terminal()) return;
        this.state = SiegeState.CANCELLED;
    }

    public void recordBreach() {
        this.breaches++;
    }

    public void recordCofferLoot(int diamonds) {
        this.cofferLooted += Math.max(0, diamonds);
    }

    public long secondsUntilActive(Instant now) {
        return Math.max(0L, Duration.between(now, activeAt).getSeconds());
    }

    public long secondsUntilEnd(Instant now) {
        return Math.max(0L, Duration.between(now, endsAt).getSeconds());
    }
}
