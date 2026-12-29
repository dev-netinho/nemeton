package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.TutorialStep;
import dev.nemeton.integration.BedrockForms;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class TutorialService implements Listener, TabExecutor {
    private static final double PROXIMITY_RADIUS_SQ = 5.5 * 5.5;
    private static final double TRAIL_MAX_DISTANCE = 18.0;
    private static final Color TRAIL_COLOR = Color.fromRGB(0x4ADE80);
    private static final Color TRAIL_ACCENT = Color.fromRGB(0xF5B349);

    private final JavaPlugin plugin;
    private final Settings settings;
    private final ClaimService claims;
    private final NamespacedKey calloutKey;
    private final NamespacedKey savedStepKey;
    private final NamespacedKey completedKey;
    private final NamespacedKey rewardedKey;
    private final NamespacedKey rootAdvancementKey;

    private final Map<UUID, TutorialSession> sessions = new ConcurrentHashMap<>();
    private final Map<TutorialStep, NamespacedKey> stepAdvancementKeys = new EnumMap<>(TutorialStep.class);
    private volatile boolean advancementsLoaded;
    private long tickCounter;

    public TutorialService(JavaPlugin plugin, Settings settings, ClaimService claims) {
        this.plugin = plugin;
        this.settings = settings;
        this.claims = claims;
        this.calloutKey = new NamespacedKey(plugin, "tutorial_callout");
        this.savedStepKey = new NamespacedKey(plugin, "tutorial_step");
        this.completedKey = new NamespacedKey(plugin, "tutorial_completed");
        this.rewardedKey = new NamespacedKey(plugin, "tutorial_rewarded");
        this.rootAdvancementKey = new NamespacedKey("nemeton", "tutorial/root");
        for (TutorialStep step : TutorialStep.values()) {
            stepAdvancementKeys.put(step, new NamespacedKey("nemeton", step.advancementPath()));
        }
    }

    public NamespacedKey calloutKey() { return calloutKey; }

    @SuppressWarnings("deprecation")
    public void registerAdvancements() {
        try {
            if (Bukkit.getAdvancement(rootAdvancementKey) == null) {
                Bukkit.getUnsafe().loadAdvancement(rootAdvancementKey, TutorialStep.rootAdvancementJson());
            }
            for (TutorialStep step : TutorialStep.values()) {
                NamespacedKey key = stepAdvancementKeys.get(step);
                if (Bukkit.getAdvancement(key) == null) {
                    Bukkit.getUnsafe().loadAdvancement(key, step.toAdvancementJson());
                }
            }
            advancementsLoaded = true;
            plugin.getLogger().info("Toasts do Tutorial Interativo carregados (" + TutorialStep.totalSteps() + " passos).");
        } catch (Throwable error) {
            advancementsLoaded = false;
            plugin.getLogger().log(Level.WARNING, "Toasts nativos indisponíveis; usando fallback de Title/BossBar.", error);
        }
    }

    public void startOrResume(Player player, boolean quietStart) {
        if (sessions.containsKey(player.getUniqueId())) {
            TutorialSession active = sessions.get(player.getUniqueId());
            if (!quietStart) {
                player.sendMessage("§a✦ Tour em andamento — §fPasso " + active.step().displayNumber()
                        + "/" + TutorialStep.totalSteps() + ": §e" + active.step().bossBarGoal()
                        + " §8(use /tutorial pular para sair)");
            }
            refreshCallout(player, active);
            return;
        }

        int saved = player.getPersistentDataContainer().getOrDefault(savedStepKey, PersistentDataType.INTEGER, 0);
        boolean alreadyCompleted = player.getPersistentDataContainer().has(completedKey, PersistentDataType.BYTE);
        TutorialStep startStep = alreadyCompleted
                ? TutorialStep.EIRA
                : TutorialStep.byIndex(saved).orElse(TutorialStep.EIRA);

        if (alreadyCompleted) {
            revokeTutorialAdvancements(player);
            player.getPersistentDataContainer().set(savedStepKey, PersistentDataType.INTEGER, 0);
        }
        grantAdvancement(player, rootAdvancementKey);

        BossBar bar = BossBar.bossBar(
                bossBarTitle(player, startStep),
                progressFor(startStep),
                BossBar.Color.GREEN,
                BossBar.Overlay.NOTCHED_6);
        player.showBossBar(bar);

        TutorialSession session = new TutorialSession(startStep, bar, null);
        sessions.put(player.getUniqueId(), session);
        refreshCallout(player, session);

        if (!quietStart) {
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.25f);
            player.sendMessage("§a✦ Tour Guiado da Clareira iniciado! §7Siga a §apoeira no chão §7e a §ecaixinha flutuante §7(§f/tutorial pular §7para encerrar).");
        } else {
            player.sendMessage("§a✦ Tour guiado ativado! §7Siga a poeira luminosa na Clareira (§f/tutorial pular §7para fechar).");
        }
    }

    public void restart(Player player) {
        stop(player, false);
        player.getPersistentDataContainer().set(savedStepKey, PersistentDataType.INTEGER, 0);
        revokeTutorialAdvancements(player);
        startOrResume(player, false);
    }

    public void stop(Player player, boolean notify) {
        TutorialSession session = sessions.remove(player.getUniqueId());
        if (session == null) {
            if (notify) player.sendMessage("§7Você não está no tour guiado agora. Use §f/tutorial §7para começar.");
            return;
        }
        player.hideBossBar(session.bossBar());
        removeCallout(session);
        if (notify) {
            player.sendMessage("§eTour guiado pausado. Retome quando quiser com §f/tutorial§e.");
        }
    }

    public void skipCurrentStep(Player player) {
        TutorialSession session = sessions.get(player.getUniqueId());
        if (session == null) {
            player.sendMessage("§7Inicie primeiro com §f/tutorial§7.");
            return;
        }
        completeStep(player, session.step());
    }

    public void onNpcInteracted(Player player, String npcRole) {
        TutorialStep matched = TutorialStep.forNpcRole(npcRole).orElse(null);
        if (matched == null) return;
        TutorialSession session = sessions.get(player.getUniqueId());
        if (session != null && session.step() == matched) {
            completeStep(player, matched);
        }
    }

    public void tick() {
        tickCounter++;
        double bob = Math.sin(tickCounter * 0.45) * 0.14;
        for (Map.Entry<UUID, TutorialSession> entry : new ArrayList<>(sessions.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            TutorialSession session = entry.getValue();
            if (player == null || !player.isOnline()) {
                removeCallout(session);
                sessions.remove(entry.getKey());
                continue;
            }
            TutorialStep step = session.step();
            Location target = stationLocation(step);
            if (target == null) continue;

            boolean inHub = claims.isHub(player.getLocation());
            session.bossBar().name(bossBarTitle(player, step));

            if (!inHub || player.getWorld() != target.getWorld()) {
                removeCallout(session);
                continue;
            }

            if (step.proximityTrigger() && horizontalDistanceSq(player.getLocation(), target) <= PROXIMITY_RADIUS_SQ) {
                completeStep(player, step);
                continue;
            }

            ensureAndBobCallout(player, session, target, bob);
            renderGuideTrail(player, target);
        }
    }

    public void shutdown() {
        for (Map.Entry<UUID, TutorialSession> entry : sessions.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) player.hideBossBar(entry.getValue().bossBar());
            removeCallout(entry.getValue());
        }
        sessions.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Use /tutorial dentro do jogo.");
            return true;
        }
        if (args.length == 0) {
            if (BedrockForms.isBedrock(player) && sessions.containsKey(player.getUniqueId())) {
                TutorialSession active = sessions.get(player.getUniqueId());
                BedrockForms.sendSimple(plugin, player, "✦ Tour do Nemeton",
                        "Passo atual (" + active.step().displayNumber() + "/" + TutorialStep.totalSteps() + "):\n"
                                + active.step().bossBarGoal() + "\n" + active.step().calloutDetail(),
                        idx -> {
                            if (idx == 0) skipCurrentStep(player);
                            else if (idx == 1) restart(player);
                            else if (idx == 2) stop(player, true);
                        },
                        "Avançar passo", "Reiniciar tour", "Pausar / sair", "Continuar");
                return true;
            }
            startOrResume(player, false);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "proximo", "avancar", "avançar", "next" -> skipCurrentStep(player);
            case "pular", "sair", "parar", "cancelar", "skip" -> stop(player, true);
            case "reiniciar", "reset", "recomecar", "recomeçar" -> restart(player);
            default -> player.sendMessage("§eUse §f/tutorial §7(iniciar/retomar) · §f/tutorial proximo §7· §f/tutorial pular §7· §f/tutorial reiniciar");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) return List.of();
        return List.of("proximo", "pular", "reiniciar").stream()
                .filter(opt -> opt.startsWith(args[0].toLowerCase(Locale.ROOT)))
                .toList();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        TutorialSession session = sessions.get(player.getUniqueId());
        if (session == null) return;
        String raw = event.getMessage().trim();
        if (!raw.startsWith("/")) return;
        String base = raw.substring(1).split("\\s+")[0];
        int colon = base.indexOf(':');
        if (colon >= 0) base = base.substring(colon + 1);
        TutorialStep matched = TutorialStep.forCommand(base).orElse(null);
        if (matched == session.step()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) completeStep(player, matched);
            }, 12L);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        stop(event.getPlayer(), false);
    }

    private void completeStep(Player player, TutorialStep completed) {
        TutorialSession session = sessions.get(player.getUniqueId());
        if (session == null || session.step() != completed) return;

        grantAdvancement(player, stepAdvancementKeys.get(completed));
        if (!advancementsLoaded) {
            player.showTitle(Title.title(
                    Component.text("✦ " + completed.toastTitle(), NamedTextColor.GREEN),
                    Component.text(completed.toastDescription(), NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(2), Duration.ofMillis(350))));
        }

        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.35f);
        player.spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1.2, 0), 10, 0.45, 0.4, 0.45, 0.02);

        Optional<TutorialStep> nextOpt = completed.next();
        if (nextOpt.isEmpty()) {
            finishTutorial(player, session);
            return;
        }

        TutorialStep next = nextOpt.get();
        player.getPersistentDataContainer().set(savedStepKey, PersistentDataType.INTEGER, next.index());
        session.setStep(next);
        session.bossBar().progress(progressFor(next));
        session.bossBar().name(bossBarTitle(player, next));
        refreshCallout(player, session);
        player.sendActionBar(Component.text("✓ " + completed.toastTitle() + " · Próximo: " + next.bossBarGoal(), NamedTextColor.GREEN));
    }

    private void finishTutorial(Player player, TutorialSession session) {
        sessions.remove(player.getUniqueId());
        player.hideBossBar(session.bossBar());
        removeCallout(session);

        player.getPersistentDataContainer().set(savedStepKey, PersistentDataType.INTEGER, 0);
        player.getPersistentDataContainer().set(completedKey, PersistentDataType.BYTE, (byte) 1);

        boolean firstCompletion = !player.getPersistentDataContainer().has(rewardedKey, PersistentDataType.BYTE);
        if (firstCompletion) {
            player.getPersistentDataContainer().set(rewardedKey, PersistentDataType.BYTE, (byte) 1);
            giveItem(player, new ItemStack(Material.BREAD, 8));
            giveItem(player, new ItemStack(Material.TORCH, 16));
            giveItem(player, new ItemStack(Material.EMERALD, 1));
        }

        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.1f);
        player.spawnParticle(Particle.FIREWORK, player.getLocation().add(0, 1.6, 0), 18, 0.6, 0.6, 0.6, 0.04);
        player.sendMessage("§a§l🌟 Tour da Clareira concluído! §7Você já domina Santuário, Enxada, Mercado, Clãs, 4 Bosses, Coroa e Apoiador.");
        if (firstCompletion) {
            player.sendMessage("§7Lembrança de boas-vindas entregue: §f8 Pães, 16 Tochas e 1 Esmeralda§7. Bom jogo!");
        }
    }

    private void refreshCallout(Player player, TutorialSession session) {
        removeCallout(session);
        Location target = stationLocation(session.step());
        if (target == null || !claims.isHub(player.getLocation()) || player.getWorld() != target.getWorld()) return;
        ensureAndBobCallout(player, session, target, 0.0);
    }

    private void ensureAndBobCallout(Player player, TutorialSession session, Location target, double bobY) {
        TutorialStep step = session.step();
        Location desired = target.clone().add(0, step.calloutHeightOffset() + bobY, 0);
        TextDisplay current = session.callout();
        if (current != null && current.isValid() && current.getWorld() == desired.getWorld()) {
            current.teleport(desired);
            return;
        }
        removeCallout(session);
        desired.getChunk().load();
        TextDisplay spawned = desired.getWorld().spawn(desired, TextDisplay.class, display -> {
            display.setVisibleByDefault(false);
            display.setPersistent(false);
            display.getPersistentDataContainer().set(calloutKey, PersistentDataType.STRING, player.getUniqueId().toString());
            display.text(calloutComponent(step));
            display.setBillboard(Display.Billboard.CENTER);
            display.setShadowed(true);
            display.setSeeThrough(true);
            display.setLineWidth(230);
            display.setViewRange(4.0f);
            display.setBackgroundColor(Color.fromARGB(205, 11, 22, 17));
            display.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0), new AxisAngle4f(),
                    new Vector3f(1.25f, 1.25f, 1.25f), new AxisAngle4f()));
        });
        player.showEntity(plugin, spawned);
        session.setCallout(spawned);
    }

    private void removeCallout(TutorialSession session) {
        TextDisplay display = session.callout();
        session.setCallout(null);
        if (display != null && display.isValid()) {
            display.remove();
        }
    }

    private void renderGuideTrail(Player player, Location target) {
        Location start = player.getLocation();
        double dx = target.getX() - start.getX();
        double dz = target.getZ() - start.getZ();
        double dist = Math.hypot(dx, dz);
        if (dist < 2.2) return;

        double maxDraw = Math.min(dist - 1.2, TRAIL_MAX_DISTANCE);
        double ux = dx / dist;
        double uz = dz / dist;
        double phase = (tickCounter % 4) * 0.35;
        Particle.DustOptions primary = new Particle.DustOptions(TRAIL_COLOR, 0.72f);
        Particle.DustOptions accent = new Particle.DustOptions(TRAIL_ACCENT, 0.85f);
        double baseY = settings.hub().y() + 0.25;

        int i = 0;
        for (double d = 1.4 + phase; d <= maxDraw; d += 1.4) {
            double px = start.getX() + ux * d;
            double pz = start.getZ() + uz * d;
            double py = Math.max(baseY, start.getY() + 0.25);
            player.spawnParticle(Particle.DUST, px, py, pz, 1, 0, 0, 0, 0, (i++ % 3 == 0) ? accent : primary);
        }
    }

    private Component bossBarTitle(Player player, TutorialStep step) {
        String prefix = "✦ Tour (" + step.displayNumber() + "/" + TutorialStep.totalSteps() + ") • ";
        if (!claims.isHub(player.getLocation())) {
            return Component.text(prefix + "Volte à Clareira (/nemeton) ou " + step.bossBarGoal(), NamedTextColor.YELLOW);
        }
        return Component.text(prefix, TextColor.color(0xF5B349))
                .append(Component.text(step.bossBarGoal(), NamedTextColor.WHITE));
    }

    private Component calloutComponent(TutorialStep step) {
        return Component.text("⬇ PASSO " + step.displayNumber() + "/" + TutorialStep.totalSteps() + " • "
                        + step.toastTitle().toUpperCase(Locale.ROOT) + " ⬇\n", TextColor.color(0xF5B349))
                .append(Component.text(step.calloutAction() + "\n", TextColor.color(0x4ADE80)))
                .append(Component.text(step.calloutDetail(), NamedTextColor.GRAY));
    }

    private float progressFor(TutorialStep step) {
        return Math.max(0.05f, Math.min(1.0f, (float) step.displayNumber() / TutorialStep.totalSteps()));
    }

    private Location stationLocation(TutorialStep step) {
        World world = Bukkit.getWorld(settings.hub().world());
        if (world == null) return null;
        int cx = (int) Math.floor(settings.hub().centerX());
        int cz = (int) Math.floor(settings.hub().centerZ());
        int baseY = (int) Math.floor(settings.hub().y()) - 1;
        return new Location(world, cx + step.dx() + 0.5, baseY + 1.0, cz + step.dz() + 0.5);
    }

    private void grantAdvancement(Player player, NamespacedKey key) {
        if (!advancementsLoaded) return;
        Advancement adv = Bukkit.getAdvancement(key);
        if (adv == null) return;
        AdvancementProgress progress = player.getAdvancementProgress(adv);
        if (!progress.isDone()) {
            progress.awardCriteria("done");
        }
    }

    private void revokeTutorialAdvancements(Player player) {
        if (!advancementsLoaded) return;
        for (NamespacedKey key : stepAdvancementKeys.values()) {
            Advancement adv = Bukkit.getAdvancement(key);
            if (adv == null) continue;
            AdvancementProgress progress = player.getAdvancementProgress(adv);
            for (String criterion : List.copyOf(progress.getAwardedCriteria())) {
                progress.revokeCriteria(criterion);
            }
        }
    }

    private double horizontalDistanceSq(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private void giveItem(Player player, ItemStack item) {
        player.getInventory().addItem(item).values()
                .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    private static final class TutorialSession {
        private TutorialStep step;
        private final BossBar bossBar;
        private TextDisplay callout;

        private TutorialSession(TutorialStep step, BossBar bossBar, TextDisplay callout) {
            this.step = step;
            this.bossBar = bossBar;
            this.callout = callout;
        }

        private TutorialStep step() { return step; }
        private void setStep(TutorialStep step) { this.step = step; }
        private BossBar bossBar() { return bossBar; }
        private TextDisplay callout() { return callout; }
        private void setCallout(TextDisplay callout) { this.callout = callout; }
    }
}
