package dev.nemeton.service;

import dev.nemeton.command.ChatHelpFormatter;
import dev.nemeton.config.Settings;
import dev.nemeton.domain.CheckpointRules;
import dev.nemeton.domain.Clan;
import dev.nemeton.domain.PlayerCheckpoint;
import dev.nemeton.integration.BedrockForms;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CheckpointService implements Listener, TabExecutor {
    public static final String TITLE_CHECKPOINTS = "Checkpoints • Seus Pontos";
    public static final String TITLE_CONFIRM_DELETE = "Remover Checkpoint?";
    public static final String TITLE_TPA_PICKER = "TPA • Escolher Jogador";
    public static final String TITLE_TPAHERE_PICKER = "TPA Aqui • Jogador";

    private static final int[] CHECKPOINT_SLOTS = {11, 12, 13, 14, 15};
    private static final int[] PICKER_SLOTS = {10, 11, 12, 13, 14, 15, 16};
    private static final Set<Material> HAZARD_BLOCKS = Set.of(
            Material.LAVA, Material.FIRE, Material.SOUL_FIRE,
            Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.MAGMA_BLOCK,
            Material.CACTUS, Material.SWEET_BERRY_BUSH, Material.POWDER_SNOW,
            Material.WITHER_ROSE, Material.POINTED_DRIPSTONE,
            Material.NETHER_PORTAL, Material.END_PORTAL
    );
    private static final Set<Material> SAFE_CLIMBABLE_SUPPORT = Set.of(
            Material.WATER, Material.LADDER, Material.VINE,
            Material.TWISTING_VINES, Material.TWISTING_VINES_PLANT,
            Material.WEEPING_VINES, Material.WEEPING_VINES_PLANT,
            Material.SCAFFOLDING
    );

    private final JavaPlugin plugin;
    private final Settings settings;
    private final ServerState state;
    private final NemetonRepository repository;
    private final TeleportService teleports;
    private final Map<UUID, Map<UUID, TpaRequest>> incomingByTarget = new ConcurrentHashMap<>();

    public CheckpointService(JavaPlugin plugin, Settings settings, ServerState state,
                             NemetonRepository repository, TeleportService teleports) {
        this.plugin = plugin;
        this.settings = settings;
        this.state = state;
        this.repository = repository;
        this.teleports = teleports;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Comando disponível apenas em jogo.");
            return true;
        }
        try {
            switch (command.getName().toLowerCase(Locale.ROOT)) {
                case "ponto" -> handlePonto(player, args);
                case "sethome" -> markCheckpoint(player, args.length == 0 ? CheckpointRules.DEFAULT_CHECKPOINT_NAME : args[0]);
                case "delhome" -> handleDelHome(player, args);
                case "tpa" -> handleTpaCommand(player, args, TpaMode.TO_TARGET);
                case "tpahere" -> handleTpaCommand(player, args, TpaMode.HERE);
                case "tpaccept" -> acceptTpa(player, args.length >= 1 ? args[0] : null);
                case "tpadeny" -> denyTpa(player, args.length >= 1 ? args[0] : null);
                default -> { return false; }
            }
        } catch (IllegalArgumentException exception) {
            player.sendMessage("§c" + exception.getMessage());
        } catch (Exception exception) {
            player.sendMessage("§cOcorreu um erro interno ao processar teleporte.");
            plugin.getLogger().severe("CheckpointService error: " + exception);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) return List.of();
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return switch (cmd) {
            case "ponto" -> {
                if (args.length == 1) {
                    List<String> options = new ArrayList<>(List.of("ajuda", "help", "lista", "marcar", "ir", "remover"));
                    state.checkpointsOf(player.getUniqueId()).forEach(cp -> options.add(cp.displayName()));
                    yield filterPrefix(options, prefix);
                }
                if (args.length == 2 && List.of("ir", "tp", "remover", "deletar", "apagar", "del", "marcar").contains(args[0].toLowerCase(Locale.ROOT))) {
                    yield filterPrefix(state.checkpointsOf(player.getUniqueId()).stream().map(PlayerCheckpoint::displayName).toList(), prefix);
                }
                yield List.of();
            }
            case "sethome", "delhome" -> args.length == 1
                    ? filterPrefix(state.checkpointsOf(player.getUniqueId()).stream().map(PlayerCheckpoint::displayName).toList(), prefix)
                    : List.of();
            case "tpa", "tpahere" -> {
                if (args.length != 1) yield List.of();
                List<String> options = new ArrayList<>(List.of("ajuda", "help"));
                onlineOthers(player).stream().map(Player::getName).forEach(options::add);
                yield filterPrefix(options, prefix);
            }
            case "tpaccept", "tpadeny" -> args.length == 1
                    ? filterPrefix(activeIncomingRequests(player.getUniqueId()).stream().map(TpaRequest::requesterName).toList(), prefix)
                    : List.of();
            default -> List.of();
        };
    }

    private void handlePonto(Player player, String[] args) {
        if (args.length == 0) {
            openCheckpointsUi(player);
            return;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "ajuda", "help" -> sendPontoHelp(player);
            case "lista", "list" -> sendCheckpointList(player);
            case "marcar", "definir", "set", "criar" -> {
                if (args.length < 2) {
                    throw new IllegalArgumentException("Use /ponto marcar <nome> (1–20 caracteres: letras, números, _ ou -).");
                }
                markCheckpoint(player, args[1]);
            }
            case "ir", "tp", "teleport" -> {
                if (args.length < 2) {
                    throw new IllegalArgumentException("Use /ponto ir <nome>.");
                }
                teleportToCheckpoint(player, args[1]);
            }
            case "remover", "deletar", "apagar", "del", "delete" -> {
                if (args.length < 2) {
                    throw new IllegalArgumentException("Use /ponto remover <nome>.");
                }
                deleteCheckpoint(player, args[1]);
            }
            default -> teleportToCheckpoint(player, args[0]);
        }
    }

    private void handleDelHome(Player player, String[] args) {
        if (args.length == 0) {
            if (BedrockForms.isBedrock(player)) {
                openCheckpointsUi(player);
                return;
            }
            throw new IllegalArgumentException("Use /delhome <nome> ou /ponto remover <nome>.");
        }
        deleteCheckpoint(player, args[0]);
    }

    private void handleTpaCommand(Player player, String[] args, TpaMode mode) {
        if (args.length == 0) {
            if (BedrockForms.isBedrock(player)) {
                openBedrockTpaPicker(player, mode);
            } else {
                openJavaTpaPicker(player, mode);
            }
            return;
        }
        if (ChatHelpFormatter.isHelpArg(args[0])) {
            sendTpaHelp(player);
            return;
        }
        sendTpaRequest(player, args[0], mode);
    }

    public void markCheckpoint(Player player, String rawName) {
        String cleanName = CheckpointRules.validateAndNormalizeName(rawName);
        if (teleports.isInCombat(player.getUniqueId())) {
            throw new IllegalArgumentException("Não é possível marcar checkpoint em combate.");
        }
        if (teleports.isPlayerInSiegeOrRaid(player)) {
            throw new IllegalArgumentException("Não é possível marcar checkpoint durante Cerco 24/7 ou Raid ativa.");
        }
        Location loc = player.getLocation();
        World world = loc.getWorld();
        if (world == null || !CheckpointRules.isAllowedEnvironment(world.getEnvironment())) {
            throw new IllegalArgumentException("Checkpoints só são permitidos no Overworld, Nether e The End.");
        }
        validateTerritoryAccess(player.getUniqueId(), loc);
        validateSafeLocation(loc);

        String key = cleanName.toLowerCase(Locale.ROOT);
        Optional<PlayerCheckpoint> existing = state.checkpoint(player.getUniqueId(), key);
        int max = settings.teleports().maxCheckpoints();
        CheckpointRules.ensureCanSaveCheckpoint(state.checkpointCount(player.getUniqueId()), existing.isPresent(), max);

        PlayerCheckpoint saved = PlayerCheckpoint.create(
                player.getUniqueId(),
                cleanName,
                world.getName(),
                loc.getX(),
                loc.getY(),
                loc.getZ(),
                loc.getYaw(),
                loc.getPitch(),
                existing.map(PlayerCheckpoint::createdAt).orElse(null),
                Instant.now());
        repository.upsertCheckpoint(saved);
        state.putCheckpoint(saved);

        String dimLabel = CheckpointRules.dimensionLabel(world.getEnvironment());
        int count = state.checkpointCount(player.getUniqueId());
        player.playSound(loc, Sound.BLOCK_LODESTONE_PLACE, 0.7f, 1.15f);
        player.sendMessage((existing.isPresent() ? "§a✦ Checkpoint atualizado: §f" : "§a✦ Checkpoint marcado: §f")
                + saved.displayName() + " §7(" + dimLabel + " · X " + saved.blockX() + ", Y " + saved.blockY() + ", Z " + saved.blockZ()
                + " · " + count + "/" + max + ")");
    }

    public void teleportToCheckpoint(Player player, String rawName) {
        String key = CheckpointRules.normalizeKey(rawName);
        PlayerCheckpoint cp = state.checkpoint(player.getUniqueId(), key)
                .orElseThrow(() -> new IllegalArgumentException("Checkpoint '" + rawName + "' não encontrado. Use /ponto lista."));

        Location initialDest = resolveCheckpointLocation(cp);
        validateCheckpointDestination(player, initialDest);

        Duration warmup = settings.teleports().warmup();
        Duration cooldown = settings.teleports().cooldown();
        String dimLabel = CheckpointRules.dimensionLabel(initialDest.getWorld().getEnvironment());

        teleports.scheduleTeleport(
                player,
                TeleportService.BUCKET_TELEPORT,
                warmup,
                cooldown,
                "§eTeleportando para §f" + cp.displayName() + " §7(" + dimLabel + ") §eem §f" + warmup.toSeconds() + "s§e. Fique parado.",
                () -> resolveCheckpointLocation(cp),
                () -> {
                    PlayerCheckpoint latest = state.checkpoint(player.getUniqueId(), key)
                            .orElseThrow(() -> new IllegalArgumentException("Checkpoint removido antes da chegada."));
                    validateCheckpointDestination(player, resolveCheckpointLocation(latest));
                },
                () -> player.sendMessage("§a✦ Você chegou ao checkpoint §f" + cp.displayName() + "§a."));
    }

    public void deleteCheckpoint(Player player, String rawName) {
        String key = CheckpointRules.normalizeKey(rawName);
        PlayerCheckpoint existing = state.checkpoint(player.getUniqueId(), key)
                .orElseThrow(() -> new IllegalArgumentException("Checkpoint '" + rawName + "' não encontrado."));
        repository.deleteCheckpoint(player.getUniqueId(), existing.nameLower());
        state.removeCheckpoint(player.getUniqueId(), existing.nameLower());
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 0.9f);
        player.sendMessage("§eCheckpoint §f" + existing.displayName() + " §eremovido ("
                + state.checkpointCount(player.getUniqueId()) + "/" + settings.teleports().maxCheckpoints() + ").");
    }

    public void sendTpaRequest(Player sender, String targetName, TpaMode mode) {
        Player target = findOnlinePlayer(targetName)
                .orElseThrow(() -> new IllegalArgumentException("Jogador '" + targetName + "' não encontrado online."));
        if (target.getUniqueId().equals(sender.getUniqueId())) {
            throw new IllegalArgumentException("Você não pode enviar pedido de teleporte para si mesmo.");
        }
        pruneExpired(target.getUniqueId());
        Map<UUID, TpaRequest> targetInbox = incomingByTarget.computeIfAbsent(target.getUniqueId(), ignored -> new ConcurrentHashMap<>());
        TpaRequest existing = targetInbox.get(sender.getUniqueId());
        if (existing != null && existing.expiresAt().isAfter(Instant.now())) {
            throw new IllegalArgumentException("Você já tem um pedido ativo para " + target.getName() + ".");
        }

        if (teleports.isInCombat(sender.getUniqueId())) {
            throw new IllegalArgumentException("Você está em combate. Aguarde sair de combate.");
        }
        if (teleports.isInCombat(target.getUniqueId())) {
            throw new IllegalArgumentException(target.getName() + " está em combate no momento.");
        }
        if (teleports.isPlayerInSiegeOrRaid(sender)) {
            throw new IllegalArgumentException("Teleporte bloqueado durante Cerco 24/7 ou Raid ativa.");
        }
        if (teleports.isPlayerInSiegeOrRaid(target)) {
            throw new IllegalArgumentException(target.getName() + " está em Cerco 24/7 ou Raid ativa.");
        }

        Player mover = mode == TpaMode.TO_TARGET ? sender : target;
        Player anchor = mode == TpaMode.TO_TARGET ? target : sender;
        long remainingCd = teleports.cooldownRemainingSeconds(mover.getUniqueId(), TeleportService.BUCKET_TELEPORT);
        if (remainingCd > 0 && mover.equals(sender)) {
            throw new IllegalArgumentException("Teleporte em cooldown. Aguarde " + TeleportService.formatRemaining(remainingCd) + ".");
        }

        Location dest = anchor.getLocation();
        if (dest.getWorld() == null || !CheckpointRules.isAllowedEnvironment(dest.getWorld().getEnvironment())) {
            throw new IllegalArgumentException("Teleporte permitido apenas no Overworld, Nether e The End.");
        }
        validateTerritoryAccess(mover.getUniqueId(), dest);
        if (mode == TpaMode.HERE) {
            validateSafeLocation(dest);
        }

        Duration expire = settings.teleports().tpaExpire();
        Instant now = Instant.now();
        TpaRequest request = new TpaRequest(sender.getUniqueId(), sender.getName(), target.getUniqueId(), mode, now, now.plus(expire));
        targetInbox.put(sender.getUniqueId(), request);

        long expireSec = expire.toSeconds();
        String cmdLabel = mode == TpaMode.TO_TARGET ? "/tpa" : "/tpahere";
        sender.sendMessage("§a✦ Pedido §f" + cmdLabel + " §aenviado para §f" + target.getName() + " §7(expira em " + expireSec + "s).");
        sender.playSound(sender.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.2f);

        notifyTargetOfTpa(sender, target, request, expireSec);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Map<UUID, TpaRequest> inbox = incomingByTarget.get(target.getUniqueId());
            if (inbox == null) return;
            if (inbox.remove(sender.getUniqueId(), request)) {
                Player onlineSender = Bukkit.getPlayer(sender.getUniqueId());
                if (onlineSender != null && onlineSender.isOnline()) {
                    onlineSender.sendMessage("§7Pedido " + cmdLabel + " para §f" + target.getName() + " §7expirou.");
                }
            }
        }, Math.max(20L, expireSec * 20L));
    }

    public void acceptTpa(Player target, String requesterName) {
        TpaRequest request = findMatchingRequest(target.getUniqueId(), requesterName);
        Player requester = Bukkit.getPlayer(request.requesterId());
        if (requester == null || !requester.isOnline()) {
            removeRequest(target.getUniqueId(), request);
            throw new IllegalArgumentException(request.requesterName() + " não está mais online.");
        }

        if (teleports.isInCombat(requester.getUniqueId()) || teleports.isInCombat(target.getUniqueId())) {
            throw new IllegalArgumentException("Teleporte bloqueado: um dos jogadores está em combate.");
        }
        if (teleports.isPlayerInSiegeOrRaid(requester) || teleports.isPlayerInSiegeOrRaid(target)) {
            throw new IllegalArgumentException("Teleporte bloqueado: Cerco 24/7 ou Raid ativa.");
        }

        Player mover = request.mode() == TpaMode.TO_TARGET ? requester : target;
        Player anchor = request.mode() == TpaMode.TO_TARGET ? target : requester;
        long moverCd = teleports.cooldownRemainingSeconds(mover.getUniqueId(), TeleportService.BUCKET_TELEPORT);
        if (moverCd > 0) {
            throw new IllegalArgumentException(mover.getName() + " ainda está em cooldown (" + TeleportService.formatRemaining(moverCd) + ").");
        }
        if (teleports.hasPending(mover.getUniqueId())) {
            throw new IllegalArgumentException(mover.getName() + " já tem um teleporte em andamento.");
        }
        validateTpaDestination(mover, anchor);
        removeRequest(target.getUniqueId(), request);

        Duration warmup = settings.teleports().warmup();
        Duration cooldown = settings.teleports().cooldown();

        teleports.scheduleTeleport(
                mover,
                TeleportService.BUCKET_TELEPORT,
                warmup,
                cooldown,
                "§eTeleporte até §f" + anchor.getName() + " §eem §f" + warmup.toSeconds() + "s§e. Fique parado.",
                () -> anchor.isOnline() ? anchor.getLocation().clone() : null,
                () -> {
                    if (!anchor.isOnline()) throw new IllegalArgumentException(anchor.getName() + " desconectou.");
                    if (teleports.isInCombat(anchor.getUniqueId())) throw new IllegalArgumentException(anchor.getName() + " entrou em combate.");
                    if (teleports.isPlayerInSiegeOrRaid(anchor)) throw new IllegalArgumentException(anchor.getName() + " está em Cerco ou Raid ativa.");
                    validateTpaDestination(mover, anchor);
                },
                () -> {
                    mover.sendMessage("§a✦ Teleportado até §f" + anchor.getName() + "§a.");
                    if (anchor.isOnline()) {
                        anchor.sendMessage("§a✦ §f" + mover.getName() + " §achegou até você.");
                    }
                });

        if (anchor.equals(target)) {
            target.sendMessage("§aPedido aceito! §f" + requester.getName() + " §7chega em " + warmup.toSeconds() + "s.");
        } else {
            requester.sendMessage("§a" + target.getName() + " aceitou seu /tpahere! §7Chegando em " + warmup.toSeconds() + "s.");
        }
    }

    public void denyTpa(Player target, String requesterName) {
        TpaRequest request = popMatchingRequest(target.getUniqueId(), requesterName);
        target.sendMessage("§ePedido de teleporte de §f" + request.requesterName() + " §erecusado.");
        Player requester = Bukkit.getPlayer(request.requesterId());
        if (requester != null && requester.isOnline()) {
            requester.sendMessage("§c" + target.getName() + " recusou seu pedido de teleporte.");
        }
    }

    public void openCheckpointsUi(Player player) {
        if (BedrockForms.isBedrock(player)) {
            openBedrockCheckpointsMenu(player);
            return;
        }
        openJavaCheckpointsGui(player);
    }

    private void openJavaCheckpointsGui(Player player) {
        List<PlayerCheckpoint> list = state.checkpointsOf(player.getUniqueId());
        int max = settings.teleports().maxCheckpoints();
        Map<Integer, String> slotToCheckpoint = new HashMap<>();
        Inventory inv = Bukkit.createInventory(new CheckpointHolder(slotToCheckpoint), 27, Component.text(TITLE_CHECKPOINTS));
        ItemStack frame = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < 27; i++) inv.setItem(i, frame);

        inv.setItem(4, uiItem(Material.COMPASS, "§a✦ Seus Checkpoints (" + list.size() + "/" + max + ")",
                "§7Limite igual para todos (§a0% Pay-to-Win§7).",
                "§7Dimensões: §fOverworld, Nether e The End§7.",
                "§7Warmup: §f" + settings.teleports().warmup().toSeconds() + "s §7· Cooldown: §f" + settings.teleports().cooldown().toSeconds() + "s"));

        for (int i = 0; i < CHECKPOINT_SLOTS.length; i++) {
            int slot = CHECKPOINT_SLOTS[i];
            if (i < list.size()) {
                PlayerCheckpoint cp = list.get(i);
                slotToCheckpoint.put(slot, cp.nameLower());
                inv.setItem(slot, checkpointItem(cp, true));
            } else if (i < max) {
                inv.setItem(slot, uiItem(Material.LIGHT_GRAY_STAINED_GLASS_PANE,
                        "§7Slot livre (" + (i + 1) + "/" + max + ")",
                        "§7Use §f/ponto marcar <nome>",
                        "§7ou §f/sethome [nome]§7."));
            }
        }

        inv.setItem(20, uiItem(Material.ENDER_PEARL, "§bPedir /tpa",
                "§7Escolher um jogador online",
                "§7para ir até ele."));
        inv.setItem(22, uiItem(Material.LODESTONE, "§aMarcar local atual",
                "§7Clique para marcar §fcasa §7aqui",
                "§7ou use §f/ponto marcar <nome>§7."));
        inv.setItem(24, uiItem(Material.BARRIER, "§cFechar"));

        player.openInventory(inv);
    }

    private void openJavaDeleteConfirmGui(Player player, PlayerCheckpoint cp) {
        Inventory inv = Bukkit.createInventory(new ConfirmDeleteHolder(cp.nameLower()), 27, Component.text(TITLE_CONFIRM_DELETE));
        ItemStack frame = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < 27; i++) inv.setItem(i, frame);

        inv.setItem(11, uiItem(Material.RED_WOOL, "§cConfirmar remoção",
                "§7Apaga permanentemente §f" + cp.displayName() + "§7."));
        inv.setItem(13, checkpointItem(cp, false));
        inv.setItem(15, uiItem(Material.LIME_WOOL, "§aCancelar",
                "§7Voltar aos seus checkpoints."));

        player.openInventory(inv);
    }

    private void openJavaTpaPicker(Player player, TpaMode mode) {
        List<Player> players = onlineOthers(player);
        if (players.isEmpty()) {
            player.sendMessage("§eNenhum outro jogador online para usar " + (mode == TpaMode.TO_TARGET ? "/tpa" : "/tpahere") + ".");
            return;
        }
        Map<Integer, UUID> slotToTarget = new HashMap<>();
        String title = mode == TpaMode.TO_TARGET ? TITLE_TPA_PICKER : TITLE_TPAHERE_PICKER;
        Inventory inv = Bukkit.createInventory(new TpaPickerHolder(mode, slotToTarget), 27, Component.text(title));
        ItemStack frame = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < 27; i++) inv.setItem(i, frame);

        inv.setItem(4, uiItem(Material.ENDER_PEARL,
                mode == TpaMode.TO_TARGET ? "§bIr até jogador (/tpa)" : "§bTrazer jogador (/tpahere)",
                "§7Clique no jogador desejado.",
                "§7Expira em §f" + settings.teleports().tpaExpire().toSeconds() + "s§7."));

        int shown = Math.min(players.size(), PICKER_SLOTS.length);
        for (int i = 0; i < shown; i++) {
            Player other = players.get(i);
            int slot = PICKER_SLOTS[i];
            slotToTarget.put(slot, other.getUniqueId());
            inv.setItem(slot, uiItem(Material.PLAYER_HEAD, "§e" + other.getName(),
                    "§7Dimensão: " + coloredDimension(other.getWorld()),
                    "§aClique para enviar pedido."));
        }
        if (players.size() > PICKER_SLOTS.length) {
            inv.setItem(22, uiItem(Material.PAPER, "§eMais jogadores online",
                    "§7Use §f" + (mode == TpaMode.TO_TARGET ? "/tpa <nick>" : "/tpahere <nick>")));
        } else {
            inv.setItem(22, uiItem(Material.BARRIER, "§cFechar"));
        }
        player.openInventory(inv);
    }

    private void openBedrockCheckpointsMenu(Player player) {
        List<PlayerCheckpoint> list = state.checkpointsOf(player.getUniqueId());
        int max = settings.teleports().maxCheckpoints();
        List<String> buttons = new ArrayList<>();
        for (PlayerCheckpoint cp : list) {
            World world = Bukkit.getWorld(cp.world());
            String dim = world == null ? cp.world() : CheckpointRules.dimensionLabel(world.getEnvironment());
            buttons.add(cp.displayName() + "\n" + dim + " · X " + cp.blockX() + " Y " + cp.blockY() + " Z " + cp.blockZ());
        }
        int markIdx = buttons.size();
        buttons.add("➕ Marcar local atual");
        int tpaIdx = buttons.size();
        buttons.add("🧭 Pedir /tpa");
        int tpaHereIdx = buttons.size();
        buttons.add("🧲 Trazer /tpahere");
        buttons.add("Fechar");

        String content = "Checkpoints: " + list.size() + "/" + max + " (igual para todos — 0% P2W).\n"
                + "Funciona no Overworld, Nether e The End.\n"
                + "Warmup " + settings.teleports().warmup().toSeconds() + "s parado · Cooldown " + settings.teleports().cooldown().toSeconds() + "s.";

        BedrockForms.sendSimple(plugin, player, "Checkpoints (" + list.size() + "/" + max + ")", content, index -> {
            if (index >= 0 && index < list.size()) {
                openBedrockCheckpointActions(player, list.get(index));
            } else if (index == markIdx) {
                openBedrockMarkForm(player);
            } else if (index == tpaIdx) {
                openBedrockTpaPicker(player, TpaMode.TO_TARGET);
            } else if (index == tpaHereIdx) {
                openBedrockTpaPicker(player, TpaMode.HERE);
            }
        }, buttons.toArray(String[]::new));
    }

    private void openBedrockCheckpointActions(Player player, PlayerCheckpoint cp) {
        World world = Bukkit.getWorld(cp.world());
        String dim = world == null ? cp.world() : CheckpointRules.dimensionLabel(world.getEnvironment());
        String content = "Checkpoint: " + cp.displayName() + "\n"
                + "Dimensão: " + dim + "\n"
                + "Coordenadas: X " + cp.blockX() + ", Y " + cp.blockY() + ", Z " + cp.blockZ();

        BedrockForms.sendSimple(plugin, player, "Ponto • " + cp.displayName(), content, index -> {
            switch (index) {
                case 0 -> runSafely(player, () -> teleportToCheckpoint(player, cp.displayName()));
                case 1 -> runSafely(player, () -> markCheckpoint(player, cp.displayName()));
                case 2 -> BedrockForms.sendModal(plugin, player, "Remover checkpoint?",
                        "Deseja remover permanentemente o checkpoint '" + cp.displayName() + "'?",
                        "Remover", "Cancelar", confirmed -> {
                            if (confirmed) {
                                runSafely(player, () -> deleteCheckpoint(player, cp.displayName()));
                            }
                            openBedrockCheckpointsMenu(player);
                        });
                case 3 -> openBedrockCheckpointsMenu(player);
                default -> { }
            }
        }, "✨ Teleportar agora", "🔄 Atualizar para cá", "🗑 Remover checkpoint", "Voltar");
    }

    private void openBedrockMarkForm(Player player) {
        String suggestion = state.checkpoint(player.getUniqueId(), CheckpointRules.DEFAULT_CHECKPOINT_NAME).isEmpty()
                ? CheckpointRules.DEFAULT_CHECKPOINT_NAME
                : "";
        BedrockForms.sendInput(plugin, player, "Marcar checkpoint", values -> runSafely(player, () -> {
            String name = values.isEmpty() ? "" : values.getFirst().trim();
            if (name.isBlank()) throw new IllegalArgumentException("Informe um nome para o checkpoint.");
            markCheckpoint(player, name);
        }), new BedrockForms.Input("Nome (1–20 chars: letras, números, _ ou -)", "casa", suggestion));
    }

    private void openBedrockTpaPicker(Player player, TpaMode mode) {
        List<Player> players = onlineOthers(player);
        String title = mode == TpaMode.TO_TARGET ? "Pedir /tpa" : "Trazer /tpahere";
        if (players.isEmpty()) {
            BedrockForms.sendSimple(plugin, player, title, "Nenhum outro jogador online no momento.", ignored -> { }, "Fechar");
            return;
        }
        String[] buttons = new String[players.size() + 1];
        for (int i = 0; i < players.size(); i++) {
            buttons[i] = players.get(i).getName();
        }
        buttons[players.size()] = "Fechar";
        String desc = mode == TpaMode.TO_TARGET
                ? "Escolha o jogador até quem deseja teleportar (expira em " + settings.teleports().tpaExpire().toSeconds() + "s):"
                : "Escolha o jogador que deseja convidar até sua posição (expira em " + settings.teleports().tpaExpire().toSeconds() + "s):";
        BedrockForms.sendSimple(plugin, player, title, desc, index -> {
            if (index >= 0 && index < players.size()) {
                runSafely(player, () -> sendTpaRequest(player, players.get(index).getName(), mode));
            }
        }, buttons);
    }

    private void notifyTargetOfTpa(Player sender, Player target, TpaRequest request, long expireSec) {
        String actionText = request.mode() == TpaMode.TO_TARGET
                ? sender.getName() + " pediu para teleportar até você."
                : sender.getName() + " convidou você para teleportar até ele.";

        Component header = Component.text("✦ ", TextColor.color(0x4ADE80))
                .append(Component.text(actionText, NamedTextColor.YELLOW))
                .append(Component.text(" (" + expireSec + "s)", NamedTextColor.GRAY));

        Component acceptBtn = Component.text("[ACEITAR]", NamedTextColor.GREEN, TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/tpaccept " + sender.getName()))
                .hoverEvent(HoverEvent.showText(Component.text("Clique para aceitar o teleporte de " + sender.getName(), NamedTextColor.GREEN)));
        Component denyBtn = Component.text("[RECUSAR]", NamedTextColor.RED, TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/tpadeny " + sender.getName()))
                .hoverEvent(HoverEvent.showText(Component.text("Clique para recusar o pedido de " + sender.getName(), NamedTextColor.RED)));

        target.sendMessage(header);
        target.sendMessage(Component.text("  ").append(acceptBtn).append(Component.text("  ")).append(denyBtn)
                .append(Component.text("  ou use /tpaccept · /tpadeny", NamedTextColor.GRAY)));
        target.playSound(target.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.25f);

        if (BedrockForms.isBedrock(target)) {
            String formTitle = request.mode() == TpaMode.TO_TARGET ? "Pedido /tpa" : "Convite /tpahere";
            BedrockForms.sendSimple(plugin, target, formTitle,
                    actionText + "\n\nExpira em " + expireSec + " segundos.\nWarmup de " + settings.teleports().warmup().toSeconds() + "s parado.",
                    index -> {
                        if (index == 0) runSafely(target, () -> acceptTpa(target, sender.getName()));
                        else if (index == 1) runSafely(target, () -> denyTpa(target, sender.getName()));
                    },
                    "✅ Aceitar", "❌ Recusar", "Decidir depois");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof CheckpointHolder || holder instanceof ConfirmDeleteHolder || holder instanceof TpaPickerHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryHolder raw = event.getView().getTopInventory().getHolder();
        if (!(raw instanceof CheckpointHolder) && !(raw instanceof ConfirmDeleteHolder) && !(raw instanceof TpaPickerHolder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) return;

        if (raw instanceof CheckpointHolder holder) {
            handleCheckpointGuiClick(player, holder, slot, event.isRightClick());
            return;
        }
        if (raw instanceof ConfirmDeleteHolder holder) {
            if (slot == 11) {
                runSafely(player, () -> deleteCheckpoint(player, holder.checkpointKey()));
                openJavaCheckpointsGui(player);
            } else if (slot == 15) {
                openJavaCheckpointsGui(player);
            }
            return;
        }
        if (raw instanceof TpaPickerHolder holder) {
            if (slot == 22) {
                player.closeInventory();
                return;
            }
            UUID targetId = holder.targets().get(slot);
            if (targetId == null) return;
            Player target = Bukkit.getPlayer(targetId);
            player.closeInventory();
            if (target == null || !target.isOnline()) {
                player.sendMessage("§cEsse jogador saiu do servidor.");
                return;
            }
            runSafely(player, () -> sendTpaRequest(player, target.getName(), holder.mode()));
        }
    }

    private void handleCheckpointGuiClick(Player player, CheckpointHolder holder, int slot, boolean rightClick) {
        if (slot == 24) {
            player.closeInventory();
            return;
        }
        if (slot == 20) {
            openJavaTpaPicker(player, TpaMode.TO_TARGET);
            return;
        }
        if (slot == 22) {
            player.closeInventory();
            if (state.checkpoint(player.getUniqueId(), CheckpointRules.DEFAULT_CHECKPOINT_NAME).isEmpty()) {
                runSafely(player, () -> markCheckpoint(player, CheckpointRules.DEFAULT_CHECKPOINT_NAME));
            } else {
                player.sendMessage("§eVocê já tem §fcasa§e. Use §f/ponto marcar <nome> §epara criar outro ou §f/sethome casa §epara atualizar.");
            }
            return;
        }
        String key = holder.slots().get(slot);
        if (key == null) return;
        Optional<PlayerCheckpoint> cpOpt = state.checkpoint(player.getUniqueId(), key);
        if (cpOpt.isEmpty()) {
            openJavaCheckpointsGui(player);
            return;
        }
        if (rightClick) {
            openJavaDeleteConfirmGui(player, cpOpt.get());
        } else {
            player.closeInventory();
            runSafely(player, () -> teleportToCheckpoint(player, cpOpt.get().displayName()));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        incomingByTarget.remove(playerId);
        incomingByTarget.values().forEach(inbox -> inbox.remove(playerId));
    }

    private void sendPontoHelp(Player player) {
        int max = settings.teleports().maxCheckpoints();
        long warmup = settings.teleports().warmup().toSeconds();
        long cooldown = settings.teleports().cooldown().toSeconds();
        ChatHelpFormatter.send(player,
                "Checkpoints (/ponto)",
                max + " pontos iguais para todos (0% P2W) no Overworld, Nether e End.",
                List.of(
                        ChatHelpFormatter.Entry.of("/ponto", "Abre a interface visual dos seus pontos"),
                        ChatHelpFormatter.Entry.of("/ponto marcar <nome>", "Salva sua posição atual (ou /sethome [nome])", "/ponto marcar "),
                        ChatHelpFormatter.Entry.of("/ponto ir <nome>", "Teleporta para o ponto (warmup " + warmup + "s, cd " + cooldown + "s)", "/ponto ir "),
                        ChatHelpFormatter.Entry.of("/ponto remover <nome>", "Remove um ponto salvo (ou /delhome <nome>)", "/ponto remover "),
                        ChatHelpFormatter.Entry.of("/ponto lista", "Lista todos os seus checkpoints no chat"),
                        ChatHelpFormatter.Entry.of("/tpa help", "Mostra os comandos de teleporte entre jogadores", "/tpa help")
                ),
                "Clique em qualquer comando acima para preenchê-lo no chat.");
    }

    private void sendTpaHelp(Player player) {
        long expire = settings.teleports().tpaExpire().toSeconds();
        long warmup = settings.teleports().warmup().toSeconds();
        ChatHelpFormatter.send(player,
                "Teleporte entre Jogadores (/tpa)",
                "Pedidos expiram em " + expire + "s · warmup " + warmup + "s parado (bloqueado em combate/Cerco).",
                List.of(
                        ChatHelpFormatter.Entry.of("/tpa", "Abre a interface para escolher até quem ir"),
                        ChatHelpFormatter.Entry.of("/tpa <jogador>", "Pede para teleportar até outro jogador", "/tpa "),
                        ChatHelpFormatter.Entry.of("/tpahere", "Abre a interface para trazer alguém até você"),
                        ChatHelpFormatter.Entry.of("/tpahere <jogador>", "Convida um jogador para teleportar até você", "/tpahere "),
                        ChatHelpFormatter.Entry.of("/tpaccept [jogador]", "Aceita um pedido de teleporte pendente", "/tpaccept"),
                        ChatHelpFormatter.Entry.of("/tpadeny [jogador]", "Recusa um pedido de teleporte pendente", "/tpadeny")
                ),
                "Clique em qualquer comando acima para preenchê-lo no chat.");
    }

    private void sendCheckpointList(Player player) {
        List<PlayerCheckpoint> list = state.checkpointsOf(player.getUniqueId());
        int max = settings.teleports().maxCheckpoints();
        if (list.isEmpty()) {
            player.sendMessage("§7Você ainda não marcou nenhum checkpoint (§f0/" + max + "§7). Use §f/ponto marcar <nome> §7ou §f/sethome§7.");
            return;
        }
        player.sendMessage("§a✦ Seus Checkpoints (§f" + list.size() + "/" + max + "§a):");
        for (PlayerCheckpoint cp : list) {
            World world = Bukkit.getWorld(cp.world());
            String dim = world == null ? "§7" + cp.world() : coloredDimension(world);
            player.sendMessage("§7• §e" + cp.displayName() + " §8(" + dim + " §8· §fX " + cp.blockX() + ", Y " + cp.blockY() + ", Z " + cp.blockZ() + "§8)");
        }
    }

    private Location resolveCheckpointLocation(PlayerCheckpoint cp) {
        World world = Bukkit.getWorld(cp.world());
        if (world == null) {
            throw new IllegalArgumentException("O mundo do checkpoint '" + cp.displayName() + "' não está carregado.");
        }
        if (!CheckpointRules.isAllowedEnvironment(world.getEnvironment())) {
            throw new IllegalArgumentException("A dimensão deste checkpoint não é permitida.");
        }
        return new Location(world, cp.x(), cp.y(), cp.z(), cp.yaw(), cp.pitch());
    }

    private void validateCheckpointDestination(Player player, Location dest) {
        if (teleports.isPlayerInSiegeOrRaid(player) || teleports.isLocationInSiegeOrRaid(dest)) {
            throw new IllegalArgumentException("Teleporte bloqueado durante Cerco 24/7 ou Raid ativa.");
        }
        validateTerritoryAccess(player.getUniqueId(), dest);
        validateSafeLocation(dest);
    }

    private void validateTpaDestination(Player mover, Player anchor) {
        Location dest = anchor.getLocation();
        if (dest.getWorld() == null || !CheckpointRules.isAllowedEnvironment(dest.getWorld().getEnvironment())) {
            throw new IllegalArgumentException("Teleporte permitido apenas no Overworld, Nether e The End.");
        }
        if (teleports.isLocationInSiegeOrRaid(dest)) {
            throw new IllegalArgumentException("Destino bloqueado durante Cerco 24/7 ou Raid ativa.");
        }
        validateTerritoryAccess(mover.getUniqueId(), dest);
        validateSafeLocation(dest);
    }

    private void validateTerritoryAccess(UUID playerId, Location location) {
        Optional<UUID> sanctuaryOwner = state.sanctuaryOwnerAt(location);
        if (sanctuaryOwner.isPresent() && !state.sanctuaryTrusted(sanctuaryOwner.get(), playerId)) {
            throw new IllegalArgumentException("Bloqueado: este Santuário é privado (ENTRY=DENY) e você não tem confiança.");
        }
        Optional<Clan> clanOpt = state.clanAt(location);
        if (clanOpt.isPresent()) {
            Clan clan = clanOpt.get();
            if (!clan.contains(playerId) && !state.clanTrusted(clan.id(), playerId)) {
                throw new IllegalArgumentException("Bloqueado: você não é membro nem confiado no território do clã [" + clan.tag() + "].");
            }
        }
    }

    private void validateSafeLocation(Location loc) {
        World world = loc.getWorld();
        if (world == null) {
            throw new IllegalArgumentException("Destino inválido.");
        }
        double y = loc.getY();
        if (y < world.getMinHeight() + 1 || y > world.getMaxHeight() - 2) {
            throw new IllegalArgumentException("Destino inseguro (fora dos limites verticais do mundo).");
        }
        int bx = loc.getBlockX();
        int bz = loc.getBlockZ();
        world.getChunkAt(bx >> 4, bz >> 4).load();

        int minBodyY = (int) Math.floor(y + 0.05);
        int maxBodyY = (int) Math.floor(y + 1.75);
        for (int by = minBodyY; by <= maxBodyY; by++) {
            Block block = world.getBlockAt(bx, by, bz);
            Material type = block.getType();
            if (HAZARD_BLOCKS.contains(type)) {
                throw new IllegalArgumentException("Destino inseguro (lava, fogo ou bloco perigoso no local).");
            }
            if (!block.isPassable()) {
                double maxCollisionY = block.getBoundingBox().getMaxY();
                if (maxCollisionY > y + 0.05) {
                    throw new IllegalArgumentException("Destino obstruído por bloco sólido (risco de sufocamento).");
                }
            }
        }

        int supportStartY = (int) Math.floor(y - 0.05);
        boolean foundGround = false;
        for (int dy = 0; dy <= 3; dy++) {
            int checkY = supportStartY - dy;
            if (checkY < world.getMinHeight()) break;
            Block below = world.getBlockAt(bx, checkY, bz);
            Material type = below.getType();
            if (HAZARD_BLOCKS.contains(type)) {
                throw new IllegalArgumentException("Destino inseguro (lava ou perigo logo abaixo).");
            }
            if (!below.isPassable() || SAFE_CLIMBABLE_SUPPORT.contains(type)) {
                foundGround = true;
                break;
            }
        }
        if (!foundGround) {
            throw new IllegalArgumentException("Destino inseguro (vazio ou queda sem chão firme abaixo).");
        }
    }

    private TpaRequest findMatchingRequest(UUID targetId, String requesterName) {
        pruneExpired(targetId);
        Map<UUID, TpaRequest> inbox = incomingByTarget.get(targetId);
        if (inbox == null || inbox.isEmpty()) {
            throw new IllegalArgumentException("Você não tem pedidos de teleporte pendentes.");
        }
        if (requesterName != null && !requesterName.isBlank()) {
            return inbox.values().stream()
                    .filter(r -> r.requesterName().equalsIgnoreCase(requesterName.trim()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Nenhum pedido pendente de '" + requesterName + "'."));
        }
        return inbox.values().stream()
                .max(Comparator.comparing(TpaRequest::createdAt))
                .orElseThrow(() -> new IllegalArgumentException("Você não tem pedidos de teleporte pendentes."));
    }

    private void removeRequest(UUID targetId, TpaRequest request) {
        Map<UUID, TpaRequest> inbox = incomingByTarget.get(targetId);
        if (inbox == null) return;
        inbox.remove(request.requesterId(), request);
        if (inbox.isEmpty()) incomingByTarget.remove(targetId, inbox);
    }

    private TpaRequest popMatchingRequest(UUID targetId, String requesterName) {
        TpaRequest selected = findMatchingRequest(targetId, requesterName);
        removeRequest(targetId, selected);
        return selected;
    }

    private List<TpaRequest> activeIncomingRequests(UUID targetId) {
        pruneExpired(targetId);
        Map<UUID, TpaRequest> inbox = incomingByTarget.get(targetId);
        if (inbox == null || inbox.isEmpty()) return List.of();
        return inbox.values().stream().sorted(Comparator.comparing(TpaRequest::createdAt).reversed()).toList();
    }

    private void pruneExpired(UUID targetId) {
        Map<UUID, TpaRequest> inbox = incomingByTarget.get(targetId);
        if (inbox == null) return;
        Instant now = Instant.now();
        inbox.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        if (inbox.isEmpty()) incomingByTarget.remove(targetId, inbox);
    }

    private ItemStack checkpointItem(PlayerCheckpoint cp, boolean withActions) {
        World world = Bukkit.getWorld(cp.world());
        Material icon = Material.COMPASS;
        String dim = "§7" + cp.world();
        if (world != null) {
            icon = switch (world.getEnvironment()) {
                case NORMAL -> Material.GRASS_BLOCK;
                case NETHER -> Material.NETHERRACK;
                case THE_END -> Material.END_STONE;
                default -> Material.COMPASS;
            };
            dim = coloredDimension(world);
        }
        if (withActions) {
            return uiItem(icon, "§e" + cp.displayName(),
                    "§7Dimensão: " + dim,
                    "§7Coords: §fX " + cp.blockX() + " · Y " + cp.blockY() + " · Z " + cp.blockZ(),
                    "§8",
                    "§aClique esquerdo: §fTeleportar (" + settings.teleports().warmup().toSeconds() + "s)",
                    "§cClique direito: §fRemover");
        }
        return uiItem(icon, "§e" + cp.displayName(),
                "§7Dimensão: " + dim,
                "§7Coords: §fX " + cp.blockX() + " · Y " + cp.blockY() + " · Z " + cp.blockZ());
    }

    private String coloredDimension(World world) {
        if (world == null) return "§7Desconhecida";
        return switch (world.getEnvironment()) {
            case NORMAL -> "§aOverworld";
            case NETHER -> "§cNether";
            case THE_END -> "§dThe End";
            default -> "§7" + world.getName();
        };
    }

    private Optional<Player> findOnlinePlayer(String name) {
        if (name == null || name.isBlank()) return Optional.empty();
        Player exact = Bukkit.getPlayerExact(name.trim());
        if (exact != null && exact.isOnline()) return Optional.of(exact);
        return Bukkit.getOnlinePlayers().stream()
                .filter(p -> p.getName().equalsIgnoreCase(name.trim()))
                .map(p -> (Player) p)
                .findFirst();
    }

    private List<Player> onlineOthers(Player self) {
        return Bukkit.getOnlinePlayers().stream()
                .filter(other -> !other.getUniqueId().equals(self.getUniqueId()))
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .map(p -> (Player) p)
                .toList();
    }

    private List<String> filterPrefix(List<String> candidates, String prefix) {
        return candidates.stream()
                .distinct()
                .filter(item -> item.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }

    private ItemStack uiItem(Material material, String title, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(title));
        if (lore.length > 0) {
            meta.lore(Arrays.stream(lore).map(Component::text).toList());
        }
        item.setItemMeta(meta);
        return item;
    }

    private void runSafely(Player player, Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException exception) {
            player.sendMessage("§c" + exception.getMessage());
        }
    }

    public enum TpaMode { TO_TARGET, HERE }

    private record TpaRequest(UUID requesterId, String requesterName, UUID targetId,
                              TpaMode mode, Instant createdAt, Instant expiresAt) {}

    private record CheckpointHolder(Map<Integer, String> slots) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private record ConfirmDeleteHolder(String checkpointKey) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private record TpaPickerHolder(TpaMode mode, Map<Integer, UUID> targets) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
}
