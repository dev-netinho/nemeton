package dev.nemeton.integration;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector2;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.domains.DefaultDomain;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.RegionGroup;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.ProtectedPolygonalRegion;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import dev.nemeton.config.Settings;
import dev.nemeton.domain.TerritoryBox;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

public final class RegionGateway {
    private static final Pattern LEGACY_CHUNK_REGION = Pattern.compile("^(sanctuary_[0-9a-f]{8}_-?\\d+_-?\\d+|clan_-?\\d+_-?\\d+)$");

    private final Settings settings;
    public RegionGateway(Settings settings) { this.settings = settings; }

    public void ensureNemeton() {
        World world = Bukkit.getWorld(settings.hub().world());
        if (world == null) return;
        int radius = settings.hub().radius();
        List<BlockVector2> points = new ArrayList<>();
        for (int index = 0; index < 32; index++) {
            double angle = Math.PI * 2 * index / 32.0;
            points.add(BlockVector2.at(
                    (int) Math.round(settings.hub().centerX() + Math.cos(angle) * radius),
                    (int) Math.round(settings.hub().centerZ() + Math.sin(angle) * radius)));
        }
        RegionManager manager = manager(world);
        ProtectedRegion previous = manager.getRegion("nemeton_hub");
        ProtectedPolygonalRegion region = new ProtectedPolygonalRegion(
                "nemeton_hub", points, world.getMinHeight(), world.getMaxHeight());
        region.setPriority(100);
        region.setFlag(Flags.BUILD, StateFlag.State.DENY);
        region.setFlag(Flags.BUILD.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
        region.setFlag(Flags.USE, StateFlag.State.ALLOW);
        region.setFlag(Flags.CHEST_ACCESS, StateFlag.State.DENY);
        region.setFlag(Flags.PVP, StateFlag.State.DENY);
        region.setFlag(Flags.TNT, StateFlag.State.DENY);
        region.setFlag(Flags.CREEPER_EXPLOSION, StateFlag.State.DENY);
        region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.DENY);
        region.setFlag(Flags.GHAST_FIREBALL, StateFlag.State.DENY);
        region.setFlag(Flags.WITHER_DAMAGE, StateFlag.State.DENY);
        region.setFlag(Flags.ENDERDRAGON_BLOCK_DAMAGE, StateFlag.State.DENY);
        region.setFlag(Flags.BREEZE_WIND_CHARGE, StateFlag.State.DENY);
        region.setFlag(Flags.WIND_CHARGE_BURST, StateFlag.State.DENY);
        region.setFlag(Flags.MOB_DAMAGE, StateFlag.State.DENY);
        region.setFlag(Flags.MOB_SPAWNING, StateFlag.State.DENY);
        region.setFlag(Flags.DAMAGE_ANIMALS, StateFlag.State.DENY);
        region.setFlag(Flags.PISTONS, StateFlag.State.DENY);
        region.setFlag(Flags.RESPAWN_ANCHORS, StateFlag.State.DENY);
        region.setFlag(Flags.LIGHTER, StateFlag.State.DENY);
        region.setFlag(Flags.FIRE_SPREAD, StateFlag.State.DENY);
        region.setFlag(Flags.LAVA_FIRE, StateFlag.State.DENY);
        region.setFlag(Flags.WATER_FLOW, StateFlag.State.DENY);
        region.setFlag(Flags.LAVA_FLOW, StateFlag.State.DENY);
        region.setFlag(Flags.ENDER_BUILD, StateFlag.State.DENY);
        region.setFlag(Flags.RAVAGER_RAVAGE, StateFlag.State.DENY);
        region.setFlag(Flags.ENTITY_ITEM_FRAME_DESTROY, StateFlag.State.DENY);
        region.setFlag(Flags.ENTITY_PAINTING_DESTROY, StateFlag.State.DENY);
        region.setFlag(Flags.INVINCIBILITY, StateFlag.State.ALLOW);
        region.setFlag(Flags.FALL_DAMAGE, StateFlag.State.DENY);
        region.setFlag(Flags.HUNGER_DRAIN, StateFlag.State.DENY);
        if (previous != null) {
            region.setOwners(previous.getOwners());
            region.setMembers(previous.getMembers());
        }
        manager.removeRegion("nemeton_hub");
        manager.addRegion(region);
    }

    public void cleanupLegacyChunkRegions() {
        World world = Bukkit.getWorld(settings.hub().world());
        if (world == null) return;
        RegionManager manager = manager(world);
        List<String> stale = manager.getRegions().keySet().stream()
                .filter(id -> LEGACY_CHUNK_REGION.matcher(id).matches())
                .toList();
        stale.forEach(manager::removeRegion);
    }

    public void createSanctuaryArea(TerritoryBox area, UUID owner, Collection<UUID> trusted) {
        ProtectedCuboidRegion region = areaRegion(sanctuaryRegionId(owner, area), area, 50);
        DefaultDomain owners = new DefaultDomain();
        owners.addPlayer(owner);
        region.setOwners(owners);
        DefaultDomain members = new DefaultDomain();
        trusted.forEach(members::addPlayer);
        region.setMembers(members);
        region.setFlag(Flags.ENTRY, StateFlag.State.DENY);
        region.setFlag(Flags.ENTRY.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
        region.setFlag(Flags.ENTRY_DENY_MESSAGE, "§cEste Santuário é privado. Peça /santuario confiar ao dono.");
        region.setFlag(Flags.CHEST_ACCESS, StateFlag.State.DENY);
        region.setFlag(Flags.CHEST_ACCESS.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
        region.setFlag(Flags.USE, StateFlag.State.DENY);
        region.setFlag(Flags.USE.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
        region.setFlag(Flags.ENDERPEARL, StateFlag.State.DENY);
        region.setFlag(Flags.ENDERPEARL.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
        region.setFlag(Flags.CHORUS_TELEPORT, StateFlag.State.DENY);
        region.setFlag(Flags.CHORUS_TELEPORT.getRegionGroupFlag(), RegionGroup.NON_MEMBERS);
        region.setFlag(Flags.PISTONS, StateFlag.State.DENY);
        region.setFlag(Flags.PVP, StateFlag.State.DENY);
        region.setFlag(Flags.TNT, StateFlag.State.DENY);
        region.setFlag(Flags.CREEPER_EXPLOSION, StateFlag.State.DENY);
        region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.DENY);
        manager(area).addRegion(region);
    }

    public void createClanArea(TerritoryBox area, Collection<UUID> members) {
        ProtectedCuboidRegion region = areaRegion(clanRegionId(area), area, 10);
        DefaultDomain domain = new DefaultDomain();
        members.forEach(domain::addPlayer);
        region.setMembers(domain);
        region.setFlag(Flags.PVP, StateFlag.State.ALLOW);
        region.setFlag(Flags.TNT, StateFlag.State.DENY);
        region.setFlag(Flags.CREEPER_EXPLOSION, StateFlag.State.DENY);
        region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.DENY);
        manager(area).addRegion(region);
    }

    public void syncClanMembers(Collection<TerritoryBox> areas, Collection<UUID> members) {
        for (TerritoryBox area : areas) {
            ProtectedRegion region = manager(area).getRegion(clanRegionId(area));
            if (region != null) {
                DefaultDomain domain = new DefaultDomain();
                members.forEach(domain::addPlayer);
                region.setMembers(domain);
            }
        }
    }

    public void createRaidOverlay(UUID raidId, Collection<TerritoryBox> areas, Collection<UUID> participants) {
        for (TerritoryBox area : areas) {
            ProtectedCuboidRegion region = areaRegion(raidRegionId(raidId, area), area, 20);
            DefaultDomain members = new DefaultDomain();
            participants.forEach(members::addPlayer);
            region.setMembers(members);
            region.setFlag(Flags.BUILD, StateFlag.State.ALLOW);
            region.setFlag(Flags.PVP, StateFlag.State.ALLOW);
            region.setFlag(Flags.TNT, StateFlag.State.ALLOW);
            region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.ALLOW);
            manager(area).addRegion(region);
        }
    }

    public void removeRaidOverlay(UUID raidId, Collection<TerritoryBox> areas) {
        areas.forEach(area -> manager(area).removeRegion(raidRegionId(raidId, area)));
    }

    public void createSiegeOverlay(UUID siegeId, Collection<TerritoryBox> areas) {
        for (TerritoryBox area : areas) {
            ProtectedCuboidRegion region = areaRegion(siegeRegionId(siegeId, area), area, 25);
            region.setFlag(Flags.PVP, StateFlag.State.ALLOW);
            region.setFlag(Flags.TNT, StateFlag.State.ALLOW);
            region.setFlag(Flags.CREEPER_EXPLOSION, StateFlag.State.ALLOW);
            region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.ALLOW);
            region.setFlag(Flags.CHEST_ACCESS, StateFlag.State.ALLOW);
            region.setFlag(Flags.USE, StateFlag.State.ALLOW);
            manager(area).addRegion(region);
        }
    }

    public void removeSiegeOverlay(UUID siegeId, Collection<TerritoryBox> areas) {
        areas.forEach(area -> manager(area).removeRegion(siegeRegionId(siegeId, area)));
    }

    public void removeClanArea(TerritoryBox area) {
        manager(area).removeRegion(clanRegionId(area));
    }

    public void removeSanctuaryArea(TerritoryBox area, UUID owner) {
        manager(area).removeRegion(sanctuaryRegionId(owner, area));
    }

    private ProtectedCuboidRegion areaRegion(String id, TerritoryBox area, int priority) {
        World world = requireWorld(area.world());
        ProtectedCuboidRegion region = new ProtectedCuboidRegion(
                id,
                BlockVector3.at(area.minX(), world.getMinHeight(), area.minZ()),
                BlockVector3.at(area.maxX(), world.getMaxHeight(), area.maxZ()));
        region.setPriority(priority);
        return region;
    }

    private RegionManager manager(TerritoryBox area) { return manager(requireWorld(area.world())); }
    private RegionManager manager(World world) { return WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(world)); }
    private World requireWorld(String name) { World world = Bukkit.getWorld(name); if (world == null) throw new IllegalStateException("Mundo não carregado: " + name); return world; }
    private String sanctuaryRegionId(UUID owner, TerritoryBox area) { return "sanctuary_area_" + owner.toString().substring(0, 8) + "_" + area.shortId(); }
    private String clanRegionId(TerritoryBox area) { return "clan_area_" + area.shortId(); }
    private String raidRegionId(UUID raid, TerritoryBox area) { return "raid_" + raid.toString().substring(0, 8) + "_" + area.shortId(); }
    private String siegeRegionId(UUID siege, TerritoryBox area) { return "siege_" + siege.toString().substring(0, 8) + "_" + area.shortId(); }
}
