package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.RegionGateway;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import org.bukkit.Location;

import java.util.*;

public final class ClaimService {
    private final ServerState state;
    private final NemetonRepository repository;
    private final RegionGateway regions;
    private final ClanService clans;
    private final Settings settings;
    private AllianceService alliances;
    private java.util.function.Consumer<Clan> clanVisualRefreshHook = ignored -> {};

    public ClaimService(ServerState state, NemetonRepository repository, RegionGateway regions, ClanService clans, Settings settings) {
        this.state = state;
        this.repository = repository;
        this.regions = regions;
        this.clans = clans;
        this.settings = settings;
    }

    public void setAllianceService(AllianceService alliances) { this.alliances = alliances; }
    public void setClanVisualRefreshHook(java.util.function.Consumer<Clan> hook) { this.clanVisualRefreshHook = Objects.requireNonNull(hook); }

    public long sanctuaryMaxBlocks() {
        return TerritoryRules.sanctuaryMaxBlocks(settings.claims().sanctuaryLimit());
    }

    public long sanctuaryUsedBlocks(UUID owner) {
        return TerritoryRules.totalArea(state.sanctuaryAreasOf(owner));
    }

    public long clanMaxBlocks(Clan clan) {
        return TerritoryRules.clanMaxBlocks(clans.claimLimit(clan));
    }

    public void validateSanctuarySelection(UUID owner, TerritoryBox candidate) {
        ensureOverworld(candidate.world());
        TerritoryRules.validateNewArea(
                candidate,
                state.sanctuaryAreasOf(owner),
                sanctuaryMaxBlocks(),
                state.overlapsAnyTerritory(candidate),
                overlapsHub(candidate));
    }

    public TerritoryBox claimSanctuaryArea(UUID owner, TerritoryBox candidate) {
        validateSanctuarySelection(owner, candidate);
        repository.addSanctuaryArea(owner, candidate);
        state.addSanctuaryArea(candidate, owner);
        regions.createSanctuaryArea(candidate, owner, state.sanctuaryTrustedPlayers(owner));
        return candidate;
    }

    public TerritoryBox removeSanctuaryAreaAt(UUID owner, Location location) {
        if (location == null || location.getWorld() == null) {
            throw new IllegalArgumentException("Localização inválida.");
        }
        TerritoryBox target = state.sanctuaryAreaAt(location.getWorld().getName(), location.getBlockX(), location.getBlockZ())
                .orElseThrow(() -> new IllegalArgumentException("Você não está dentro de uma área do seu santuário."));
        UUID actualOwner = state.sanctuaryOwnerAt(location.getWorld().getName(), location.getBlockX(), location.getBlockZ())
                .orElse(null);
        if (!owner.equals(actualOwner)) {
            throw new IllegalArgumentException("Esta área de santuário não pertence a você.");
        }
        List<TerritoryBox> remaining = state.sanctuaryAreasOf(owner).stream()
                .filter(a -> !a.id().equals(target.id()))
                .toList();
        if (!TerritoryRules.areConnected(remaining)) {
            throw new IllegalArgumentException("Remover esta área dividiria seu santuário em partes desconectadas.");
        }
        repository.removeSanctuaryArea(target.id());
        state.removeSanctuaryArea(target.id());
        regions.removeSanctuaryArea(target, owner);
        return target;
    }

    public void validateClanSelection(Clan clan, UUID actor, TerritoryBox candidate) {
        clans.requireManager(clan, actor);
        ensureOverworld(candidate.world());
        TerritoryRules.validateNewArea(
                candidate,
                clan.claimAreas(),
                clanMaxBlocks(clan),
                state.overlapsAnyTerritory(candidate),
                overlapsHub(candidate));
    }

    public TerritoryBox claimClanArea(Clan clan, UUID actor, TerritoryBox candidate) {
        validateClanSelection(clan, actor, candidate);
        repository.addClaimArea(clan.id(), candidate);
        clan.addClaimArea(candidate);
        state.indexClaimArea(candidate, clan.id());
        regions.createClanArea(candidate, clans.claimAccessors(clan));
        clanVisualRefreshHook.accept(clan);
        return candidate;
    }

    public TerritoryBox removeClanAreaAt(Clan clan, UUID actor, Location location) {
        clans.requireManager(clan, actor);
        if (location == null || location.getWorld() == null) {
            throw new IllegalArgumentException("Localização inválida.");
        }
        TerritoryBox target = state.clanAreaAt(location.getWorld().getName(), location.getBlockX(), location.getBlockZ())
                .orElseThrow(() -> new IllegalArgumentException("Você não está dentro de um território do clã."));
        Optional<Clan> owner = state.clanAt(location);
        if (owner.isEmpty() || !owner.get().id().equals(clan.id())) {
            throw new IllegalArgumentException("Este território não pertence ao seu clã.");
        }
        Clan.BlockPoint coffer = clan.coffer();
        if (coffer != null && target.contains(coffer.world(), coffer.x(), coffer.z())) {
            throw new IllegalArgumentException("Mova o cofre antes de remover esta área.");
        }
        if (!state.trophiesInArea(target).isEmpty()) {
            throw new IllegalArgumentException("Recolha os Troféus do clã nesta área antes de removê-la.");
        }
        List<TerritoryBox> remaining = clan.claimAreas().stream()
                .filter(a -> !a.id().equals(target.id()))
                .toList();
        if (!TerritoryRules.areConnected(remaining)) {
            throw new IllegalArgumentException("Isso dividiria o território do clã em partes desconectadas.");
        }
        repository.removeClaimArea(target.id());
        clan.removeClaimArea(target.id());
        state.unindexClaimArea(target.id());
        regions.removeClanArea(target);
        clanVisualRefreshHook.accept(clan);
        return target;
    }

    public void trust(UUID owner, UUID trusted, boolean add) {
        if (add) {
            repository.trustSanctuary(owner, trusted);
            state.trustSanctuary(owner, trusted);
        } else {
            repository.untrustSanctuary(owner, trusted);
            state.untrustSanctuary(owner, trusted);
        }
        for (TerritoryBox area : state.sanctuaryAreasOf(owner)) {
            regions.createSanctuaryArea(area, owner, state.sanctuaryTrustedPlayers(owner));
        }
    }

    public void trustClan(Clan clan, UUID actor, UUID trusted, boolean add) {
        clans.requireManager(clan, actor);
        if (clan.contains(trusted)) throw new IllegalArgumentException("Membros do clã já possuem acesso.");
        if (add) {
            repository.trustClan(clan.id(), trusted);
            state.trustClan(clan.id(), trusted);
        } else {
            repository.untrustClan(clan.id(), trusted);
            state.untrustClan(clan.id(), trusted);
        }
        regions.syncClanMembers(clan.claimAreas(), clans.claimAccessors(clan));
    }

    public boolean canAccess(UUID player, Location location) {
        if (location == null || location.getWorld() == null) return true;
        return canAccess(player, location.getWorld().getName(), location.getBlockX(), location.getBlockZ());
    }

    public boolean canAccess(UUID player, String world, int x, int z) {
        Optional<UUID> sanctuary = state.sanctuaryOwnerAt(world, x, z);
        if (sanctuary.isPresent()) return state.sanctuaryTrusted(sanctuary.get(), player);
        Optional<Clan> clan = state.clanAt(world, x, z);
        if (clan.isEmpty() || clan.get().contains(player) || state.clanTrusted(clan.get().id(), player)
                || state.activeRaidAt(world, x, z).filter(r -> r.participants().containsKey(player)).isPresent()) {
            return true;
        }
        return alliances != null && state.clanOf(player)
                .map(visitor -> alliances.grantsAccess(clan.get().id(), visitor.id()))
                .orElse(false);
    }

    public boolean isHub(Location location) {
        if (location == null || location.getWorld() == null) return false;
        if (!location.getWorld().getName().equals(settings.hub().world())) return false;
        double dx = location.getX() - settings.hub().centerX();
        double dz = location.getZ() - settings.hub().centerZ();
        return dx * dx + dz * dz <= settings.hub().radius() * settings.hub().radius();
    }

    public boolean overlapsHub(TerritoryBox area) {
        if (!area.world().equals(settings.hub().world())) return false;
        double safeRadius = settings.hub().radius() + 16.0;
        return area.distanceSquaredTo(settings.hub().centerX(), settings.hub().centerZ()) <= safeRadius * safeRadius;
    }

    public Optional<Clan> findNearestClanWithin(Location origin, int maxBlocks) {
        if (origin == null || origin.getWorld() == null) return Optional.empty();
        String worldName = origin.getWorld().getName();
        double maxDistSq = (double) maxBlocks * maxBlocks;
        Clan best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Clan clan : state.clans()) {
            for (TerritoryBox area : clan.claimAreas()) {
                if (!area.world().equals(worldName)) continue;
                double distSq = area.distanceSquaredTo(origin.getX(), origin.getZ());
                if (distSq <= maxDistSq && distSq < bestDistSq) {
                    bestDistSq = distSq;
                    best = clan;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    private void ensureOverworld(String worldName) {
        if (!worldName.equals(settings.hub().world())) {
            throw new IllegalArgumentException("Demarcações só são permitidas no Overworld principal.");
        }
    }
}
