package dev.nemeton.service;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import dev.nemeton.config.Settings;
import dev.nemeton.domain.JourneyMilestone;
import dev.nemeton.domain.TutorialChapter;
import dev.nemeton.integration.BedrockForms;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.*;
import java.util.logging.Level;

public final class TutorialService implements Listener, TabExecutor {
    private static final Set<Material> SHELTER_BLOCKS = EnumSet.of(
            Material.CHEST, Material.TRAPPED_CHEST, Material.BARREL,
            Material.FURNACE, Material.BLAST_FURNACE, Material.SMOKER
    );
    private static final Set<Material> CURRENCY_ITEMS = EnumSet.of(
            Material.EMERALD, Material.EMERALD_BLOCK,
            Material.DIAMOND, Material.DIAMOND_BLOCK
    );

    private final JavaPlugin plugin;
    private final ServerState state;
    private final ClaimService claims;
    private final MarketService market;
    private final NemetonPlusService plus;
    private final CrownService crown;
    private final SupporterService supporters;
    private final TutorialCinematicRunner cinematic;
    private final TutorialDioramaRunner dioramas;

    private final NamespacedKey mutedKey;
    private final NamespacedKey rootAdvancementKey;
    private final Map<JourneyMilestone, NamespacedKey> milestoneAdvancementKeys = new EnumMap<>(JourneyMilestone.class);
    private final Map<JourneyMilestone, NamespacedKey> milestoneFlagKeys = new EnumMap<>(JourneyMilestone.class);
    private volatile boolean advancementsLoaded;

    public TutorialService(JavaPlugin plugin, Settings settings, ServerState state, ClaimService claims,
                           TeleportService teleports, MarketService market, NemetonPlusService plus,
                           CrownService crown, SupporterService supporters) {
        this.plugin = plugin;
        this.state = state;
        this.claims = claims;
        this.market = market;
        this.plus = plus;
        this.crown = crown;
        this.supporters = supporters;
        this.cinematic = new TutorialCinematicRunner(plugin, settings, claims, teleports);
        this.dioramas = new TutorialDioramaRunner(plugin, plus, teleports);
        this.mutedKey = new NamespacedKey(plugin, "tutorial_tips_muted");
        this.rootAdvancementKey = new NamespacedKey("nemeton", "tutorial/root");
        for (JourneyMilestone milestone : JourneyMilestone.values()) {
            milestoneAdvancementKeys.put(milestone, new NamespacedKey("nemeton", milestone.advancementPath()));
            milestoneFlagKeys.put(milestone, new NamespacedKey(plugin, milestone.pdcFlagKey()));
        }
    }

    @SuppressWarnings("deprecation")
    public void registerAdvancements() {
        try {
            if (Bukkit.getAdvancement(rootAdvancementKey) == null) {
                Bukkit.getUnsafe().loadAdvancement(rootAdvancementKey, JourneyMilestone.rootAdvancementJson());
            }
            for (JourneyMilestone milestone : JourneyMilestone.values()) {
                NamespacedKey key = milestoneAdvancementKeys.get(milestone);
                if (Bukkit.getAdvancement(key) == null) {
                    Bukkit.getUnsafe().loadAdvancement(key, milestone.toAdvancementJson());
                }
            }
            advancementsLoaded = true;
            plugin.getLogger().info("Jornada do Nemeton carregada (" + JourneyMilestone.values().length + " marcos, "
                    + TutorialChapter.values().length + " capítulos).");
        } catch (Throwable error) {
            advancementsLoaded = false;
            plugin.getLogger().log(Level.WARNING, "Toasts nativos indisponíveis; usando fallback de Title/ActionBar.", error);
        }
    }

    public void queueFirstJoinIntro(Player player) {
        if (hasMilestone(player, JourneyMilestone.INTRO_WATCHED)) return;
        cinematic.queueFirstJoinIntro(player, this::onIntroCompleted);
    }

    public void startIntro(Player player, boolean firstJoin) {
        dioramas.stop(player.getUniqueId());
        cinematic.start(player, firstJoin, this::onIntroCompleted);
    }

    public void openChaptersMenu(Player player) {
        if (cinematic.isActive(player.getUniqueId())) {
            cinematic.skip(player, true);
            return;
        }
        if (BedrockForms.isBedrock(player)) {
            if (openBedrockMenu(player)) return;
        }
        openJavaMenu(player);
    }

    public void playChapterDemo(Player player, TutorialChapter chapter) {
        if (chapter == TutorialChapter.INTRO) {
            startIntro(player, false);
            return;
        }
        if (cinematic.isActive(player.getUniqueId())) {
            cinematic.skip(player, false);
        }
        dioramas.start(player, chapter);
    }

    public void onEnteredWilds(Player player) {
        if (cinematic.isActive(player.getUniqueId())) return;
        grantMilestone(player, JourneyMilestone.ENTERED_WILDS, true);
    }

    public void onSanctuaryClaimed(Player player) {
        markMilestoneQuiet(player, JourneyMilestone.BASE_EXPOSED_HINT);
        grantMilestone(player, JourneyMilestone.FIRST_SANCTUARY, true);
    }

    public void onEssenceFound(Player player) {
        grantMilestone(player, JourneyMilestone.FIRST_ESSENCE, true);
    }

    public void tick() {
        if (cinematic.hasActiveWork()) {
            cinematic.tick();
        }
        if (dioramas.hasActiveWork()) {
            dioramas.tick();
        }
    }

    public void shutdown() {
        cinematic.shutdown();
        dioramas.shutdown();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Use /tutorial dentro do jogo.");
            return true;
        }
        if (args.length == 0) {
            openChaptersMenu(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "intro", "voo", "cinematica", "cena" -> startIntro(player, false);
            case "demo", "ver", "diorama" -> {
                if (args.length < 2) {
                    openChaptersMenu(player);
                    return true;
                }
                TutorialChapter chapter = TutorialChapter.byKey(args[1]).orElse(null);
                if (chapter == null) {
                    player.sendMessage("§eCapítulos disponíveis: §fintro, santuario, mercado, cerco, bosses, coroa");
                    return true;
                }
                playChapterDemo(player, chapter);
            }
            case "pular", "sair", "parar", "skip", "cancelar" -> {
                boolean stoppedCinematic = cinematic.skip(player, true);
                boolean stoppedDiorama = dioramas.isActive(player.getUniqueId());
                if (stoppedDiorama) dioramas.stop(player.getUniqueId());
                if (!stoppedCinematic && !stoppedDiorama) {
                    player.sendMessage("§7Nenhuma cena ou diorama ativo agora. Abra os capítulos com §f/tutorial§7.");
                }
            }
            case "silenciar", "mudo", "mute", "dicas" -> toggleMuted(player);
            case "reiniciar", "reset", "recomecar", "recomeçar" -> resetProgress(player);
            default -> {
                Optional<TutorialChapter> direct = TutorialChapter.byKey(sub);
                if (direct.isPresent()) {
                    playChapterDemo(player, direct.get());
                } else {
                    player.sendMessage("§eUse §f/tutorial §7(capítulos) · §f/tutorial intro §7· §f/tutorial demo <capítulo> §7· §f/tutorial silenciar §7· §f/tutorial reiniciar");
                }
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("intro", "demo", "pular", "silenciar", "reiniciar").stream()
                    .filter(opt -> opt.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && List.of("demo", "ver", "diorama").contains(args[0].toLowerCase(Locale.ROOT))) {
            return Arrays.stream(TutorialChapter.values())
                    .map(TutorialChapter::key)
                    .filter(opt -> opt.startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        cinematic.recoverIfInterrupted(event.getPlayer());
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        if (!cinematic.isActive(event.getPlayer().getUniqueId())) return;
        if (event.getInput().isSneak()) {
            cinematic.handleSneakInput(event.getPlayer());
        }
    }

    @EventHandler
    public void onToggleSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking() && cinematic.isActive(event.getPlayer().getUniqueId())) {
            cinematic.handleSneakInput(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStopSpectating(PlayerStopSpectatingEntityEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (!cinematic.isActive(id) || cinematic.isAuthorizedTransition(id)) return;
        event.setCancelled(true);
        if (!cinematic.isWithinSkipGrace(id)) {
            cinematic.handleSneakInput(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        if (cinematic.isActive(id) && !cinematic.isAuthorizedTransition(id)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        if (cinematic.isActive(id) && !cinematic.isAuthorizedTransition(id)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        String raw = event.getMessage().trim();
        if (!raw.startsWith("/")) return;
        String[] parts = raw.substring(1).split("\\s+");
        String base = parts[0].toLowerCase(Locale.ROOT);
        int colon = base.indexOf(':');
        if (colon >= 0) base = base.substring(colon + 1);

        if (cinematic.isActive(player.getUniqueId())) {
            boolean isSkip = List.of("tutorial", "jornada", "aprender", "tour").contains(base)
                    && parts.length >= 2
                    && List.of("pular", "sair", "parar", "skip", "cancelar").contains(parts[1].toLowerCase(Locale.ROOT));
            if (!isSkip) {
                event.setCancelled(true);
                player.sendActionBar(Component.text("Segure Shift ou use /tutorial pular para sair da cena.", NamedTextColor.YELLOW));
            }
            return;
        }

        JourneyMilestone.forCommand(base).ifPresent(milestone ->
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) grantMilestone(player, milestone, true);
                }, 10L));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE || cinematic.isActive(player.getUniqueId())) return;
        if (hasMilestone(player, JourneyMilestone.BASE_EXPOSED_HINT)
                || hasMilestone(player, JourneyMilestone.FIRST_SANCTUARY)
                || isMuted(player)) {
            return;
        }
        Material type = event.getBlockPlaced().getType();
        if (!SHELTER_BLOCKS.contains(type) && !type.name().endsWith("_BED")) return;

        Location loc = event.getBlockPlaced().getLocation();
        if (claims.isHub(loc)) return;
        if (claims.sanctuaryUsedBlocks(player.getUniqueId()) > 0) return;
        if (state.sanctuaryOwnerAt(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockZ()).isPresent()) return;
        if (state.clanAt(loc).isPresent()) return;

        grantMilestone(player, JourneyMilestone.BASE_EXPOSED_HINT, true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (cinematic.isActive(player.getUniqueId())) return;
        ItemStack stack = event.getItem().getItemStack();
        if (CURRENCY_ITEMS.contains(stack.getType())) {
            grantMilestone(player, JourneyMilestone.FIRST_CURRENCY, true);
        } else if (NemetonPlusService.ROOT_ESSENCE.equals(plus.plusId(stack))) {
            grantMilestone(player, JourneyMilestone.FIRST_ESSENCE, true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof ChapterMenuHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof ChapterMenuHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;

        int raw = event.getRawSlot();
        if (raw == TutorialChapter.CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        if (raw == TutorialChapter.MUTE_SLOT) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.15f);
            toggleMuted(player);
            openJavaMenu(player);
            return;
        }
        if (raw == TutorialChapter.RESET_SLOT) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 0.95f);
            resetProgress(player);
            openJavaMenu(player);
            return;
        }

        Optional<TutorialChapter> clicked = TutorialChapter.byGuiSlot(raw);
        if (clicked.isEmpty()) return;
        TutorialChapter chapter = clicked.get();
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.75f, 1.2f);
        player.closeInventory();

        if (event.isRightClick()) {
            executeChapterAction(player, chapter, event.isShiftClick());
        } else {
            playChapterDemo(player, chapter);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cinematic.abortOnExit(event.getPlayer());
        dioramas.stop(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onKick(PlayerKickEvent event) {
        cinematic.abortOnExit(event.getPlayer());
        dioramas.stop(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        cinematic.abortOnExit(event.getEntity());
        dioramas.stop(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        cinematic.abortOnExit(event.getPlayer());
        dioramas.stop(event.getPlayer().getUniqueId());
    }

    private void onIntroCompleted(Player player) {
        boolean firstTime = !hasMilestone(player, JourneyMilestone.INTRO_WATCHED);
        grantMilestone(player, JourneyMilestone.INTRO_WATCHED, false);
        if (firstTime) {
            player.sendMessage("§a✦ Bem-vindo ao §eNemeton§a! §7Você está livre: atravesse qualquer portão para jogar ou abra §f/tutorial §7quando quiser ver Dioramas 3D dos sistemas.");
        }
    }

    private void openJavaMenu(Player player) {
        Inventory inv = Bukkit.createInventory(new ChapterMenuHolder(), TutorialChapter.GUI_SIZE,
                Component.text(TutorialChapter.GUI_TITLE, TextColor.color(0x4ADE80)));

        ItemStack filler = panelGlass();
        for (int i = 0; i < TutorialChapter.GUI_SIZE; i++) {
            inv.setItem(i, filler);
        }

        Set<JourneyMilestone> done = completedMilestones(player);
        boolean master = done.contains(JourneyMilestone.MASTER_OF_CLEARING);
        inv.setItem(TutorialChapter.PROGRESS_SLOT, progressBadge(done.size(), JourneyMilestone.values().length, master, isMuted(player)));

        for (TutorialChapter chapter : TutorialChapter.values()) {
            boolean completed = done.contains(chapter.linkedMilestone());
            inv.setItem(chapter.guiSlot(), chapterIcon(chapter, completed));
        }

        inv.setItem(TutorialChapter.MUTE_SLOT, muteButton(isMuted(player)));
        inv.setItem(TutorialChapter.CLOSE_SLOT, simpleButton(Material.BARRIER, "§cFechar", List.of("§7Voltar ao jogo.")));
        inv.setItem(TutorialChapter.RESET_SLOT, simpleButton(Material.RECOVERY_COMPASS, "§eReiniciar Conquistas",
                List.of("§7Limpa os marcos da Jornada", "§7para rever os Toasts novamente.")));

        player.openInventory(inv);
    }

    private boolean openBedrockMenu(Player player) {
        Set<JourneyMilestone> done = completedMilestones(player);
        boolean muted = isMuted(player);
        String header = "Progresso: " + done.size() + "/" + JourneyMilestone.values().length + " marcos\n"
                + "Dicas orgânicas no survival: " + (muted ? "Silenciadas" : "Ativas")
                + "\nEscolha um capítulo para ver o Diorama 3D ou abrir o sistema:";

        TutorialChapter[] chapters = TutorialChapter.values();
        String[] buttons = new String[chapters.length + 2];
        for (int i = 0; i < chapters.length; i++) {
            String mark = done.contains(chapters[i].linkedMilestone()) ? "✓ " : "◇ ";
            buttons[i] = mark + chapters[i].title();
        }
        buttons[chapters.length] = muted ? "🔔 Reativar dicas orgânicas" : "🔕 Silenciar dicas orgânicas";
        buttons[chapters.length + 1] = "🔄 Reiniciar conquistas";

        return BedrockForms.sendSimple(plugin, player, TutorialChapter.GUI_TITLE, header, idx -> {
            if (idx >= 0 && idx < chapters.length) {
                openBedrockChapterDetail(player, chapters[idx]);
            } else if (idx == chapters.length) {
                toggleMuted(player);
            } else if (idx == chapters.length + 1) {
                resetProgress(player);
            }
        }, buttons);
    }

    private void openBedrockChapterDetail(Player player, TutorialChapter chapter) {
        String content = chapter.subtitle() + "\n\n" + String.join("\n", chapter.loreLines());
        if (chapter == TutorialChapter.CROWN_SUPPORTER) {
            BedrockForms.sendSimple(plugin, player, "✦ " + chapter.title(), content, idx -> {
                if (idx == 0) playChapterDemo(player, chapter);
                else if (idx == 1) supporters.openSupporterPanel(player);
                else if (idx == 2) crown.showRanking(player);
                else if (idx == 3) openBedrockMenu(player);
            }, "▶ " + chapter.demoLabel(), "✨ Abrir /apoiador", "👑 Ver /coroa", "← Voltar");
            return;
        }
        BedrockForms.sendSimple(plugin, player, "✦ " + chapter.title(), content, idx -> {
            if (idx == 0) playChapterDemo(player, chapter);
            else if (idx == 1) executeChapterAction(player, chapter, false);
            else if (idx == 2) openBedrockMenu(player);
        }, "▶ " + chapter.demoLabel(), "✦ " + chapter.actionLabel(), "← Voltar");
    }

    private void executeChapterAction(Player player, TutorialChapter chapter, boolean secondary) {
        switch (chapter) {
            case INTRO -> {
                if (claims.isHub(player.getLocation())) startIntro(player, false);
                else player.performCommand("nemeton");
            }
            case SANCTUARY -> {
                if (!claims.isHub(player.getLocation()) && player.getInventory().getItemInMainHand().getType().isAir()) {
                    player.performCommand("santuario marcar");
                } else {
                    player.performCommand("santuario ajuda");
                }
            }
            case MARKET -> market.openMarket(player);
            case CLANS_SIEGE -> player.performCommand("cerco ajuda");
            case BOSSES_PLUS -> plus.openItemsCatalog(player);
            case CROWN_SUPPORTER -> {
                if (secondary) crown.showRanking(player);
                else supporters.openSupporterPanel(player);
            }
        }
    }

    private void grantMilestone(Player player, JourneyMilestone milestone, boolean notifyTip) {
        if (hasMilestone(player, milestone)) return;

        markMilestoneQuiet(player, milestone);
        grantAdvancement(player, rootAdvancementKey);
        grantAdvancement(player, milestoneAdvancementKeys.get(milestone));

        if (!advancementsLoaded) {
            player.showTitle(Title.title(
                    Component.text("✦ " + milestone.toastTitle(), NamedTextColor.GREEN),
                    Component.text(milestone.toastDescription(), NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(2), Duration.ofMillis(300))));
        }

        playMilestoneCelebration(player, milestone);

        if (notifyTip && !isMuted(player) && !milestone.chatTip().isBlank()) {
            player.sendMessage(milestone.chatTip());
        }

        if (milestone != JourneyMilestone.MASTER_OF_CLEARING
                && !hasMilestone(player, JourneyMilestone.MASTER_OF_CLEARING)
                && JourneyMilestone.qualifiesForMastery(completedMilestones(player))) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    grantMilestone(player, JourneyMilestone.MASTER_OF_CLEARING, true);
                }
            }, 30L);
        }
    }

    private void playMilestoneCelebration(Player player, JourneyMilestone milestone) {
        Location loc = player.getLocation().add(0, 1.2, 0);
        switch (milestone.frame()) {
            case "challenge" -> {
                player.playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.85f, 1.1f);
                player.spawnParticle(Particle.TOTEM_OF_UNDYING, loc, 28, 0.65, 0.65, 0.65, 0.08);
                player.spawnParticle(Particle.END_ROD, loc, 18, 0.55, 0.6, 0.55, 0.04);
            }
            case "goal" -> {
                player.playSound(loc, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.85f, 1.25f);
                player.playSound(loc, Sound.ENTITY_PLAYER_LEVELUP, 0.55f, 1.35f);
                player.spawnParticle(Particle.END_ROD, loc, 16, 0.5, 0.5, 0.5, 0.03);
                player.spawnParticle(Particle.HAPPY_VILLAGER, loc, 12, 0.5, 0.4, 0.5, 0.02);
            }
            default -> {
                player.playSound(loc, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.3f);
                player.spawnParticle(Particle.HAPPY_VILLAGER, loc, 8, 0.4, 0.35, 0.4, 0.02);
            }
        }
    }

    private void markMilestoneQuiet(Player player, JourneyMilestone milestone) {
        player.getPersistentDataContainer().set(milestoneFlagKeys.get(milestone), PersistentDataType.BYTE, (byte) 1);
    }

    private boolean hasMilestone(Player player, JourneyMilestone milestone) {
        return player.getPersistentDataContainer().has(milestoneFlagKeys.get(milestone), PersistentDataType.BYTE);
    }

    private Set<JourneyMilestone> completedMilestones(Player player) {
        Set<JourneyMilestone> done = EnumSet.noneOf(JourneyMilestone.class);
        for (JourneyMilestone milestone : JourneyMilestone.values()) {
            if (hasMilestone(player, milestone)) {
                done.add(milestone);
            }
        }
        return done;
    }

    private boolean isMuted(Player player) {
        return player.getPersistentDataContainer().has(mutedKey, PersistentDataType.BYTE);
    }

    private void toggleMuted(Player player) {
        if (isMuted(player)) {
            player.getPersistentDataContainer().remove(mutedKey);
            player.sendMessage("§a✦ Dicas orgânicas no survival REATIVADAS.");
        } else {
            player.getPersistentDataContainer().set(mutedKey, PersistentDataType.BYTE, (byte) 1);
            player.sendMessage("§e🔕 Dicas orgânicas silenciadas. Os Capítulos e Dioramas 3D continuam disponíveis em §f/tutorial§e.");
        }
    }

    private void resetProgress(Player player) {
        for (JourneyMilestone milestone : JourneyMilestone.values()) {
            player.getPersistentDataContainer().remove(milestoneFlagKeys.get(milestone));
            revokeAdvancement(player, milestoneAdvancementKeys.get(milestone));
        }
        player.sendMessage("§a✦ Conquistas da Jornada reiniciadas! Os marcos e Toasts serão exibidos novamente conforme você jogar.");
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

    private void revokeAdvancement(Player player, NamespacedKey key) {
        if (!advancementsLoaded) return;
        Advancement adv = Bukkit.getAdvancement(key);
        if (adv == null) return;
        AdvancementProgress progress = player.getAdvancementProgress(adv);
        for (String criterion : List.copyOf(progress.getAwardedCriteria())) {
            progress.revokeCriteria(criterion);
        }
    }

    private ItemStack chapterIcon(TutorialChapter chapter, boolean completed) {
        Material mat = Material.matchMaterial(chapter.materialName());
        ItemStack stack = new ItemStack(mat != null ? mat : Material.BOOK);
        ItemMeta meta = stack.getItemMeta();
        String badge = completed ? "§a✓ " : "§e◇ ";
        meta.displayName(Component.text(badge + chapter.title(), TextColor.color(chapter.accentHex())));
        List<Component> lore = new ArrayList<>();
        for (String line : chapter.loreLines()) {
            lore.add(Component.text("§7" + line));
        }
        lore.add(Component.empty());
        lore.add(Component.text("§a▶ Clique Esq.: §f" + chapter.demoLabel()));
        lore.add(Component.text("§e✦ Clique Dir.: §f" + chapter.actionLabel()));
        if (chapter == TutorialChapter.CROWN_SUPPORTER) {
            lore.add(Component.text("§6👑 Shift + Dir.: §fVer ranking /coroa"));
        }
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        if (completed) {
            meta.setEnchantmentGlintOverride(true);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack progressBadge(int done, int total, boolean master, boolean muted) {
        ItemStack stack = new ItemStack(master ? Material.NETHER_STAR : Material.COMPASS);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(master ? "§6✦ Mestre da Clareira" : "§a✦ Sua Jornada no Nemeton"));
        meta.lore(List.of(
                Component.text("§7Marcos orgânicos: §f" + done + "/" + total),
                Component.text("§7Dicas no survival: " + (muted ? "§eSilenciadas" : "§aAtivas")),
                Component.empty(),
                Component.text("§7Escolha qualquer capítulo ao lado"),
                Component.text("§7para ver um §aDiorama 3D §7ou abrir o sistema.")
        ));
        if (master) meta.setEnchantmentGlintOverride(true);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack muteButton(boolean muted) {
        return simpleButton(
                muted ? Material.GRAY_DYE : Material.BELL,
                muted ? "§e🔕 Dicas Silenciadas" : "§a🔔 Dicas Orgânicas: Ativas",
                List.of(muted ? "§7Clique para reativar dicas no survival."
                        : "§7Clique para silenciar dicas automáticas.")
        );
    }

    private ItemStack simpleButton(Material material, String name, List<String> lines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name));
        meta.lore(lines.stream().map(Component::text).toList());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack panelGlass() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        meta.displayName(Component.text(" "));
        pane.setItemMeta(meta);
        return pane;
    }

    private static final class ChapterMenuHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return Bukkit.createInventory(this, TutorialChapter.GUI_SIZE);
        }
    }
}
