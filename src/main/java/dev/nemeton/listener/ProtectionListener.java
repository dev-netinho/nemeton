package dev.nemeton.listener;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.DiscordBridge;
import dev.nemeton.service.*;
import dev.nemeton.state.ServerState;
import org.bukkit.Location;
import org.bukkit.block.Container;
import org.bukkit.block.TileState;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class ProtectionListener implements Listener {
    private final ServerState state;
    private final ClaimService claims;
    private final RaidService raids;
    private final SiegeService sieges;
    private final TrophyService trophies;
    private final NemetonPlusService plus;
    private final DiscordBridge discord;
    private final Settings settings;
    private final Map<String, Instant> intrusionCooldown = new ConcurrentHashMap<>();

    public ProtectionListener(ServerState state, ClaimService claims, RaidService raids, SiegeService sieges,
                              TrophyService trophies, NemetonPlusService plus, DiscordBridge discord, Settings settings) {
        this.state = state;
        this.claims = claims;
        this.raids = raids;
        this.sieges = sieges;
        this.trophies = trophies;
        this.plus = plus;
        this.discord = discord;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        ChunkPos chunk = ChunkPos.of(event.getBlock().getChunk());
        Optional<Raid> raid = state.activeRaidAt(chunk);
        if (claims.isHub(event.getBlock().getLocation()) && !canBuildHub(event.getPlayer())) {
            event.setCancelled(true);
            deny(event.getPlayer());
            return;
        }
        if (trophies.handleBreak(event)) {
            return;
        }
        if (!claims.canAccess(event.getPlayer().getUniqueId(), chunk)) {
            event.setCancelled(true);
            if (state.activeSiegeAt(chunk).isPresent()) {
                event.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text("Use TNT ou explosões para romper muralhas no cerco."));
            } else {
                deny(event.getPlayer());
            }
            return;
        }
        if (raid.isPresent()) {
            if (event.getBlock().getState() instanceof TileState) {
                event.setCancelled(true);
                event.getPlayer().sendMessage("§cContêineres e blocos especiais são protegidos durante raids.");
                return;
            }
            raids.recordOriginal(raid.get(), event.getBlock(), event.getBlock().getBlockData().getAsString());
            event.setDropItems(false);
            event.setExpToDrop(0);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (plus.isSiegeCharge(event.getItemInHand())) {
            event.setCancelled(true);
            return;
        }
        if (claims.isHub(event.getBlock().getLocation()) && !canBuildHub(event.getPlayer())) {
            event.setCancelled(true);
            deny(event.getPlayer());
            return;
        }
        if (trophies.handlePlace(event)) {
            return;
        }
        ChunkPos chunk = ChunkPos.of(event.getBlock().getChunk());
        if (!claims.canAccess(event.getPlayer().getUniqueId(), chunk)) {
            event.setCancelled(true);
            deny(event.getPlayer());
            return;
        }
        state.activeRaidAt(chunk).ifPresent(raid -> raids.recordOriginal(raid, event.getBlock(), event.getBlockReplacedState().getBlockData().getAsString()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSiegeChargeUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand = event.getItem();
        if (!plus.isSiegeCharge(hand)) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        Location origin = event.getClickedBlock() != null ? event.getClickedBlock().getLocation() : player.getLocation();
        try {
            sieges.declare(player, origin);
            if (player.getGameMode() != org.bukkit.GameMode.CREATIVE) {
                hand.setAmount(hand.getAmount() - 1);
            }
        } catch (IllegalArgumentException exception) {
            player.sendMessage("§c" + exception.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;
        ChunkPos chunk = ChunkPos.of(event.getClickedBlock().getChunk());
        Optional<Siege> activeSiege = state.activeSiegeAt(chunk);

        if (activeSiege.isPresent()) {
            Optional<Clan> defenderOpt = state.clan(activeSiege.get().defenderClanId());
            if (defenderOpt.isPresent()) {
                Clan.BlockPoint coffer = defenderOpt.get().coffer();
                if (coffer != null
                        && coffer.world().equals(event.getClickedBlock().getWorld().getName())
                        && coffer.x() == event.getClickedBlock().getX()
                        && coffer.y() == event.getClickedBlock().getY()
                        && coffer.z() == event.getClickedBlock().getZ()
                        && !defenderOpt.get().contains(event.getPlayer().getUniqueId())) {
                    event.setCancelled(true);
                    try {
                        sieges.lootCoffer(activeSiege.get(), event.getPlayer());
                    } catch (IllegalArgumentException exception) {
                        event.getPlayer().sendMessage("§c" + exception.getMessage());
                    }
                    return;
                }
            }
            if (event.getClickedBlock().getState() instanceof Container || event.getClickedBlock().getState() instanceof TileState) {
                return;
            }
        }

        if (!claims.canAccess(event.getPlayer().getUniqueId(), chunk)) {
            event.setCancelled(true);
            deny(event.getPlayer());
            return;
        }
        Optional<Raid> currentRaid = state.activeRaidAt(chunk);
        if (currentRaid.isPresent() && event.getClickedBlock().getState() instanceof TileState
                && currentRaid.get().participants().get(event.getPlayer().getUniqueId()) == Raid.Side.ATTACKER) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cOs contêineres do defensor não podem ser saqueados.");
            return;
        }
        state.activeRaidAt(chunk).ifPresent(raid -> state.clan(raid.defenderId()).ifPresent(defender -> {
            Clan.BlockPoint point = defender.coffer();
            if (point != null && point.world().equals(event.getClickedBlock().getWorld().getName())
                    && point.x() == event.getClickedBlock().getX()
                    && point.y() == event.getClickedBlock().getY()
                    && point.z() == event.getClickedBlock().getZ()) {
                event.setCancelled(true);
                try {
                    raids.armCapture(raid.id(), event.getPlayer().getUniqueId());
                    event.getPlayer().sendMessage("§6Captura iniciada. Mantenha a área livre de defensores por três minutos.");
                } catch (IllegalArgumentException e) {
                    event.getPlayer().sendMessage("§c" + e.getMessage());
                }
            }
        }));
    }

    @EventHandler public void onFluid(BlockFromToEvent event) { if (claims.isHub(event.getToBlock().getLocation()) || trophies.isProtectedTrophy(event.getToBlock()) || state.activeRaidAt(ChunkPos.of(event.getToBlock().getChunk())).isPresent()) event.setCancelled(true); }
    @EventHandler public void onSpread(BlockSpreadEvent event) { if (claims.isHub(event.getBlock().getLocation()) || state.activeRaidAt(ChunkPos.of(event.getBlock().getChunk())).isPresent()) event.setCancelled(true); }
    @EventHandler public void onBurn(BlockBurnEvent event) { if (claims.isHub(event.getBlock().getLocation()) || trophies.isProtectedTrophy(event.getBlock())) event.setCancelled(true); }
    @EventHandler public void onIgnite(BlockIgniteEvent event) { if (claims.isHub(event.getBlock().getLocation())) event.setCancelled(true); }
    @EventHandler public void onPiston(BlockPistonExtendEvent event) {
        if (claims.isHub(event.getBlock().getLocation()) || event.getBlocks().stream().anyMatch(block ->
                claims.isHub(block.getLocation()) || claims.isHub(block.getRelative(event.getDirection()).getLocation())
                        || trophies.isProtectedTrophy(block) || trophies.isProtectedTrophy(block.getRelative(event.getDirection()))
                        || state.sanctuaryOwner(ChunkPos.of(block.getRelative(event.getDirection()).getChunk())).isPresent())
                || state.activeRaidAt(ChunkPos.of(event.getBlock().getChunk())).isPresent()) event.setCancelled(true);
    }
    @EventHandler public void onPiston(BlockPistonRetractEvent event) {
        if (claims.isHub(event.getBlock().getLocation()) || event.getBlocks().stream().anyMatch(block ->
                claims.isHub(block.getLocation()) || claims.isHub(block.getRelative(event.getDirection()).getLocation())
                        || trophies.isProtectedTrophy(block) || trophies.isProtectedTrophy(block.getRelative(event.getDirection()))
                        || state.sanctuaryOwner(ChunkPos.of(block.getChunk())).isPresent())
                || state.activeRaidAt(ChunkPos.of(event.getBlock().getChunk())).isPresent()) event.setCancelled(true);
    }
    @EventHandler public void onBucket(PlayerBucketEmptyEvent event) { if ((claims.isHub(event.getBlock().getLocation()) && !canBuildHub(event.getPlayer())) || state.activeRaidAt(ChunkPos.of(event.getBlock().getChunk())).isPresent()) event.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent event) {
        if (claims.isHub(event.getLocation())) {
            event.setCancelled(true);
            return;
        }
        handleExplosionBlocks(event.getLocation(), event.blockList(), () -> event.setYield(0));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplosion(BlockExplodeEvent event) {
        if (claims.isHub(event.getBlock().getLocation())) {
            event.setCancelled(true);
            return;
        }
        handleExplosionBlocks(event.getBlock().getLocation(), event.blockList(), () -> event.setYield(0));
    }

    private void handleExplosionBlocks(Location center, List<org.bukkit.block.Block> blocks, Runnable zeroYield) {
        Set<UUID> touchedSieges = new HashSet<>();
        boolean touchedRaid = false;

        blocks.removeIf(block -> {
            if (claims.isHub(block.getLocation()) || trophies.isProtectedTrophy(block)) return true;
            ChunkPos chunk = ChunkPos.of(block.getChunk());
            if (state.sanctuaryOwner(chunk).isPresent()) return true;

            Optional<Raid> raid = state.activeRaidAt(chunk);
            if (raid.isPresent()) {
                if (block.getState() instanceof TileState) return true;
                raids.recordOriginal(raid.get(), block, block.getBlockData().getAsString());
                return false;
            }

            Optional<Siege> siege = state.activeSiegeAt(chunk);
            if (siege.isPresent()) {
                touchedSieges.add(siege.get().id());
                return block.getState() instanceof TileState;
            }

            return state.clanAt(chunk).isPresent();
        });

        ChunkPos centerChunk = ChunkPos.of(center.getChunk());
        state.activeRaidAt(centerChunk).ifPresent(ignored -> zeroYield.run());
        state.activeSiegeAt(centerChunk).ifPresent(s -> touchedSieges.add(s.id()));

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ChunkPos nearby = new ChunkPos(centerChunk.world(), centerChunk.x() + dx, centerChunk.z() + dz);
                state.activeSiegeAt(nearby).ifPresent(s -> touchedSieges.add(s.id()));
                if (state.activeRaidAt(nearby).isPresent()) touchedRaid = true;
            }
        }
        if (touchedRaid && touchedSieges.isEmpty()) {
            zeroYield.run();
        }
        for (UUID siegeId : touchedSieges) {
            state.siege(siegeId).ifPresent(siege -> sieges.handleReinforcedBlast(siege, center, 3));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChangesBlock(EntityChangeBlockEvent event) {
        if (claims.isHub(event.getBlock().getLocation())
                || trophies.isProtectedTrophy(event.getBlock())
                || state.sanctuaryOwner(ChunkPos.of(event.getBlock().getChunk())).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakEvent event) {
        if (claims.isHub(event.getEntity().getLocation()) || state.sanctuaryOwner(ChunkPos.of(event.getEntity().getLocation().getChunk())).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (claims.isHub(event.getEntity().getLocation())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim) {
            Player attacker = playerDamager(event);
            if (attacker == null) return;
            ChunkPos chunk = ChunkPos.of(victim.getChunk());
            Optional<Raid> raid = state.activeRaidAt(chunk);
            if (raid.isPresent()) {
                Raid.Side victimSide = raid.get().participants().get(victim.getUniqueId());
                Raid.Side attackerSide = raid.get().participants().get(attacker.getUniqueId());
                if (victimSide == null || attackerSide == null || victimSide == attackerSide) {
                    event.setCancelled(true);
                    deny(attacker);
                }
                return;
            }
            if (state.sanctuaryOwner(chunk).isPresent()) {
                event.setCancelled(true);
                attacker.sendActionBar(net.kyori.adventure.text.Component.text("Santuários são zonas seguras contra PvP."));
            }
        } else if (!(event.getEntity() instanceof Monster)) {
            event.setCancelled(state.activeRaidAt(ChunkPos.of(event.getEntity().getChunk())).isPresent());
        }
    }

    @EventHandler
    public void onWitherSpawn(EntitySpawnEvent event) {
        if (event.getEntity() instanceof Wither) {
            ChunkPos chunk = ChunkPos.of(event.getLocation().getChunk());
            if (claims.isHub(event.getLocation()) || state.sanctuaryOwner(chunk).isPresent()) {
                event.setCancelled(true);
            } else if (state.clanAt(chunk).isPresent() && state.activeSiegeAt(chunk).isEmpty()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        state.activeRaidAt(ChunkPos.of(event.getPlayer().getChunk())).filter(r -> raids.participant(r, event.getPlayer().getUniqueId())).ifPresent(raid -> {
            event.setKeepInventory(true);
            event.getDrops().clear();
            event.setKeepLevel(true);
            event.setDroppedExp(0);
            raids.handleDeath(event.getPlayer(), raid);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && claims.isHub(player.getLocation())) {
            event.setCancelled(true);
            player.setFoodLevel(Math.max(player.getFoodLevel(), 18));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null) return;
        ChunkPos to = ChunkPos.of(event.getTo().getChunk());
        Optional<UUID> owner = state.sanctuaryOwner(to);
        if (owner.isPresent() && !state.sanctuaryTrusted(owner.get(), event.getPlayer().getUniqueId())
                && !event.getPlayer().hasPermission("nemeton.admin")) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text("Este Santuário é privado (entrada bloqueada)."));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getChunk().equals(event.getTo().getChunk())) return;
        ChunkPos to = ChunkPos.of(event.getTo().getChunk());
        Optional<UUID> sanctuaryOwner = state.sanctuaryOwner(to);
        if (sanctuaryOwner.isPresent()
                && !state.sanctuaryTrusted(sanctuaryOwner.get(), event.getPlayer().getUniqueId())
                && !event.getPlayer().hasPermission("nemeton.admin")) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text("Este Santuário é privado (entrada bloqueada)."));
            return;
        }
        state.clanAt(to).ifPresent(clan -> {
            if (clan.contains(event.getPlayer().getUniqueId())) return;
            String key = clan.id() + ":" + event.getPlayer().getUniqueId();
            Instant now = Instant.now();
            if (intrusionCooldown.getOrDefault(key, Instant.EPOCH).isAfter(now)) return;
            long cooldownSeconds = Math.max(60L, settings.discord().intrusionCooldown().getSeconds());
            intrusionCooldown.put(key, now.plusSeconds(cooldownSeconds));
            discord.clanMessage(clan, "⚠️ **" + event.getPlayer().getName() + "** entrou no território em `" + to.x() + ", " + to.z() + "`.");
        });
    }

    private void deny(Player player) { player.sendActionBar(net.kyori.adventure.text.Component.text("Este território está protegido.")); }

    private Player playerDamager(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) return player;
        if (event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player player) return player;
        return null;
    }

    private boolean canBuildHub(Player player) { return player.hasPermission("nemeton.builder"); }
}
