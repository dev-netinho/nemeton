package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.CinematicPath;
import dev.nemeton.integration.BedrockForms;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class TutorialCinematicRunner {
    private static final int AUTH_WAIT_TIMEOUT_TICKS = 1800;
    private static final int DELAY_AFTER_AUTH_TICKS = 15;
    private static final int DELAY_WITHOUT_AUTHME_TICKS = 25;
    private static final int SKIP_GRACE_TICKS = 8;
    private static final double PLAYER_EYE_HEIGHT = 1.62;

    private final JavaPlugin plugin;
    private final Settings settings;
    private final ClaimService claims;
    private final TeleportService teleports;
    private final NamespacedKey returnMarkerKey;

    private final Map<UUID, CinematicSession> activeSessions = new ConcurrentHashMap<>();
    private final Map<UUID, PendingIntro> pendingFirstJoins = new ConcurrentHashMap<>();
    private final Set<UUID> authorizedTransitions = ConcurrentHashMap.newKeySet();

    private volatile Boolean authMeAvailable;
    private volatile Method authMeGetInstance;
    private volatile Method authMeIsAuthenticated;

    public TutorialCinematicRunner(JavaPlugin plugin, Settings settings, ClaimService claims, TeleportService teleports) {
        this.plugin = plugin;
        this.settings = settings;
        this.claims = claims;
        this.teleports = teleports;
        this.returnMarkerKey = new NamespacedKey(plugin, "tutorial_cinematic_return");
    }

    public boolean isActive(UUID playerId) {
        return activeSessions.containsKey(playerId);
    }

    public boolean isAuthorizedTransition(UUID playerId) {
        return authorizedTransitions.contains(playerId);
    }

    public boolean isWithinSkipGrace(UUID playerId) {
        CinematicSession session = activeSessions.get(playerId);
        return session != null && session.tick < SKIP_GRACE_TICKS;
    }

    public boolean hasActiveWork() {
        return !activeSessions.isEmpty() || !pendingFirstJoins.isEmpty();
    }

    public void queueFirstJoinIntro(Player player, Consumer<Player> onComplete) {
        pendingFirstJoins.put(player.getUniqueId(), new PendingIntro(onComplete, 0, -1));
    }

    public void cancelPending(UUID playerId) {
        pendingFirstJoins.remove(playerId);
    }

    public void recoverIfInterrupted(Player player) {
        if (!player.getPersistentDataContainer().has(returnMarkerKey, PersistentDataType.BYTE)) return;
        player.getPersistentDataContainer().remove(returnMarkerKey);
        if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setSpectatorTarget(null);
            player.setGameMode(GameMode.SURVIVAL);
        }
        Location spawn = hubSpawnLocation();
        if (spawn != null) {
            player.teleport(spawn, PlayerTeleportEvent.TeleportCause.PLUGIN);
        }
    }

    public boolean start(Player player, boolean firstJoin, Consumer<Player> onComplete) {
        if (activeSessions.containsKey(player.getUniqueId())) {
            player.sendMessage("§7O Voo Cinematográfico já está rodando. Segure §fShift §7ou use §f/tutorial pular §7para sair.");
            return false;
        }
        if (teleports.isInCombat(player.getUniqueId())) {
            player.sendMessage("§cVocê está em combate. Aguarde sair de combate para assistir ao Voo da Clareira.");
            return false;
        }
        if (!firstJoin && !claims.isHub(player.getLocation())) {
            player.sendMessage("§eVolte à Clareira (§f/nemeton§e) para assistir ao Voo Cinematográfico.");
            return false;
        }
        World hubWorld = Bukkit.getWorld(settings.hub().world());
        if (hubWorld == null) return false;

        pendingFirstJoins.remove(player.getUniqueId());

        Location returnLoc = firstJoin ? hubSpawnLocation() : player.getLocation().clone();
        if (returnLoc == null) returnLoc = player.getLocation().clone();

        GameMode previousMode = player.getGameMode() == GameMode.SPECTATOR ? GameMode.SURVIVAL : player.getGameMode();
        boolean previousAllowFlight = player.getAllowFlight();
        boolean previousFlying = player.isFlying();
        boolean bedrock = BedrockForms.isBedrock(player);

        CinematicPath.Act firstAct = CinematicPath.acts().getFirst();
        CinematicPath.CameraPose initialPose = bedrock
                ? CinematicPath.sampleBedrockAct(firstAct.index())
                : firstAct.keyframePose(0);
        Location startLoc = bedrock
                ? bedrockFeetLocation(hubWorld, initialPose)
                : eyePoseToLocation(hubWorld, initialPose);

        player.getPersistentDataContainer().set(returnMarkerKey, PersistentDataType.BYTE, (byte) 1);
        CinematicSession session = new CinematicSession(
                hubWorld, returnLoc, previousMode, previousAllowFlight, previousFlying, bedrock, firstJoin, onComplete
        );
        activeSessions.put(player.getUniqueId(), session);

        withAuthorizedTransition(player.getUniqueId(), () -> {
            player.closeInventory();
            player.setGameMode(GameMode.SPECTATOR);
            player.setVelocity(new Vector(0, 0, 0));
            player.teleport(startLoc, PlayerTeleportEvent.TeleportCause.PLUGIN);
            if (!bedrock) {
                mountActRig(player, session, startLoc);
            }
        });

        applyActVisuals(player, session, firstAct, true);
        return true;
    }

    public boolean skip(Player player, boolean notify) {
        CinematicSession session = activeSessions.get(player.getUniqueId());
        if (session == null) return false;
        finish(player, session, true, notify);
        return true;
    }

    public void handleSneakInput(Player player) {
        CinematicSession session = activeSessions.get(player.getUniqueId());
        if (session == null || session.tick < SKIP_GRACE_TICKS) return;
        finish(player, session, true, true);
    }

    public void abortOnExit(Player player) {
        pendingFirstJoins.remove(player.getUniqueId());
        CinematicSession session = activeSessions.remove(player.getUniqueId());
        if (session == null) return;
        restorePlayer(player, session, false);
    }

    public void tick() {
        tickPendingFirstJoins();
        if (activeSessions.isEmpty()) return;

        for (Map.Entry<UUID, CinematicSession> entry : new ArrayList<>(activeSessions.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            CinematicSession session = entry.getValue();
            if (player == null || !player.isOnline()) {
                cleanupRig(session);
                activeSessions.remove(entry.getKey());
                continue;
            }
            if (session.tick >= CinematicPath.TOTAL_TICKS) {
                finish(player, session, false, false);
                continue;
            }

            CinematicPath.Act act = CinematicPath.actAt(session.tick);
            boolean actChanged = act.index() != session.lastActIndex;
            if (actChanged) {
                applyActVisuals(player, session, act, false);
            }

            if (!session.bedrock) {
                advanceJavaCamera(player, session, act, session.tick - act.startTick());
            }

            emitActParticles(player, session.world, act.index(), session.tick);

            if (session.tick % 12 == 0) {
                player.sendActionBar(Component.text("✦ Voo da Clareira ", TextColor.color(0xF5B349))
                        .append(Component.text("• ", NamedTextColor.DARK_GRAY))
                        .append(Component.text("Shift ou /tutorial pular para sair", NamedTextColor.GRAY)));
            }

            session.tick++;
        }
    }

    public void shutdown() {
        pendingFirstJoins.clear();
        for (Map.Entry<UUID, CinematicSession> entry : new ArrayList<>(activeSessions.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            CinematicSession session = entry.getValue();
            activeSessions.remove(entry.getKey());
            if (player != null && player.isOnline()) {
                restorePlayer(player, session, false);
            } else {
                cleanupRig(session);
            }
        }
    }

    private void advanceJavaCamera(Player player, CinematicSession session, CinematicPath.Act act, int actTick) {
        ItemDisplay rig = session.cameraRig;
        if (rig == null || !rig.isValid()) {
            return;
        }

        if (actTick > 0 && player.getSpectatorTarget() != rig) {
            withAuthorizedTransition(player.getUniqueId(), () -> player.setSpectatorTarget(rig));
        }

        if (actTick == CinematicPath.GLIDE_START_OFFSET) {
            Location midLoc = eyePoseToLocation(session.world, act.keyframePose(1));
            rig.teleport(midLoc);
        } else if (actTick == CinematicPath.GLIDE_START_OFFSET + CinematicPath.SEGMENT_TICKS) {
            Location endLoc = eyePoseToLocation(session.world, act.keyframePose(2));
            rig.teleport(endLoc);
        }
    }

    private void mountActRig(Player player, CinematicSession session, Location startLoc) {
        ItemDisplay previous = session.cameraRig;
        ItemDisplay next = startLoc.getWorld().spawn(startLoc, ItemDisplay.class, display -> {
            display.setVisibleByDefault(false);
            display.setPersistent(false);
            display.setInvulnerable(true);
            display.setSilent(true);
            display.setItemStack(null);
            display.setViewRange(4.0f);
            display.setTeleportDuration(CinematicPath.SEGMENT_TICKS);
            display.setInterpolationDuration(CinematicPath.SEGMENT_TICKS);
            display.setRotation(startLoc.getYaw(), startLoc.getPitch());
        });
        player.showEntity(plugin, next);
        session.cameraRig = next;
        player.setSpectatorTarget(next);
        if (previous != null && previous.isValid()) {
            previous.remove();
        }
    }

    private void cleanupRig(CinematicSession session) {
        if (session.cameraRig != null && session.cameraRig.isValid()) {
            session.cameraRig.remove();
        }
        session.cameraRig = null;
    }

    private void tickPendingFirstJoins() {
        if (pendingFirstJoins.isEmpty()) return;
        for (Map.Entry<UUID, PendingIntro> entry : new ArrayList<>(pendingFirstJoins.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            PendingIntro pending = entry.getValue();
            if (player == null || !player.isOnline()) {
                pendingFirstJoins.remove(entry.getKey());
                continue;
            }
            pending.waitedTicks++;
            if (pending.waitedTicks > AUTH_WAIT_TIMEOUT_TICKS) {
                pendingFirstJoins.remove(entry.getKey());
                continue;
            }
            if (pending.countdownTicks < 0) {
                if (isAuthenticated(player)) {
                    pending.countdownTicks = isAuthMePresent() ? DELAY_AFTER_AUTH_TICKS : DELAY_WITHOUT_AUTHME_TICKS;
                }
                continue;
            }
            if (pending.countdownTicks > 0) {
                pending.countdownTicks--;
                continue;
            }
            pendingFirstJoins.remove(entry.getKey());
            if (claims.isHub(player.getLocation())) {
                start(player, true, pending.onComplete);
            }
        }
    }

    private void applyActVisuals(Player player, CinematicSession session, CinematicPath.Act act, boolean initial) {
        session.lastActIndex = act.index();

        if (!initial) {
            if (session.bedrock) {
                CinematicPath.CameraPose pose = CinematicPath.sampleBedrockAct(act.index());
                teleportPlayerDirect(player, bedrockFeetLocation(session.world, pose));
            } else {
                Location cutLoc = eyePoseToLocation(session.world, act.keyframePose(0));
                withAuthorizedTransition(player.getUniqueId(), () -> {
                    player.setSpectatorTarget(null);
                    player.setVelocity(new Vector(0, 0, 0));
                    player.teleport(cutLoc, PlayerTeleportEvent.TeleportCause.PLUGIN);
                    mountActRig(player, session, cutLoc);
                });
            }
        }

        Duration fadeIn = initial ? Duration.ofMillis(220) : Duration.ofMillis(180);
        Duration stay = Duration.ofMillis((act.endTick() - act.startTick()) * 50L - 420L);
        if (stay.isNegative()) stay = Duration.ofSeconds(2);
        Duration fadeOut = Duration.ofMillis(220);

        NamedTextColor titleColor = switch (act.index()) {
            case 0 -> NamedTextColor.GOLD;
            case 1 -> NamedTextColor.GREEN;
            case 2 -> NamedTextColor.LIGHT_PURPLE;
            default -> NamedTextColor.AQUA;
        };
        player.showTitle(Title.title(
                Component.text(act.title(), titleColor),
                Component.text(act.subtitle(), NamedTextColor.GRAY),
                Title.Times.times(fadeIn, stay, fadeOut)
        ));

        Location soundAt = player.getLocation();
        switch (act.index()) {
            case 0 -> {
                player.playSound(soundAt, Sound.BLOCK_BEACON_ACTIVATE, 0.7f, 1.05f);
                player.playSound(soundAt, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.15f);
            }
            case 1 -> {
                player.playSound(soundAt, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.8f, 1.25f);
                player.playSound(soundAt, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.75f, 1.35f);
            }
            case 2 -> {
                player.playSound(soundAt, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.75f, 1.1f);
                player.playSound(soundAt, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.22f, 1.25f);
            }
            case 3 -> {
                player.playSound(soundAt, Sound.BLOCK_NOTE_BLOCK_HARP, 0.7f, 1.4f);
                player.playSound(soundAt, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.45f);
            }
            default -> { }
        }
    }

    private void emitActParticles(Player player, World world, int actIndex, int tick) {
        double cx = settings.hub().centerX();
        double baseY = Math.floor(settings.hub().y()) - 1.0;
        double cz = settings.hub().centerZ();

        if (actIndex == 0 && tick % 3 == 0) {
            double angle = tick * 0.22;
            double r = 2.4 + Math.sin(tick * 0.1) * 0.45;
            player.spawnParticle(Particle.END_ROD,
                    cx + Math.cos(angle) * r, baseY + 2.8 + (tick % 36) * 0.2, cz + Math.sin(angle) * r,
                    2, 0.12, 0.18, 0.12, 0.01);
            player.spawnParticle(Particle.CHERRY_LEAVES,
                    cx + Math.cos(-angle) * 5.2, baseY + 12.5, cz + Math.sin(-angle) * 5.2,
                    3, 2.2, 1.2, 2.2, 0.02);
        } else if (actIndex == 1 && tick % 3 == 0) {
            Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(0xF5B349), 1.25f);
            Particle.DustOptions emerald = new Particle.DustOptions(Color.fromRGB(0x4ADE80), 1.3f);
            double a = tick * 0.24;
            player.spawnParticle(Particle.DUST,
                    cx + 13.0 + Math.cos(a) * 2.2, baseY + 3.2, cz + 21.0 + Math.sin(a) * 2.2,
                    2, 0.2, 0.25, 0.2, 0, gold);
            player.spawnParticle(Particle.DUST,
                    cx + 20.0 + Math.cos(-a) * 2.8, baseY + 2.2, cz + 10.0 + Math.sin(-a) * 2.8,
                    3, 0.35, 0.2, 0.35, 0, emerald);
        } else if (actIndex == 2 && tick % 3 == 0) {
            Particle.DustOptions amethyst = new Particle.DustOptions(Color.fromRGB(0xC084FC), 1.35f);
            Particle.DustOptions crimson = new Particle.DustOptions(Color.fromRGB(0xEF4444), 1.35f);
            double a = tick * 0.22;
            player.spawnParticle(Particle.DUST,
                    cx + 18.0 + Math.cos(a) * 2.4, baseY + 3.6, cz - 16.0 + Math.sin(a) * 2.4,
                    3, 0.25, 0.35, 0.25, 0, amethyst);
            player.spawnParticle(Particle.DUST,
                    cx + Math.sin(a) * 4.5, baseY + 6.5, cz - 35.0,
                    3, 0.4, 0.4, 0.4, 0, crimson);
            player.spawnParticle(Particle.FLAME,
                    cx - Math.sin(a) * 3.5, baseY + 5.8, cz - 35.0,
                    2, 0.25, 0.25, 0.25, 0.015);
        } else if (actIndex == 3 && tick % 3 == 0) {
            Particle.DustOptions crownGold = new Particle.DustOptions(Color.fromRGB(0xFACC15), 1.25f);
            player.spawnParticle(Particle.DUST,
                    cx - 9.0, baseY + 3.6, cz + 26.0,
                    3, 0.9, 0.4, 0.9, 0, crownGold);
            player.spawnParticle(Particle.END_ROD,
                    cx + 9.0, baseY + 3.8, cz + 26.0,
                    2, 0.8, 0.4, 0.8, 0.01);
        }
    }

    private void finish(Player player, CinematicSession session, boolean skipped, boolean notifySkip) {
        if (activeSessions.remove(player.getUniqueId()) == null) return;
        restorePlayer(player, session, true);
        if (skipped && notifySkip) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
        } else {
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.55f, 1.35f);
            player.spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1.3, 0), 14, 0.6, 0.5, 0.6, 0.02);
        }
        player.sendActionBar(Component.text("✦ Livre para jogar! ", TextColor.color(0x4ADE80))
                .append(Component.text("Atravesse os portões ou abra ", NamedTextColor.GRAY))
                .append(Component.text("/tutorial", NamedTextColor.WHITE)));
        if (session.onComplete != null) {
            session.onComplete.accept(player);
        }
    }

    private void restorePlayer(Player player, CinematicSession session, boolean clearTitle) {
        player.getPersistentDataContainer().remove(returnMarkerKey);
        withAuthorizedTransition(player.getUniqueId(), () -> {
            if (player.getGameMode() == GameMode.SPECTATOR) {
                player.setSpectatorTarget(null);
            }
            cleanupRig(session);
            player.setGameMode(session.previousMode);
            player.setAllowFlight(session.previousAllowFlight);
            if (session.previousAllowFlight) {
                player.setFlying(session.previousFlying);
            }
            player.setFallDistance(0f);
            player.setVelocity(new Vector(0, 0, 0));
            player.teleport(session.returnLocation, PlayerTeleportEvent.TeleportCause.PLUGIN);
            if (clearTitle) {
                player.clearTitle();
            }
        });
    }

    private Location eyePoseToLocation(World world, CinematicPath.CameraPose pose) {
        double cx = settings.hub().centerX();
        double baseY = Math.floor(settings.hub().y()) - 1.0;
        double cz = settings.hub().centerZ();
        return new Location(world, cx + pose.dx(), baseY + pose.dy(), cz + pose.dz(), pose.yaw(), pose.pitch());
    }

    private Location bedrockFeetLocation(World world, CinematicPath.CameraPose pose) {
        double cx = settings.hub().centerX();
        double baseY = Math.floor(settings.hub().y()) - 1.0;
        double cz = settings.hub().centerZ();
        double feetDy = Math.max(1.0, pose.dy() - PLAYER_EYE_HEIGHT);
        return new Location(world, cx + pose.dx(), baseY + feetDy, cz + pose.dz(), pose.yaw(), pose.pitch());
    }

    private void teleportPlayerDirect(Player player, Location target) {
        withAuthorizedTransition(player.getUniqueId(), () -> {
            player.setVelocity(new Vector(0, 0, 0));
            player.teleport(target, PlayerTeleportEvent.TeleportCause.PLUGIN);
        });
    }

    private void withAuthorizedTransition(UUID playerId, Runnable action) {
        authorizedTransitions.add(playerId);
        try {
            action.run();
        } finally {
            authorizedTransitions.remove(playerId);
        }
    }

    private Location hubSpawnLocation() {
        World world = Bukkit.getWorld(settings.hub().world());
        if (world == null) return null;
        return new Location(world, settings.hub().x(), settings.hub().y(), settings.hub().z(),
                settings.hub().yaw(), settings.hub().pitch());
    }

    private boolean isAuthMePresent() {
        ensureAuthMeLookup();
        return Boolean.TRUE.equals(authMeAvailable);
    }

    private boolean isAuthenticated(Player player) {
        ensureAuthMeLookup();
        if (!Boolean.TRUE.equals(authMeAvailable)) return true;
        try {
            Object instance = authMeGetInstance.invoke(null);
            Object result = authMeIsAuthenticated.invoke(instance, player);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException ignored) {
            return true;
        }
    }

    private void ensureAuthMeLookup() {
        if (authMeAvailable != null) return;
        try {
            Class<?> api = Class.forName("fr.xephi.authme.api.v3.AuthMeApi");
            authMeGetInstance = api.getMethod("getInstance");
            authMeIsAuthenticated = api.getMethod("isAuthenticated", Player.class);
            authMeAvailable = true;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            authMeAvailable = false;
        }
    }

    private static final class PendingIntro {
        private final Consumer<Player> onComplete;
        private int waitedTicks;
        private int countdownTicks;

        private PendingIntro(Consumer<Player> onComplete, int waitedTicks, int countdownTicks) {
            this.onComplete = onComplete;
            this.waitedTicks = waitedTicks;
            this.countdownTicks = countdownTicks;
        }
    }

    private static final class CinematicSession {
        private final World world;
        private final Location returnLocation;
        private final GameMode previousMode;
        private final boolean previousAllowFlight;
        private final boolean previousFlying;
        private final boolean bedrock;
        private final boolean firstJoin;
        private final Consumer<Player> onComplete;
        private ItemDisplay cameraRig;
        private int tick;
        private int lastActIndex = -1;

        private CinematicSession(World world, Location returnLocation, GameMode previousMode,
                                 boolean previousAllowFlight, boolean previousFlying, boolean bedrock,
                                 boolean firstJoin, Consumer<Player> onComplete) {
            this.world = world;
            this.returnLocation = returnLocation;
            this.previousMode = previousMode;
            this.previousAllowFlight = previousAllowFlight;
            this.previousFlying = previousFlying;
            this.bedrock = bedrock;
            this.firstJoin = firstJoin;
            this.onComplete = onComplete;
        }
    }
}
