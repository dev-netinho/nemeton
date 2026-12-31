package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.CheckpointRules;
import dev.nemeton.domain.Clan;
import dev.nemeton.domain.RaidState;
import dev.nemeton.state.ServerState;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class TeleportService {
    public static final String BUCKET_HUB = "hub";
    public static final String BUCKET_TELEPORT = "teleport";

    private final Plugin plugin;
    private final Settings settings;
    private final ServerState state;
    private final Map<String, Instant> cooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> combatUntil = new ConcurrentHashMap<>();
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public TeleportService(Plugin plugin, Settings settings, ServerState state) {
        this.plugin = plugin;
        this.settings = settings;
        this.state = state;
    }

    public void request(Player player) {
        Duration warmup = settings.hub().warmup();
        Duration cooldown = settings.hub().cooldown();
        scheduleTeleport(
                player,
                BUCKET_HUB,
                warmup,
                cooldown,
                "§eRetorno ao Nemeton em §f" + warmup.toSeconds() + "s§e. Fique parado.",
                () -> {
                    World world = Bukkit.getWorld(settings.hub().world());
                    if (world == null) return null;
                    return new Location(world, settings.hub().x(), settings.hub().y(), settings.hub().z(),
                            settings.hub().yaw(), settings.hub().pitch());
                },
                null,
                () -> player.sendMessage("§aVocê retornou à Clareira do Nemeton."));
    }

    public void scheduleTeleport(Player player, String cooldownBucket, Duration warmup, Duration cooldown,
                                 String preparingMessage, Supplier<Location> destinationSupplier,
                                 Runnable preExecuteValidator, Runnable onSuccess) {
        long remaining = cooldownRemainingSeconds(player.getUniqueId(), cooldownBucket);
        if (remaining > 0) {
            throw new IllegalArgumentException("Teleporte em cooldown. Aguarde " + formatRemaining(remaining) + ".");
        }
        if (isInCombat(player.getUniqueId())) {
            throw new IllegalArgumentException("Você está em combate. Aguarde sair de combate para teleportar.");
        }
        if (isPlayerInSiegeOrRaid(player)) {
            throw new IllegalArgumentException("Teleporte bloqueado durante Cerco 24/7 ou Raid ativa.");
        }
        if (pending.containsKey(player.getUniqueId())) {
            throw new IllegalArgumentException("Você já tem um teleporte sendo preparado.");
        }

        Location origin = player.getLocation().clone();
        long ticks = Math.max(0L, warmup.toSeconds() * 20L);
        Runnable execute = () -> {
            pending.remove(player.getUniqueId());
            if (!player.isOnline()) return;
            if (isInCombat(player.getUniqueId())) {
                player.sendMessage("§cTeleporte cancelado: você entrou em combate.");
                return;
            }
            if (isPlayerInSiegeOrRaid(player)) {
                player.sendMessage("§cTeleporte cancelado: Cerco 24/7 ou Raid ativa.");
                return;
            }
            if (preExecuteValidator != null) {
                try {
                    preExecuteValidator.run();
                } catch (IllegalArgumentException exception) {
                    player.sendMessage("§cTeleporte cancelado: " + exception.getMessage());
                    return;
                }
            }
            Location target = destinationSupplier.get();
            if (target == null || target.getWorld() == null) {
                player.sendMessage("§cTeleporte cancelado: destino indisponível.");
                return;
            }
            player.teleportAsync(target).thenAccept(ok -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                if (!Boolean.TRUE.equals(ok)) {
                    player.sendMessage("§cTeleporte cancelado pela proteção de território.");
                    return;
                }
                player.setFallDistance(0f);
                if (cooldown != null && !cooldown.isZero() && !cooldown.isNegative()) {
                    cooldowns.put(cooldownKey(player.getUniqueId(), cooldownBucket), Instant.now().plus(cooldown));
                }
                player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 0.55f, 1.15f);
                if (onSuccess != null) onSuccess.run();
            }));
        };

        if (ticks == 0L) {
            execute.run();
            return;
        }
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, execute, ticks);
        pending.put(player.getUniqueId(), new Pending(origin, task));
        player.sendMessage(preparingMessage);
        player.playSound(origin, Sound.BLOCK_NOTE_BLOCK_PLING, 0.5f, 1.2f);
    }

    public void moved(Player player) {
        Pending value = pending.get(player.getUniqueId());
        if (value == null) return;
        if (value.origin().getWorld() != player.getWorld()
                || value.origin().distanceSquared(player.getLocation()) > CheckpointRules.MOVE_CANCEL_DISTANCE_SQUARED) {
            cancelPending(player.getUniqueId(), "§cTeleporte cancelado: você se moveu.");
        }
    }

    public void onDamage(Player player) {
        if (player == null) return;
        cancelPending(player.getUniqueId(), "§cTeleporte cancelado: você tomou dano.");
    }

    public void onQuit(UUID playerId) {
        cancelPending(playerId, null);
    }

    public void cancelPending(UUID playerId, String message) {
        Pending value = pending.remove(playerId);
        if (value == null) return;
        value.task().cancel();
        if (message != null && !message.isBlank()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) player.sendMessage(message);
        }
    }

    public boolean hasPending(UUID playerId) {
        return pending.containsKey(playerId);
    }

    public long cooldownRemainingSeconds(UUID playerId, String bucket) {
        Instant until = cooldowns.get(cooldownKey(playerId, bucket));
        if (until == null) return 0L;
        Instant now = Instant.now();
        if (!until.isAfter(now)) return 0L;
        Duration diff = Duration.between(now, until);
        return Math.max(1L, diff.toSeconds() + (diff.toMillisPart() > 0 ? 1 : 0));
    }

    public void tagCombat(UUID player) {
        combatUntil.put(player, Instant.now().plusSeconds(30));
        cancelPending(player, "§cTeleporte cancelado: você entrou em combate.");
    }

    public boolean isInCombat(UUID player) {
        return combatUntil.getOrDefault(player, Instant.EPOCH).isAfter(Instant.now());
    }

    public boolean isLocationInSiegeOrRaid(Location location) {
        if (location == null || location.getWorld() == null) return false;
        return state.openSiegeAt(location).isPresent() || state.activeRaidAt(location).isPresent();
    }

    public boolean isPlayerInSiegeOrRaid(Player player) {
        if (player == null) return false;
        if (isLocationInSiegeOrRaid(player.getLocation())) return true;
        UUID playerId = player.getUniqueId();
        boolean inRaid = state.raids().stream()
                .anyMatch(r -> r.state() == RaidState.ACTIVE && r.participants().containsKey(playerId));
        if (inRaid) return true;
        Optional<Clan> playerClan = state.clanOf(playerId);
        return state.sieges().stream().anyMatch(s -> !s.state().terminal() && (
                s.attackerId().equals(playerId)
                        || playerClan.map(c -> c.id().equals(s.defenderClanId()) || c.id().equals(s.attackerClanId())).orElse(false)));
    }

    public static String formatRemaining(long seconds) {
        long minutes = seconds / 60;
        long leftover = seconds % 60;
        if (minutes <= 0) return leftover + "s";
        if (leftover == 0) return minutes + "min";
        return minutes + "min " + leftover + "s";
    }

    private static String cooldownKey(UUID playerId, String bucket) {
        return playerId + ":" + bucket;
    }

    private record Pending(Location origin, BukkitTask task) {}
}
