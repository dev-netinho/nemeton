package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.RegionGateway;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import org.bukkit.Location;

import java.util.*;

public final class ClaimService {
    private final ServerState state; private final NemetonRepository repository; private final RegionGateway regions;
    private final ClanService clans; private final Settings settings;
    private AllianceService alliances;
    public ClaimService(ServerState state, NemetonRepository repository, RegionGateway regions, ClanService clans, Settings settings) {
        this.state = state; this.repository = repository; this.regions = regions; this.clans = clans; this.settings = settings;
    }
    public void setAllianceService(AllianceService alliances) { this.alliances = alliances; }
    public void claim(Clan clan, UUID actor, ChunkPos chunk) {
        clans.requireManager(clan, actor); ensureOutsideHub(chunk);
        if (state.clanAt(chunk).isPresent() || state.sanctuaryOwner(chunk).isPresent()) throw new IllegalArgumentException("Este chunk já está protegido.");
        if (clan.claims().size() >= clans.claimLimit(clan)) throw new IllegalArgumentException("O clã atingiu o limite de claims.");
        if (!NemetonRules.isConnected(clan.claims(), chunk)) throw new IllegalArgumentException("O claim deve tocar outro território do clã.");
        repository.addClaim(clan.id(), chunk); clan.addClaim(chunk); state.indexClaim(chunk, clan.id()); regions.createClanClaim(chunk, clans.claimAccessors(clan));
    }
    public void unclaim(Clan clan, UUID actor, ChunkPos chunk) {
        clans.requireManager(clan, actor); if (!clan.claims().contains(chunk)) throw new IllegalArgumentException("Este chunk não pertence ao clã.");
        if (clan.coffer() != null && clan.coffer().world().equals(chunk.world()) && clan.coffer().x() >> 4 == chunk.x() && clan.coffer().z() >> 4 == chunk.z()) throw new IllegalArgumentException("Mova o cofre antes de remover este claim.");
        if (!state.trophiesInChunk(chunk).isEmpty()) throw new IllegalArgumentException("Recolha os Troféus do clã neste chunk antes de remover o claim.");
        Set<ChunkPos> remaining = new HashSet<>(clan.claims()); remaining.remove(chunk);
        if (!connected(remaining)) throw new IllegalArgumentException("Isso dividiria o território do clã.");
        repository.removeClaim(chunk); clan.removeClaim(chunk); state.unindexClaim(chunk); regions.removeClanClaim(chunk);
    }
    public void sanctuary(UUID owner, ChunkPos chunk) {
        ensureOutsideHub(chunk); Set<ChunkPos> existing = state.sanctuariesOf(owner);
        if (existing.size() >= settings.claims().sanctuaryLimit()) throw new IllegalArgumentException("Você atingiu o limite do santuário.");
        if (state.clanAt(chunk).isPresent() || state.sanctuaryOwner(chunk).isPresent()) throw new IllegalArgumentException("Este chunk já está protegido.");
        if (!NemetonRules.isConnected(existing, chunk)) throw new IllegalArgumentException("O santuário deve ser conectado.");
        repository.addSanctuary(owner, chunk); state.addSanctuary(chunk, owner); regions.createSanctuary(chunk, owner, state.sanctuaryTrustedPlayers(owner));
    }
    public void removeSanctuary(UUID owner, ChunkPos chunk) {
        if (!state.sanctuaryOwner(chunk).filter(owner::equals).isPresent()) throw new IllegalArgumentException("Este chunk não é seu santuário.");
        Set<ChunkPos> remaining = state.sanctuariesOf(owner); remaining.remove(chunk); if (!connected(remaining)) throw new IllegalArgumentException("Isso dividiria seu santuário.");
        repository.removeSanctuary(chunk); state.removeSanctuary(chunk); regions.removeSanctuary(chunk, owner);
    }
    public void trust(UUID owner, UUID trusted, boolean add) {
        if (add) { repository.trustSanctuary(owner, trusted); state.trustSanctuary(owner, trusted); }
        else { repository.untrustSanctuary(owner, trusted); state.untrustSanctuary(owner, trusted); }
        for (ChunkPos chunk : state.sanctuariesOf(owner)) regions.createSanctuary(chunk, owner, state.sanctuaryTrustedPlayers(owner));
    }
    public void trustClan(Clan clan, UUID actor, UUID trusted, boolean add) {
        clans.requireManager(clan, actor);
        if (clan.contains(trusted)) throw new IllegalArgumentException("Membros do clã já possuem acesso.");
        if (add) { repository.trustClan(clan.id(), trusted); state.trustClan(clan.id(), trusted); }
        else { repository.untrustClan(clan.id(), trusted); state.untrustClan(clan.id(), trusted); }
        regions.syncClanMembers(clan.claims(), clans.claimAccessors(clan));
    }
    public boolean canAccess(UUID player, ChunkPos chunk) {
        Optional<UUID> sanctuary = state.sanctuaryOwner(chunk); if (sanctuary.isPresent()) return state.sanctuaryTrusted(sanctuary.get(), player);
        Optional<Clan> clan = state.clanAt(chunk);
        if (clan.isEmpty() || clan.get().contains(player) || state.clanTrusted(clan.get().id(), player)
                || state.activeRaidAt(chunk).filter(r -> r.participants().containsKey(player)).isPresent()) return true;
        return alliances != null && state.clanOf(player).map(visitor -> alliances.grantsAccess(clan.get().id(), visitor.id())).orElse(false);
    }
    public boolean isHub(Location location) {
        if (!location.getWorld().getName().equals(settings.hub().world())) return false;
        double dx = location.getX() - settings.hub().centerX(), dz = location.getZ() - settings.hub().centerZ(); return dx * dx + dz * dz <= settings.hub().radius() * settings.hub().radius();
    }
    public Optional<Clan> findNearestClanWithin(Location origin, int maxBlocks) {
        if (origin.getWorld() == null) return Optional.empty();
        String worldName = origin.getWorld().getName();
        double maxDistSq = (double) maxBlocks * maxBlocks;
        Clan best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Clan clan : state.clans()) {
            for (ChunkPos chunk : clan.claims()) {
                if (!chunk.world().equals(worldName)) continue;
                double minX = chunk.x() << 4;
                double maxX = minX + 16.0;
                double minZ = chunk.z() << 4;
                double maxZ = minZ + 16.0;
                double clampedX = Math.max(minX, Math.min(origin.getX(), maxX));
                double clampedZ = Math.max(minZ, Math.min(origin.getZ(), maxZ));
                double dx = origin.getX() - clampedX;
                double dz = origin.getZ() - clampedZ;
                double distSq = dx * dx + dz * dz;
                if (distSq <= maxDistSq && distSq < bestDistSq) {
                    bestDistSq = distSq;
                    best = clan;
                }
            }
        }
        return Optional.ofNullable(best);
    }
    private void ensureOutsideHub(ChunkPos chunk) {
        if (!chunk.world().equals(settings.hub().world())) throw new IllegalArgumentException("Claims só são permitidos no Overworld principal.");
        int centerX = ((int) settings.hub().centerX()) >> 4, centerZ = ((int) settings.hub().centerZ()) >> 4, radius = settings.hub().radius() / 16 + 1;
        if (Math.abs(chunk.x() - centerX) <= radius && Math.abs(chunk.z() - centerZ) <= radius) throw new IllegalArgumentException("Não é possível proteger terreno perto do Nemeton.");
    }
    private boolean connected(Set<ChunkPos> chunks) {
        if (chunks.isEmpty()) return true; Set<ChunkPos> seen = new HashSet<>(); Deque<ChunkPos> queue = new ArrayDeque<>(); queue.add(chunks.iterator().next());
        while (!queue.isEmpty()) { ChunkPos current = queue.remove(); if (!seen.add(current)) continue; chunks.stream().filter(current::adjacentTo).filter(c -> !seen.contains(c)).forEach(queue::add); }
        return seen.size() == chunks.size();
    }
}
