package dev.nemeton.state;

import dev.nemeton.domain.*;
import org.bukkit.Location;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class ServerState {
    private final Map<UUID, Clan> clans = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> clanByPlayer = new ConcurrentHashMap<>();
    private final Map<UUID, TerritoryBox> clanAreaById = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> clanIdByAreaId = new ConcurrentHashMap<>();
    private final Map<ChunkPos, Set<UUID>> clanAreaBuckets = new ConcurrentHashMap<>();
    private final Map<UUID, TerritoryBox> sanctuaryAreaById = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> sanctuaryOwnerByAreaId = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> sanctuaryIdsByOwner = new ConcurrentHashMap<>();
    private final Map<ChunkPos, Set<UUID>> sanctuaryAreaBuckets = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> sanctuaryTrust = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> clanTrust = new ConcurrentHashMap<>();
    private final Map<UUID, Raid> raids = new ConcurrentHashMap<>();
    private final Map<UUID, Siege> sieges = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> siegeShields = new ConcurrentHashMap<>();
    private final Map<String, Alliance> alliances = new ConcurrentHashMap<>();
    private final Map<String, ClanEnemy> clanEnemies = new ConcurrentHashMap<>();
    private final Map<UUID, ClanTrophy> trophies = new ConcurrentHashMap<>();
    private final Map<String, UUID> trophyByPosition = new ConcurrentHashMap<>();
    private final Map<UUID, Supporter> supporters = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, PlayerCheckpoint>> checkpointsByPlayer = new ConcurrentHashMap<>();

    public Collection<Clan> clans() { return Collections.unmodifiableCollection(clans.values()); }
    public Collection<Raid> raids() { return Collections.unmodifiableCollection(raids.values()); }
    public Collection<Siege> sieges() { return Collections.unmodifiableCollection(sieges.values()); }
    public Collection<Alliance> alliances() { return Collections.unmodifiableCollection(alliances.values()); }
    public Collection<ClanEnemy> clanEnemies() { return Collections.unmodifiableCollection(clanEnemies.values()); }
    public Collection<ClanTrophy> trophies() { return Collections.unmodifiableCollection(trophies.values()); }
    public Collection<Supporter> supporters() { return Collections.unmodifiableCollection(supporters.values()); }
    public Optional<Supporter> supporter(UUID playerId) { return Optional.ofNullable(supporters.get(playerId)); }
    public Optional<Supporter> activeSupporter(UUID playerId, Instant now) {
        Supporter supporter = supporters.get(playerId);
        return supporter != null && supporter.isActiveAt(now) ? Optional.of(supporter) : Optional.empty();
    }
    public List<Supporter> activeSupporters(Instant now) {
        return supporters.values().stream()
                .filter(s -> s.isActiveAt(now))
                .sorted(Comparator
                        .comparing((Supporter s) -> s.tier() == SupporterTier.LIFETIME ? 0 : 1)
                        .thenComparing(s -> s.playerName().toLowerCase(Locale.ROOT)))
                .toList();
    }
    public void putSupporter(Supporter supporter) { supporters.put(supporter.playerId(), supporter); }
    public void removeSupporter(UUID playerId) { supporters.remove(playerId); }

    public List<PlayerCheckpoint> checkpointsOf(UUID playerId) {
        Map<String, PlayerCheckpoint> map = checkpointsByPlayer.get(playerId);
        if (map == null || map.isEmpty()) return List.of();
        return map.values().stream()
                .sorted(Comparator.comparing(PlayerCheckpoint::createdAt).thenComparing(PlayerCheckpoint::nameLower))
                .toList();
    }

    public Optional<PlayerCheckpoint> checkpoint(UUID playerId, String nameLower) {
        if (playerId == null || nameLower == null) return Optional.empty();
        Map<String, PlayerCheckpoint> map = checkpointsByPlayer.get(playerId);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(nameLower.toLowerCase(Locale.ROOT)));
    }

    public int checkpointCount(UUID playerId) {
        Map<String, PlayerCheckpoint> map = checkpointsByPlayer.get(playerId);
        return map == null ? 0 : map.size();
    }

    public int totalCheckpoints() {
        return checkpointsByPlayer.values().stream().mapToInt(Map::size).sum();
    }

    public void putCheckpoint(PlayerCheckpoint checkpoint) {
        checkpointsByPlayer.computeIfAbsent(checkpoint.playerId(), ignored -> new ConcurrentHashMap<>())
                .put(checkpoint.nameLower(), checkpoint);
    }

    public Optional<PlayerCheckpoint> removeCheckpoint(UUID playerId, String nameLower) {
        Map<String, PlayerCheckpoint> map = checkpointsByPlayer.get(playerId);
        if (map == null) return Optional.empty();
        PlayerCheckpoint removed = map.remove(nameLower.toLowerCase(Locale.ROOT));
        if (map.isEmpty()) checkpointsByPlayer.remove(playerId, map);
        return Optional.ofNullable(removed);
    }

    public List<ClanTrophy> trophiesOfClan(UUID clanId) {
        return trophies.values().stream().filter(t -> t.clanId().equals(clanId)).toList();
    }
    public List<ClanTrophy> trophiesInChunk(ChunkPos chunk) {
        return trophies.values().stream().filter(t -> t.chunkPos().equals(chunk)).toList();
    }
    public List<ClanTrophy> trophiesInArea(TerritoryBox area) {
        return trophies.values().stream().filter(t -> area.contains(t.world(), t.x(), t.z())).toList();
    }
    public Optional<ClanTrophy> trophyAt(String world, int x, int y, int z) {
        UUID id = trophyByPosition.get(ClanTrophy.positionKey(world, x, y, z));
        return id == null ? Optional.empty() : Optional.ofNullable(trophies.get(id));
    }

    public Optional<Clan> clan(UUID id) { return Optional.ofNullable(clans.get(id)); }
    public Optional<Clan> clanOf(UUID player) { return Optional.ofNullable(clanByPlayer.get(player)).flatMap(this::clan); }
    public Optional<Clan> clanByTag(String tag) { return clans.values().stream().filter(c -> c.tag().equalsIgnoreCase(tag)).findFirst(); }

    public Optional<TerritoryBox> clanAreaAt(String world, int x, int z) {
        Set<UUID> ids = clanAreaBuckets.get(new ChunkPos(world, x >> 4, z >> 4));
        if (ids == null || ids.isEmpty()) return Optional.empty();
        for (UUID id : ids) {
            TerritoryBox box = clanAreaById.get(id);
            if (box != null && box.contains(world, x, z)) return Optional.of(box);
        }
        return Optional.empty();
    }

    public Optional<Clan> clanAt(String world, int x, int z) {
        return clanAreaAt(world, x, z)
                .map(box -> clanIdByAreaId.get(box.id()))
                .flatMap(this::clan);
    }

    public Optional<Clan> clanAt(Location location) {
        if (location == null || location.getWorld() == null) return Optional.empty();
        return clanAt(location.getWorld().getName(), location.getBlockX(), location.getBlockZ());
    }

    public Optional<TerritoryBox> sanctuaryAreaAt(String world, int x, int z) {
        Set<UUID> ids = sanctuaryAreaBuckets.get(new ChunkPos(world, x >> 4, z >> 4));
        if (ids == null || ids.isEmpty()) return Optional.empty();
        for (UUID id : ids) {
            TerritoryBox box = sanctuaryAreaById.get(id);
            if (box != null && box.contains(world, x, z)) return Optional.of(box);
        }
        return Optional.empty();
    }

    public Optional<UUID> sanctuaryOwnerAt(String world, int x, int z) {
        return sanctuaryAreaAt(world, x, z).map(box -> sanctuaryOwnerByAreaId.get(box.id()));
    }

    public Optional<UUID> sanctuaryOwnerAt(Location location) {
        if (location == null || location.getWorld() == null) return Optional.empty();
        return sanctuaryOwnerAt(location.getWorld().getName(), location.getBlockX(), location.getBlockZ());
    }

    public List<TerritoryBox> sanctuaryAreasOf(UUID owner) {
        Set<UUID> ids = sanctuaryIdsByOwner.get(owner);
        if (ids == null || ids.isEmpty()) return List.of();
        List<TerritoryBox> found = new ArrayList<>(ids.size());
        for (UUID id : ids) {
            TerritoryBox box = sanctuaryAreaById.get(id);
            if (box != null) found.add(box);
        }
        return found;
    }

    public Map<TerritoryBox, UUID> allSanctuaryAreas() {
        Map<TerritoryBox, UUID> result = new LinkedHashMap<>();
        sanctuaryAreaById.forEach((id, box) -> {
            UUID owner = sanctuaryOwnerByAreaId.get(id);
            if (owner != null) result.put(box, owner);
        });
        return result;
    }

    public boolean overlapsAnyTerritory(TerritoryBox candidate) {
        for (ChunkPos chunk : candidate.touchedChunks()) {
            Set<UUID> sIds = sanctuaryAreaBuckets.get(chunk);
            if (sIds != null) {
                for (UUID id : sIds) {
                    TerritoryBox box = sanctuaryAreaById.get(id);
                    if (box != null && box.overlaps(candidate)) return true;
                }
            }
            Set<UUID> cIds = clanAreaBuckets.get(chunk);
            if (cIds != null) {
                for (UUID id : cIds) {
                    TerritoryBox box = clanAreaById.get(id);
                    if (box != null && box.overlaps(candidate)) return true;
                }
            }
        }
        return false;
    }

    public Set<UUID> sanctuaryTrustedPlayers(UUID owner) { return Set.copyOf(sanctuaryTrust.getOrDefault(owner, Set.of())); }
    public boolean sanctuaryTrusted(UUID owner, UUID player) {
        return owner.equals(player) || sanctuaryTrust.getOrDefault(owner, Set.of()).contains(player);
    }
    public Set<UUID> clanTrustedPlayers(UUID clan) { return Set.copyOf(clanTrust.getOrDefault(clan, Set.of())); }
    public boolean clanTrusted(UUID clan, UUID player) { return clanTrust.getOrDefault(clan, Set.of()).contains(player); }
    public Optional<Raid> raid(UUID id) { return Optional.ofNullable(raids.get(id)); }
    public Optional<Alliance> alliance(UUID first, UUID second) { return Optional.ofNullable(alliances.get(pairKey(first, second))); }
    public List<Alliance> alliancesOf(UUID clanId) {
        return alliances.values().stream().filter(a -> a.includes(clanId)).toList();
    }
    public List<UUID> activeAllyIds(UUID clanId) {
        return alliances.values().stream()
                .filter(a -> a.includes(clanId) && a.status() == Alliance.Status.ACTIVE)
                .map(a -> a.other(clanId))
                .toList();
    }
    public Optional<ClanEnemy> clanEnemy(UUID first, UUID second) {
        return Optional.ofNullable(clanEnemies.get(pairKey(first, second)));
    }
    public boolean areEnemies(UUID first, UUID second) {
        return clanEnemies.containsKey(pairKey(first, second));
    }
    public List<ClanEnemy> enemiesOf(UUID clanId) {
        return clanEnemies.values().stream().filter(e -> e.includes(clanId)).toList();
    }
    public List<UUID> enemyIds(UUID clanId) {
        return clanEnemies.values().stream()
                .filter(e -> e.includes(clanId))
                .map(e -> e.other(clanId))
                .toList();
    }
    public Optional<Raid> activeRaidForClan(UUID clanId) {
        return raids.values().stream().filter(r -> !r.state().terminal() && (r.attackerId().equals(clanId) || r.defenderId().equals(clanId))).findFirst();
    }
    public Optional<Raid> activeRaidAt(String world, int x, int z) {
        return clanAt(world, x, z).flatMap(clan -> raids.values().stream()
                .filter(r -> r.state() == RaidState.ACTIVE && r.defenderId().equals(clan.id())).findFirst());
    }
    public Optional<Raid> activeRaidAt(Location location) {
        if (location == null || location.getWorld() == null) return Optional.empty();
        return activeRaidAt(location.getWorld().getName(), location.getBlockX(), location.getBlockZ());
    }

    public Optional<Siege> siege(UUID id) { return Optional.ofNullable(sieges.get(id)); }
    public Optional<Siege> openSiegeForClan(UUID clanId) {
        return sieges.values().stream()
                .filter(s -> !s.state().terminal() && s.defenderClanId().equals(clanId)).findFirst();
    }
    public Optional<Siege> activeSiegeAt(String world, int x, int z) {
        return clanAt(world, x, z).flatMap(clan -> sieges.values().stream()
                .filter(s -> s.state() == SiegeState.ACTIVE && s.defenderClanId().equals(clan.id())).findFirst());
    }
    public Optional<Siege> activeSiegeAt(Location location) {
        if (location == null || location.getWorld() == null) return Optional.empty();
        return activeSiegeAt(location.getWorld().getName(), location.getBlockX(), location.getBlockZ());
    }
    public Optional<Siege> openSiegeAt(String world, int x, int z) {
        return clanAt(world, x, z).flatMap(clan -> openSiegeForClan(clan.id()));
    }
    public Optional<Siege> openSiegeAt(Location location) {
        if (location == null || location.getWorld() == null) return Optional.empty();
        return openSiegeAt(location.getWorld().getName(), location.getBlockX(), location.getBlockZ());
    }
    public Optional<Instant> siegeShieldUntil(UUID clanId) {
        return Optional.ofNullable(siegeShields.get(clanId));
    }
    public boolean hasSiegeShield(UUID clanId, Instant now) {
        Instant until = siegeShields.get(clanId);
        return until != null && until.isAfter(now);
    }

    public void addClan(Clan clan) {
        clans.put(clan.id(), clan);
        clan.members().keySet().forEach(player -> clanByPlayer.put(player, clan.id()));
        clan.claimAreas().forEach(area -> indexClaimArea(area, clan.id()));
    }
    public void removeClan(UUID clanId) {
        Clan clan = clans.remove(clanId);
        if (clan != null) {
            clan.members().keySet().forEach(clanByPlayer::remove);
            new ArrayList<>(clan.claimAreas()).forEach(area -> unindexClaimArea(area.id()));
            trophiesOfClan(clanId).forEach(t -> removeTrophy(t.id()));
        }
        clanTrust.remove(clanId);
        siegeShields.remove(clanId);
        alliances.values().removeIf(a -> a.includes(clanId));
        clanEnemies.values().removeIf(e -> e.includes(clanId));
    }
    public void indexMember(UUID player, UUID clan) { clanByPlayer.put(player, clan); }
    public void unindexMember(UUID player) { clanByPlayer.remove(player); }

    public void indexClaimArea(TerritoryBox area, UUID clanId) {
        clanAreaById.put(area.id(), area);
        clanIdByAreaId.put(area.id(), clanId);
        for (ChunkPos chunk : area.touchedChunks()) {
            clanAreaBuckets.computeIfAbsent(chunk, ignored -> ConcurrentHashMap.newKeySet()).add(area.id());
        }
    }

    public void unindexClaimArea(UUID areaId) {
        TerritoryBox removed = clanAreaById.remove(areaId);
        clanIdByAreaId.remove(areaId);
        if (removed != null) {
            for (ChunkPos chunk : removed.touchedChunks()) {
                Set<UUID> bucket = clanAreaBuckets.get(chunk);
                if (bucket != null) {
                    bucket.remove(areaId);
                    if (bucket.isEmpty()) clanAreaBuckets.remove(chunk, bucket);
                }
            }
        }
    }

    public void addSanctuaryArea(TerritoryBox area, UUID owner) {
        sanctuaryAreaById.put(area.id(), area);
        sanctuaryOwnerByAreaId.put(area.id(), owner);
        sanctuaryIdsByOwner.computeIfAbsent(owner, ignored -> ConcurrentHashMap.newKeySet()).add(area.id());
        for (ChunkPos chunk : area.touchedChunks()) {
            sanctuaryAreaBuckets.computeIfAbsent(chunk, ignored -> ConcurrentHashMap.newKeySet()).add(area.id());
        }
    }

    public void removeSanctuaryArea(UUID areaId) {
        TerritoryBox removed = sanctuaryAreaById.remove(areaId);
        UUID owner = sanctuaryOwnerByAreaId.remove(areaId);
        if (owner != null) {
            Set<UUID> owned = sanctuaryIdsByOwner.get(owner);
            if (owned != null) owned.remove(areaId);
        }
        if (removed != null) {
            for (ChunkPos chunk : removed.touchedChunks()) {
                Set<UUID> bucket = sanctuaryAreaBuckets.get(chunk);
                if (bucket != null) {
                    bucket.remove(areaId);
                    if (bucket.isEmpty()) sanctuaryAreaBuckets.remove(chunk, bucket);
                }
            }
        }
    }

    public void trustSanctuary(UUID owner, UUID trusted) { sanctuaryTrust.computeIfAbsent(owner, ignored -> ConcurrentHashMap.newKeySet()).add(trusted); }
    public void untrustSanctuary(UUID owner, UUID trusted) { sanctuaryTrust.getOrDefault(owner, Set.of()).remove(trusted); }
    public void trustClan(UUID clan, UUID trusted) { clanTrust.computeIfAbsent(clan, ignored -> ConcurrentHashMap.newKeySet()).add(trusted); }
    public void untrustClan(UUID clan, UUID trusted) { clanTrust.getOrDefault(clan, Set.of()).remove(trusted); }
    public void addRaid(Raid raid) { raids.put(raid.id(), raid); }
    public void addSiege(Siege siege) { sieges.put(siege.id(), siege); }
    public void setSiegeShield(UUID clanId, Instant until) {
        if (until == null) siegeShields.remove(clanId);
        else siegeShields.put(clanId, until);
    }
    public void putAlliance(Alliance alliance) { alliances.put(pairKey(alliance.clanA(), alliance.clanB()), alliance); }
    public void removeAlliance(UUID first, UUID second) { alliances.remove(pairKey(first, second)); }
    public void putClanEnemy(ClanEnemy enemy) { clanEnemies.put(pairKey(enemy.clanA(), enemy.clanB()), enemy); }
    public void removeClanEnemy(UUID first, UUID second) { clanEnemies.remove(pairKey(first, second)); }
    public void addTrophy(ClanTrophy trophy) {
        trophies.put(trophy.id(), trophy);
        trophyByPosition.put(trophy.positionKey(), trophy.id());
    }
    public Optional<ClanTrophy> removeTrophy(UUID id) {
        ClanTrophy removed = trophies.remove(id);
        if (removed != null) trophyByPosition.remove(removed.positionKey());
        return Optional.ofNullable(removed);
    }
    private String pairKey(UUID first, UUID second) { return first.compareTo(second) < 0 ? first + ":" + second : second + ":" + first; }
}
