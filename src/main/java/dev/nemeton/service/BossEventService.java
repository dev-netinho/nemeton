package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.DiscordBridge;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class BossEventService implements Listener {
    private final JavaPlugin plugin;
    private final Settings settings;
    private final ServerState state;
    private final NemetonRepository repository;
    private final ClaimService claims;
    private final NemetonPlusService plus;
    private final CrownService crown;
    private final DiscordBridge discord;
    private final NamespacedKey scaledKey;
    private final Map<UUID, LinkedHashSet<UUID>> participantsByBoss = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> lastDamagerByBoss = new ConcurrentHashMap<>();
    private final Map<BossType, Instant> ritualCooldowns = new ConcurrentHashMap<>();

    public BossEventService(JavaPlugin plugin, Settings settings, ServerState state, NemetonRepository repository,
                            ClaimService claims, NemetonPlusService plus, CrownService crown, DiscordBridge discord) {
        this.plugin = plugin;
        this.settings = settings;
        this.state = state;
        this.repository = repository;
        this.claims = claims;
        this.plus = plus;
        this.crown = crown;
        this.discord = discord;
        this.scaledKey = new NamespacedKey(plugin, "boss_scaled");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBossSpawn(CreatureSpawnEvent event) {
        BossType type = bossTypeOf(event.getEntity());
        if (type == BossType.ELDER_GUARDIAN || type == BossType.WARDEN) {
            scaleBoss(event.getEntity(), type);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBossDamage(EntityDamageByEntityEvent event) {
        BossType type = bossTypeOf(event.getEntity());
        if (type == null) return;
        if (event.getEntity() instanceof LivingEntity living && (type == BossType.ELDER_GUARDIAN || type == BossType.WARDEN)) {
            scaleBoss(living, type);
        }
        Player attacker = resolvePlayerDamager(event.getDamager());
        if (attacker == null) return;
        UUID bossId = event.getEntity().getUniqueId();
        participantsByBoss.computeIfAbsent(bossId, ignored -> new LinkedHashSet<>()).add(attacker.getUniqueId());
        lastDamagerByBoss.put(bossId, attacker.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRitualUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block clicked = event.getClickedBlock();
        ItemStack hand = event.getItem();
        if (clicked == null || hand == null) return;

        BossType ritualBoss;
        if (plus.isTidalOffering(hand)) {
            ritualBoss = BossType.ELDER_GUARDIAN;
        } else if (plus.isEchoOffering(hand)) {
            ritualBoss = BossType.WARDEN;
        } else {
            return;
        }

        event.setCancelled(true);
        Player player = event.getPlayer();
        List<String> ring = horizontalRingMaterials(clicked);
        boolean validAltar = ritualBoss == BossType.ELDER_GUARDIAN
                ? BossRitualRules.isAquaticAltar(clicked.getType().name(), ring)
                : BossRitualRules.isSculkAltar(clicked.getType().name(), ring);

        if (!validAltar) {
            if (ritualBoss == BossType.ELDER_GUARDIAN) {
                player.sendMessage("§cAltar inválido! Monte um 3×3 de Prismarino (comum, tijolos ou escuro) com uma Lanterna do Mar no centro.");
            } else {
                player.sendMessage("§cAltar inválido! Monte um 3×3 com pelo menos 4 blocos de Sculk (e/ou Deepslate) com um Sculk Shrieker ou Sensor no centro.");
            }
            return;
        }

        Location loc = clicked.getLocation();
        ChunkPos chunk = ChunkPos.of(clicked.getChunk());
        if (claims.isHub(loc) || state.sanctuaryOwner(chunk).isPresent()) {
            player.sendMessage("§cRituais de Boss não podem ser feitos na Clareira nem em Santuários.");
            return;
        }
        Optional<Clan> claimClan = state.clanAt(chunk);
        if (claimClan.isPresent() && !claimClan.get().contains(player.getUniqueId()) && !player.hasPermission("nemeton.admin")) {
            player.sendMessage("§cVocê não pode invocar Bosses no território de outro Clã.");
            return;
        }

        Instant now = Instant.now();
        Instant readyAt = ritualCooldowns.getOrDefault(ritualBoss, Instant.EPOCH);
        if (!player.hasPermission("nemeton.admin") && readyAt.isAfter(now)) {
            long mins = Math.max(1L, Duration.between(now, readyAt).toMinutes());
            player.sendMessage("§eO ritual de " + ritualBoss.displayName() + " recarrega em " + mins + " minuto(s).");
            return;
        }

        if (player.getGameMode() != GameMode.CREATIVE) {
            hand.setAmount(hand.getAmount() - 1);
        }
        ritualCooldowns.put(ritualBoss, now.plus(settings.bosses().ritualCooldown()));

        Location spawnLoc = loc.clone().add(0.5, 1.5, 0.5);
        World world = clicked.getWorld();
        if (ritualBoss == BossType.ELDER_GUARDIAN) {
            world.strikeLightningEffect(spawnLoc);
            world.spawnParticle(Particle.BUBBLE_POP, spawnLoc, 60, 1.2, 1.0, 1.2, 0.08);
            world.playSound(spawnLoc, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.4f, 0.85f);
            ElderGuardian boss = world.spawn(spawnLoc, ElderGuardian.class, entity -> {
                entity.customName(Component.text("Elder Guardian Ancestral", NamedTextColor.AQUA));
                entity.setCustomNameVisible(true);
                entity.setPersistent(true);
                entity.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 20 * 120, 0));
            });
            scaleBoss(boss, BossType.ELDER_GUARDIAN);
        } else {
            world.strikeLightningEffect(spawnLoc);
            world.spawnParticle(Particle.SONIC_BOOM, spawnLoc, 8, 1.0, 1.0, 1.0, 0.05);
            world.playSound(spawnLoc, Sound.ENTITY_WARDEN_ROAR, 1.5f, 0.85f);
            player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0));
            Warden boss = world.spawn(spawnLoc, Warden.class, entity -> {
                entity.customName(Component.text("Warden Ancestral", NamedTextColor.DARK_AQUA));
                entity.setCustomNameVisible(true);
                entity.setPersistent(true);
                entity.setAnger(player, 150);
            });
            scaleBoss(boss, BossType.WARDEN);
        }

        String summonerLabel = state.clanOf(player.getUniqueId())
                .map(c -> player.getName() + " [" + c.tag() + "]")
                .orElse(player.getName());
        Bukkit.broadcast(Component.text("⚡ RITUAL ANCESTRAL! ", NamedTextColor.DARK_PURPLE)
                .append(Component.text(summonerLabel, NamedTextColor.GOLD))
                .append(Component.text(" invocou um ", NamedTextColor.GRAY))
                .append(Component.text(ritualBoss.displayName() + " Ancestral", NamedTextColor.LIGHT_PURPLE))
                .append(Component.text("!", NamedTextColor.GRAY)));
        discord.alert("⚡ **RITUAL ANCESTRAL!** **" + summonerLabel + "** invocou um **" + ritualBoss.displayName() + " Ancestral**!");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBossDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        BossType type = bossTypeOf(entity);
        if (type == null) return;

        UUID bossId = entity.getUniqueId();
        LinkedHashSet<UUID> participantIds = participantsByBoss.remove(bossId);
        UUID lastDamager = lastDamagerByBoss.remove(bossId);

        Player killer = entity.getKiller();
        if (killer == null && lastDamager != null) {
            killer = Bukkit.getPlayer(lastDamager);
        }
        UUID killerId = killer != null ? killer.getUniqueId() : lastDamager;
        String killerName = killer != null ? killer.getName()
                : (killerId != null ? nameOf(killerId) : "Comunidade");

        Set<UUID> allIds = new LinkedHashSet<>();
        if (killerId != null) allIds.add(killerId);
        if (participantIds != null) allIds.addAll(participantIds);

        List<String> participantNames = allIds.stream().map(this::nameOf).distinct().toList();
        if (participantNames.isEmpty()) participantNames = List.of(killerName);

        Clan scoringClan = resolveScoringClan(killerId, allIds);
        int crownPoints = scoringClan != null ? crown.awardBossPoints(scoringClan.id(), type) : 0;
        boolean weeklyFeatured = type == crown.weeklyHighlightBoss();

        event.getDrops().add(plus.bossDrop(type));
        event.getDrops().add(plus.essence(type.essenceDropAmount()));
        event.getDrops().add(plus.trophy(type));

        repository.insertBossKill(
                type,
                killerId,
                killerName,
                scoringClan == null ? null : scoringClan.id(),
                String.join(", ", participantNames),
                entity.getWorld().getName());

        String clanSuffix = scoringClan == null ? "" : " [" + scoringClan.tag() + "]";
        String participantsLine = participantNames.size() > 1
                ? " · Participantes: " + String.join(", ", participantNames)
                : "";
        String pointsLine = crownPoints > 0
                ? " (+" + crownPoints + " pts na Coroa" + (weeklyFeatured ? " · Destaque Semanal!" : "") + ")"
                : "";

        Bukkit.broadcast(Component.text("🏆 BOSS DERROTADO! ", NamedTextColor.GOLD)
                .append(Component.text(type.displayName(), NamedTextColor.LIGHT_PURPLE))
                .append(Component.text(" caiu diante de ", NamedTextColor.GRAY))
                .append(Component.text(killerName + clanSuffix, NamedTextColor.YELLOW))
                .append(Component.text("!" + pointsLine, NamedTextColor.GREEN)));
        Bukkit.broadcast(Component.text("§7Dropado: §d" + type.essenceDropAmount() + "x Essência§7, núcleo de relíquia e §6" + type.trophyName() + "§7."));

        discord.alert("🏆 **GRANDE BOSS DERROTADO — " + type.displayName().toUpperCase(Locale.ROOT) + "!**\n"
                + "⚔️ Golpe final: **" + killerName + clanSuffix + "**" + participantsLine + "\n"
                + "🎁 Drops: núcleo da relíquia + **" + type.essenceDropAmount() + "x Essências** + **" + type.trophyName() + "** (colocável em Clã)"
                + (crownPoints > 0 ? "\n👑 **Coroa da Clareira:** **[" + scoringClan.tag() + "]** recebeu **+" + crownPoints + " pontos**"
                        + (weeklyFeatured ? " _(Destaque da Semana!)_" : "") + "." : ""));
    }

    private void scaleBoss(LivingEntity entity, BossType type) {
        if (entity.getPersistentDataContainer().has(scaledKey, PersistentDataType.BYTE)) return;
        double multiplier = type == BossType.ELDER_GUARDIAN
                ? settings.bosses().elderGuardianHealthMultiplier()
                : settings.bosses().wardenHealthMultiplier();
        entity.getPersistentDataContainer().set(scaledKey, PersistentDataType.BYTE, (byte) 1);
        if (multiplier <= 1.0) return;
        AttributeInstance maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth == null) return;
        double target = Math.round(maxHealth.getBaseValue() * multiplier);
        maxHealth.setBaseValue(target);
        entity.setHealth(Math.min(target, maxHealth.getValue()));
    }

    private Clan resolveScoringClan(UUID killerId, Set<UUID> allParticipants) {
        if (killerId != null) {
            Optional<Clan> killerClan = state.clanOf(killerId);
            if (killerClan.isPresent()) return killerClan.get();
        }
        Map<UUID, Integer> counts = new HashMap<>();
        for (UUID id : allParticipants) {
            state.clanOf(id).ifPresent(c -> counts.merge(c.id(), 1, Integer::sum));
        }
        return counts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .flatMap(entry -> state.clan(entry.getKey()))
                .orElse(null);
    }

    private BossType bossTypeOf(Entity entity) {
        if (entity instanceof Wither) return BossType.WITHER;
        if (entity instanceof EnderDragon) return BossType.ENDER_DRAGON;
        if (entity instanceof ElderGuardian) return BossType.ELDER_GUARDIAN;
        if (entity instanceof Warden) return BossType.WARDEN;
        return null;
    }

    private Player resolvePlayerDamager(Entity damager) {
        if (damager instanceof Player player) return player;
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player player) return player;
        if (damager instanceof TNTPrimed tnt && tnt.getSource() instanceof Player player) return player;
        return null;
    }

    private List<String> horizontalRingMaterials(Block center) {
        List<String> materials = new ArrayList<>(8);
        World world = center.getWorld();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                materials.add(world.getBlockAt(cx + dx, cy, cz + dz).getType().name());
            }
        }
        return materials;
    }

    private String nameOf(UUID id) {
        Player online = Bukkit.getPlayer(id);
        if (online != null) return online.getName();
        String offline = Bukkit.getOfflinePlayer(id).getName();
        return offline == null || offline.isBlank() ? id.toString().substring(0, 8) : offline;
    }
}
