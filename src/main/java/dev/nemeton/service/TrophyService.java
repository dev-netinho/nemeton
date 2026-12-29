package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.DiscordBridge;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

public final class TrophyService {
    private final JavaPlugin plugin;
    private final Settings settings;
    private final ServerState state;
    private final NemetonRepository repository;
    private final NemetonPlusService plus;
    private final CrownService crown;
    private final DiscordBridge discord;
    private final NamespacedKey hologramKey;

    public TrophyService(JavaPlugin plugin, Settings settings, ServerState state, NemetonRepository repository,
                         NemetonPlusService plus, CrownService crown, DiscordBridge discord) {
        this.plugin = plugin;
        this.settings = settings;
        this.state = state;
        this.repository = repository;
        this.plus = plus;
        this.crown = crown;
        this.discord = discord;
        this.hologramKey = new NamespacedKey(plugin, "trophy_hologram");
    }

    public boolean handlePlace(BlockPlaceEvent event) {
        Optional<BossType> bossOpt = plus.trophyBoss(event.getItemInHand());
        if (bossOpt.isEmpty()) return false;
        Player player = event.getPlayer();
        Block block = event.getBlockPlaced();
        ChunkPos chunk = ChunkPos.of(block.getChunk());
        Optional<Clan> clanOpt = state.clanAt(chunk);
        if (clanOpt.isEmpty()) {
            event.setCancelled(true);
            player.sendMessage("§cTroféus de Boss só podem ser posicionados dentro de um território de Clã!");
            return true;
        }
        Clan clan = clanOpt.get();
        if (!clan.contains(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendMessage("§cVocê só pode posicionar Troféus dentro do território do seu próprio Clã.");
            return true;
        }
        Instant now = Instant.now();
        BossType boss = bossOpt.get();
        ClanTrophy trophy = new ClanTrophy(
                UUID.randomUUID(), clan.id(), boss,
                block.getWorld().getName(), block.getX(), block.getY(), block.getZ(),
                player.getUniqueId(), now, now);
        repository.insertTrophy(trophy);
        state.addTrophy(trophy);
        spawnHologram(trophy, clan);

        player.playSound(block.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.15f);
        block.getWorld().spawnParticle(Particle.END_ROD, block.getLocation().add(0.5, 1.0, 0.5), 25, 0.4, 0.5, 0.4, 0.02);
        player.sendMessage("§6✦ " + boss.trophyName() + " §aposicionado em [" + clan.tag() + "]! Gera §e+"
                + settings.trophies().pointsPerTick() + " pts/h §apara a Coroa da Clareira (roubável em Cerco 24/7).");
        discord.clanMessage(clan, "🏆 **" + player.getName() + "** posicionou **" + boss.trophyName()
                + "** na base do clã em `" + block.getX() + ", " + block.getY() + ", " + block.getZ() + "`!");
        return true;
    }

    public boolean handleBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Optional<ClanTrophy> trophyOpt = state.trophyAt(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        if (trophyOpt.isEmpty()) return false;

        ClanTrophy trophy = trophyOpt.get();
        Player player = event.getPlayer();
        Clan defender = state.clan(trophy.clanId()).orElse(null);
        ChunkPos chunk = ChunkPos.of(block.getChunk());
        Optional<Siege> activeSiege = state.activeSiegeAt(chunk);

        if (activeSiege.isPresent() && (defender == null || !defender.contains(player.getUniqueId()))) {
            event.setDropItems(false);
            event.setExpToDrop(0);
            removeTrophyStateAndHologram(trophy);

            ItemStack item = plus.trophy(trophy.bossType());
            player.getInventory().addItem(item).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.9f, 1.15f);

            Optional<Clan> attackerClan = state.clanOf(player.getUniqueId());
            attackerClan.ifPresent(clan -> crown.awardTrophySteal(clan.id()));
            String thiefLabel = attackerClan
                    .map(c -> player.getName() + " [" + c.tag() + "]")
                    .orElse(player.getName());
            String defenderLabel = defender == null ? "Clã" : "[" + defender.tag() + "] " + defender.name();

            Bukkit.broadcast(Component.text("🚨 ROUBO DE TROFÉU! ", NamedTextColor.RED)
                    .append(Component.text(thiefLabel, NamedTextColor.GOLD))
                    .append(Component.text(" roubou o ", NamedTextColor.GRAY))
                    .append(Component.text(trophy.bossType().trophyName(), NamedTextColor.LIGHT_PURPLE))
                    .append(Component.text(" da base de " + defenderLabel + " durante o Cerco!", NamedTextColor.GRAY)));

            if (defender != null) {
                discord.alertSiegeUpdate(defender,
                        "🚨 **TROFÉU ROUBADO!** **" + thiefLabel + "** levou o **" + trophy.bossType().trophyName() + "** da sua base!",
                        "🚨 **ROUBO DE TROFÉU!** **" + thiefLabel + "** roubou o **" + trophy.bossType().trophyName()
                                + "** de **" + defenderLabel + "** durante o Cerco 24/7!",
                        true);
            } else {
                discord.alert("🚨 **ROUBO DE TROFÉU!** **" + thiefLabel + "** roubou um **" + trophy.bossType().trophyName() + "**!");
            }
            return true;
        }

        if (defender == null || !defender.contains(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendMessage("§cTroféus de Clãs inimigos só podem ser roubados durante um Cerco 24/7 ativo!");
            return true;
        }

        ClanRole role = defender.roleOf(player.getUniqueId());
        boolean allowed = player.hasPermission("nemeton.admin")
                || trophy.placedBy().equals(player.getUniqueId())
                || (role != null && role.canManage());
        if (!allowed) {
            event.setCancelled(true);
            player.sendMessage("§cApenas Líderes, Vice-Líderes ou quem colocou este Troféu podem reposicioná-lo.");
            return true;
        }

        event.setDropItems(false);
        event.setExpToDrop(0);
        removeTrophyStateAndHologram(trophy);
        ItemStack item = plus.trophy(trophy.bossType());
        player.getInventory().addItem(item).values()
                .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        player.sendMessage("§e" + trophy.bossType().trophyName() + " §7recolhido para reposicionamento.");
        return true;
    }

    public boolean isProtectedTrophy(Block block) {
        return state.trophyAt(block.getWorld().getName(), block.getX(), block.getY(), block.getZ()).isPresent();
    }

    public void syncHologramsOnStartup() {
        for (ClanTrophy trophy : new ArrayList<>(state.trophies())) {
            World world = Bukkit.getWorld(trophy.world());
            Clan clan = state.clan(trophy.clanId()).orElse(null);
            if (world == null || clan == null) continue;
            Location loc = new Location(world, trophy.x() + 0.5, trophy.y() + 1.45, trophy.z() + 0.5);
            world.getChunkAt(loc).load();
            removeHologramAt(world, trophy.id(), loc);
            spawnHologram(trophy, clan);
        }
    }

    public void tickScoring() {
        Instant now = Instant.now();
        Duration interval = settings.trophies().tickInterval();
        int pointsPerTick = settings.trophies().pointsPerTick();
        if (pointsPerTick <= 0 || interval.isZero() || interval.isNegative()) return;

        for (ClanTrophy trophy : new ArrayList<>(state.trophies())) {
            if (now.isBefore(trophy.lastScoredAt().plus(interval))) continue;
            if (state.clan(trophy.clanId()).isEmpty()) continue;
            trophy.setLastScoredAt(now);
            repository.updateTrophyScoredAt(trophy.id(), now);
            crown.awardTrophyPoints(trophy.clanId(), pointsPerTick);
        }
    }

    private void removeTrophyStateAndHologram(ClanTrophy trophy) {
        state.removeTrophy(trophy.id());
        repository.deleteTrophy(trophy.id());
        World world = Bukkit.getWorld(trophy.world());
        if (world != null) {
            removeHologramAt(world, trophy.id(), new Location(world, trophy.x() + 0.5, trophy.y() + 1.45, trophy.z() + 0.5));
        }
    }

    private void spawnHologram(ClanTrophy trophy, Clan clan) {
        World world = Bukkit.getWorld(trophy.world());
        if (world == null) return;
        Location loc = new Location(world, trophy.x() + 0.5, trophy.y() + 1.45, trophy.z() + 0.5);
        removeHologramAt(world, trophy.id(), loc);
        world.spawn(loc, TextDisplay.class, display -> {
            display.getPersistentDataContainer().set(hologramKey, PersistentDataType.STRING, trophy.id().toString());
            display.text(Component.text("✦ " + trophy.bossType().trophyName() + " ✦\n", NamedTextColor.GOLD)
                    .append(Component.text("[" + clan.tag() + "] · +" + settings.trophies().pointsPerTick() + " pts/h\n", NamedTextColor.GREEN))
                    .append(Component.text("Roubável em Cerco 24/7", NamedTextColor.RED)));
            display.setBillboard(Display.Billboard.CENTER);
            display.setShadowed(true);
            display.setSeeThrough(false);
            display.setViewRange(2.0f);
            display.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0), new AxisAngle4f(),
                    new Vector3f(0.85f, 0.85f, 0.85f), new AxisAngle4f()));
            display.setPersistent(true);
        });
    }

    private void removeHologramAt(World world, UUID trophyId, Location loc) {
        String idStr = trophyId.toString();
        world.getNearbyEntities(loc, 2.5, 3.0, 2.5).stream()
                .filter(e -> idStr.equals(e.getPersistentDataContainer().get(hologramKey, PersistentDataType.STRING)))
                .forEach(Entity::remove);
    }
}
