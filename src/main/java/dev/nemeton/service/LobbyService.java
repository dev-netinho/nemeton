package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.integration.BedrockForms;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.event.NPCLeftClickEvent;
import net.citizensnpcs.api.event.NPCRightClickEvent;
import net.citizensnpcs.api.npc.NPC;
import net.citizensnpcs.api.npc.NPCRegistry;
import net.citizensnpcs.trait.LookClose;
import net.citizensnpcs.trait.SkinTrait;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Beacon;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;

/** Owns the visible and interactive experience of the Nemeton Sanctuary. */
public final class LobbyService implements Listener, CommandExecutor {
    private static final int COLUMNS_PER_TICK = 100;
    private static final int BLOCKS_PER_TICK = 1200;
    private static final int TREE_COPY_RADIUS = 44;
    private static final int TREE_COPY_BELOW = 12;
    private static final int TREE_COPY_ABOVE = 78;
    private static final String CITIZENS_ROLE = "nemeton-role";

    private record TreeBlock(int dx, int dy, int dz, BlockData data) { }

    private final JavaPlugin plugin;
    private final Settings settings;
    private final NamespacedKey entityKey;
    private final NamespacedKey monumentKey;
    private final NamespacedKey muralKey;
    private final NamespacedKey tutorialCalloutKey;
    private final Map<UUID, Boolean> safeState = new HashMap<>();
    private final Map<UUID, Long> npcClickCooldown = new HashMap<>();
    private MarketService market;
    private SupplyDropService supplyDrops;
    private CrownService crown;
    private SupporterService supporters;
    private TutorialService tutorial;
    private boolean building;

    public LobbyService(JavaPlugin plugin, Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
        this.entityKey = new NamespacedKey(plugin, "lobby_entity");
        this.monumentKey = new NamespacedKey(plugin, "crown_monument");
        this.muralKey = new NamespacedKey(plugin, "supporter_mural");
        this.tutorialCalloutKey = new NamespacedKey(plugin, "tutorial_callout");
        Bukkit.getScheduler().runTaskLater(plugin, this::spawnLobbyEntities, 200L);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            World world = world();
            if (world != null) removeLobbyMobs(world);
        }, 40L, 40L);
    }

    public void setPhase2Services(MarketService market, SupplyDropService supplyDrops, CrownService crown) {
        this.market = market;
        this.supplyDrops = supplyDrops;
        this.crown = crown;
    }

    public void setSupporterService(SupporterService supporters) {
        this.supporters = supporters;
    }

    public void setTutorialService(TutorialService tutorial) {
        this.tutorial = tutorial;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin,
                () -> safeState.put(event.getPlayer().getUniqueId(), isInside(event.getPlayer().getLocation())), 10L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (isInside(event.getLocation())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLivingEntitySpawn(EntitySpawnEvent event) {
        if (event.getEntity() instanceof LivingEntity && !(event.getEntity() instanceof Player)
                && isInside(event.getLocation())) event.setCancelled(true);
    }

    @EventHandler
    public void onServerLoaded(ServerLoadEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, this::spawnLobbyEntities, 1L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onNpcRightClick(NPCRightClickEvent event) {
        if (handleCitizensNpc(event.getClicker(), event.getNPC())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onNpcLeftClick(NPCLeftClickEvent event) {
        if (handleCitizensNpc(event.getClicker(), event.getNPC())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null || (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ())) return;
        Player player = event.getPlayer();
        boolean nowSafe = isInside(event.getTo());
        Boolean previous = safeState.put(player.getUniqueId(), nowSafe);
        if (previous == null || previous == nowSafe) return;
        if (nowSafe) {
            player.sendActionBar(Component.text("✶ Nemeton — zona segura: sem PvP e sem grife", NamedTextColor.GREEN));
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.2f);
        } else {
            player.sendActionBar(Component.text("⚔ Terras selvagens — proteja sua base com /santuario", NamedTextColor.GOLD));
            player.playSound(player.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.35f, 1.4f);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onNpcInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (handleNpcInteraction(event.getPlayer(), event.getRightClicked())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onNpcInteractAt(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (handleNpcInteraction(event.getPlayer(), event.getRightClicked())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onNpcArmorManipulate(PlayerArmorStandManipulateEvent event) {
        if (event.getRightClicked().getPersistentDataContainer().has(entityKey, PersistentDataType.STRING)) {
            event.setCancelled(true);
            handleNpcInteraction(event.getPlayer(), event.getRightClicked());
        }
    }

    private boolean handleNpcInteraction(Player player, Entity entity) {
        String role = entity.getPersistentDataContainer().get(entityKey, PersistentDataType.STRING);
        if (role == null || !role.startsWith("npc:")) return false;
        return handleNpcRole(player, role.substring(4));
    }

    private boolean handleCitizensNpc(Player player, NPC npc) {
        String role = npc.data().get(CITIZENS_ROLE);
        if (role == null || !isInside(player.getLocation())) return false;
        long now = System.currentTimeMillis();
        if (npcClickCooldown.getOrDefault(player.getUniqueId(), 0L) > now) return true;
        npcClickCooldown.put(player.getUniqueId(), now + 600L);
        return handleNpcRole(player, role);
    }

    private boolean handleNpcRole(Player player, String role) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.8f, 1.1f);
        if (tutorial != null) tutorial.onNpcInteracted(player, role);
        if (sendNpcForm(player, role)) return true;
        switch (role) {
            case "guide" -> npcCard(player, "§a§lEira, Guia do Nemeton",
                    "§7Aqui é a zona segura da Clareira.",
                    "§f/tutorial §7inicia o §atour visual guiado §7com caixinhas flutuantes e toasts!",
                    "§f/guia §7abre o livro, §f/kit §7entrega o kit inicial e §f/coroa §7mostra o ranking.",
                    "§f/apoiador §7mostra os cosméticos 0% Pay-to-Win e o §eMural §7na praça Sul-Leste.",
                    "§f/mapa §7abre o mapa ao vivo Java/Bedrock.");
            case "clans" -> npcCard(player, "§c§lBorin, Mestre dos Clãs",
                    "§7Clãs têm PvP aberto 24/7, Cerco TNT e disputa da Coroa da Clareira.",
                    "§f/clan criar <nome> <tag> §7e §f/clan claim §7(mão vazia -> Enxada, até 12.800 blocos²).",
                    "§f/clan borda §7exibe as fronteiras exatas em poeira · §f/cerco ajuda §7explica Troféus.",
                    "§f/coroa §7mostra os pontos de Troféus, Bosses, Cercos e Defesas.");
            case "trade" -> {
                npcCard(player, "§6§lMara, Mercadora",
                        "§7Economia 100% física em §aEsmeraldas §7e §bDiamantes§7 — zero moeda virtual.",
                        "§f/mercado §7compra e vende mesmo offline (§f/mercado vender <preço> <moeda>§7).",
                        "§f/troca <jogador> §7abre negociação direta presencial.");
                if (market != null) market.openMarket(player);
            }
            case "wilds" -> npcCard(player, "§b§lTarin, Batedor",
                    "§7Depois dos portões começa o survival e os §6Supply Drops diários§7!",
                    "§f/santuario marcar §7(com mão vazia) entrega a §aEnxada de Demarcação §7(até 1.024 blocos²).",
                    "§f/santuario borda §7mostra a fronteira exata em poeira · §f/santuario confiar <nick>§7.",
                    "§f/lapide §7aponta sua morte e §f/mochila §7abre sua bolsa.");
            case "mods" -> npcCard(player, "§d§lNara, Artesã do Nemeton+",
                    "§7Itens Vanilla+ autorais sem modpack — Java, Bedrock e Horizon.",
                    "§f/mods itens §7abre o §ecatálogo visual 3×3 §7com todas as receitas montadas!",
                    "§f4 Grandes Bosses: §7Wither, Dragão, Elder Guardian e Warden dropam Relíquias e Troféus.",
                    "§fRituais: §7use Oferenda das Marés e Oferenda do Eco para re-invocar Bosses.");
            default -> { }
        }
        return true;
    }

    private boolean sendNpcForm(Player player, String role) {
        String title;
        String content;
        String[] buttons;
        switch (role) {
            case "guide" -> {
                title = "Eira • Guia";
                content = "Zona segura do Nemeton.\n\n/tutorial: tour visual guiado pela Clareira\n/guia: livro completo · /kit: kit inicial\n/coroa: ranking mensal · /apoiador: 0% P2W\n/mapa: mapa ao vivo";
                buttons = new String[]{"✦ Iniciar /tutorial", "Receber /guia", "Pegar /kit", "Coroa da Clareira", "✨ Apoiador (0% P2W)", "Abrir /mapa", "Fechar"};
            }
            case "clans" -> {
                title = "Borin • Clãs, Cerco e Coroa";
                content = "Clãs têm PvP aberto 24/7, Troféus físicos colocáveis e Cerco com Carga de Cerco.\n\nDM urgente no Discord → 3m preparo → 30m explosões/saque (Obsidiana = 5 TNTs + roubo de Troféus) → 12h escudo.";
                buttons = new String[]{"Ajuda de clã", "Ajuda de cerco", "Status de cerco", "Coroa da Clareira", "Fechar"};
            }
            case "trade" -> {
                title = "Mara • Mercado & Trocas";
                content = "100% Esmeraldas e Diamantes físicos — zero moeda virtual.\n\nMercado Offline (/mercado): anuncie e receba pagamentos mesmo desconectado.\nTroca Presencial (/troca): negociação direta com jogadores online.";
                buttons = new String[]{"🏪 Abrir /mercado (Offline)", "💰 Coletar pagamentos", "🤝 Abrir /troca (Presencial)", "Ver troca atual", "Fechar"};
            }
            case "wilds" -> {
                title = "Tarin • Exploração";
                content = "Depois dos portões começa o survival e os Supply Drops diários.\n\n/santuario marcar cria até 4 chunks impenetráveis (sem entrada, sem PvP e sem TNT).\n/lapide aponta para sua morte e /mochila abre sua bolsa.";
                buttons = new String[]{"Ajuda santuário", "Abrir mochila", "Ver lápide", "Fechar"};
            }
            case "mods" -> {
                title = "Nara • Nemeton+";
                content = "Itens especiais autorais sem modpack.\n\n4 Grandes Bosses (Wither, Dragão, Elder Guardian e Warden) dropam materiais para Relíquias e Troféus de Clã. Veja todas as receitas 3×3 e rituais em /mods itens.";
                buttons = new String[]{"Abrir /mods", "Receitas e Itens 3×3", "Fechar"};
            }
            default -> { return false; }
        }
        return BedrockForms.sendSimple(plugin, player, title, content, index -> handleNpcButton(player, role, index), buttons);
    }

    private void handleNpcButton(Player player, String role, int index) {
        switch (role) {
            case "guide" -> {
                if (index == 0) player.performCommand("tutorial");
                else if (index == 1) player.performCommand("guia");
                else if (index == 2) player.performCommand("kit");
                else if (index == 3) player.performCommand("coroa");
                else if (index == 4) player.performCommand("apoiador");
                else if (index == 5) player.performCommand("mapa");
            }
            case "clans" -> {
                if (index == 0) player.performCommand("clan ajuda");
                else if (index == 1) player.performCommand("cerco ajuda");
                else if (index == 2) player.performCommand("cerco status");
                else if (index == 3) player.performCommand("coroa");
            }
            case "trade" -> {
                if (index == 0) player.performCommand("mercado");
                else if (index == 1) player.performCommand("mercado coletar");
                else if (index == 2) player.performCommand("troca");
                else if (index == 3) player.performCommand("troca ver");
            }
            case "wilds" -> {
                if (index == 0) player.performCommand("santuario ajuda");
                else if (index == 1) player.performCommand("mochila");
                else if (index == 2) player.performCommand("lapide");
            }
            case "mods" -> {
                if (index == 0) player.performCommand("mods");
                else if (index == 1) player.performCommand("mods itens");
            }
            default -> { }
        }
    }

    private void npcCard(Player player, String title, String... lines) {
        player.sendMessage("§8§m                                                ");
        player.sendMessage(title);
        for (String line : lines) player.sendMessage(line);
        player.sendMessage("§8§m                                                ");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player player && !player.hasPermission("nemeton.admin")) {
            sender.sendMessage("§cSem permissão.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            sender.sendMessage("Nemeton: centro " + blockCenterX() + ", " + blockCenterZ()
                    + "; raio " + settings.hub().radius() + "; construção " + (building ? "em andamento" : "parada") + ".");
            return true;
        }
        if (args[0].equalsIgnoreCase("npcs")) {
            spawnLobbyEntities();
            sender.sendMessage("§aNPCs e sinalização recriados nas varandas do santuário.");
            return true;
        }
        if (args[0].equalsIgnoreCase("selar")) {
            sealSubsoil(sender);
            return true;
        }
        if (args[0].equalsIgnoreCase("avaliar")) {
            evaluateTerrain(sender, args);
            return true;
        }
        if (args[0].equalsIgnoreCase("setspawn")) {
            setSpawn(sender);
            return true;
        }
        if (args[0].equalsIgnoreCase("copiararvore")) {
            copyTree(sender, args);
            return true;
        }
        if (args[0].equalsIgnoreCase("construir")) {
            buildLobby(sender);
            return true;
        }
        if (args[0].equalsIgnoreCase("drop")) {
            if (supplyDrops == null) {
                sender.sendMessage("§cServiço de Supply Drop indisponível.");
                return true;
            }
            int delay = args.length >= 2 && args[1].equalsIgnoreCase("agora") ? 3 : 10;
            supplyDrops.triggerManual(sender, delay);
            return true;
        }
        if (args[0].equalsIgnoreCase("evento")) {
            if (crown == null) {
                sender.sendMessage("§cServiço de Coroa indisponível.");
                return true;
            }
            if (args.length >= 2 && args[1].equalsIgnoreCase("semanal")) {
                dev.nemeton.domain.BossType override = args.length >= 3
                        ? dev.nemeton.domain.BossType.parse(args[2]).orElse(null)
                        : null;
                crown.announceWeeklyHighlight(override);
                sender.sendMessage("§aEvento semanal anunciado no jogo e no Discord.");
                return true;
            }
            sender.sendMessage("§eUse /nemetonadmin evento semanal [wither|dragon|elder|warden]");
            return true;
        }
        if (args[0].equalsIgnoreCase("coroa")) {
            if (crown == null) {
                sender.sendMessage("§cServiço de Coroa indisponível.");
                return true;
            }
            if (args.length >= 2 && args[1].equalsIgnoreCase("fechar")) {
                String season = args.length >= 3 ? args[2] : crown.currentSeasonKey();
                crown.closeSeason(season).ifPresentOrElse(
                        champ -> sender.sendMessage("§aTemporada " + season + " fechada! Campeão: [" + champ.clanTag() + "] " + champ.clanName() + " (" + champ.totalPoints() + " pts)."),
                        () -> sender.sendMessage("§eNenhum clã com pontuação registrada na temporada " + season + "."));
                return true;
            }
            if (args.length >= 2 && args[1].equalsIgnoreCase("monumento")) {
                crown.spawnChampionMonument();
                sender.sendMessage("§aMonumento da Coroa da Clareira atualizado na praça Sul.");
                return true;
            }
            sender.sendMessage("§eUse /nemetonadmin coroa fechar [YYYY-MM] | monumento");
            return true;
        }
        if (args[0].equalsIgnoreCase("apoiador")) {
            if (supporters == null) {
                sender.sendMessage("§cServiço de Apoiador indisponível.");
                return true;
            }
            return supporters.handleAdminCommand(sender, args);
        }
        sender.sendMessage("Use /nemetonadmin construir|selar|npcs|status|setspawn|avaliar|copiararvore|drop|evento|coroa|apoiador");
        return true;
    }

    private void buildLobby(CommandSender sender) {
        if (building) {
            sender.sendMessage("§eA construção já está em andamento.");
            return;
        }
        World world = world();
        if (world == null) {
            sender.sendMessage("§cMundo do Nemeton não carregado.");
            return;
        }

        building = true;
        int cx = blockCenterX();
        int cz = blockCenterZ();
        int baseY = lobbyBaseY(world);
        removeLobbyMobs(world);

        // Pre-compile architectural blueprint placements
        List<LobbyBlueprint.Placement> placements = LobbyBlueprint.generatePlacements();
        Map<String, BlockData> dataCache = new HashMap<>();
        List<Runnable> columnClears = new ArrayList<>(9_000);
        List<Runnable> blockPlacements = new ArrayList<>(placements.size());

        // Phase 1: Wipe previous lobby structures & grade outer meadow smoothly into surrounding terrain
        int wipeRadius = LobbyBlueprint.CLEAR_RADIUS + 4;
        int clearTopY = Math.min(world.getMaxHeight() - 2, baseY + LobbyBlueprint.MAX_BUILD_Y + 26);
        for (int dx = -wipeRadius; dx <= wipeRadius; dx++) {
            for (int dz = -wipeRadius; dz <= wipeRadius; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > wipeRadius) continue;
                int wx = cx + dx, wz = cz + dz;
                boolean insideFootprint = LobbyBlueprint.insideOctagon(dx, dz,
                        LobbyBlueprint.WALL_APOTHEM + 3, LobbyBlueprint.WALL_DIAG_SUM + 4);
                int targetGround = insideFootprint ? baseY : blendedOuterSurfaceY(world, wx, wz, baseY, dist);

                columnClears.add(() -> {
                    for (int y = targetGround + 1; y <= clearTopY; y++) {
                        Block b = world.getBlockAt(wx, y, wz);
                        if (!b.getType().isAir() && b.getType() != Material.BEDROCK) {
                            b.setType(Material.AIR, false);
                        }
                    }
                    int fillBottom = Math.max(world.getMinHeight() + 1, targetGround - 12);
                    for (int y = fillBottom; y <= targetGround; y++) {
                        Block b = world.getBlockAt(wx, y, wz);
                        if (y == targetGround) {
                            if (!insideFootprint) b.setType(Material.GRASS_BLOCK, false);
                        } else if (!b.getType().isSolid() || b.getType() == Material.WATER || b.getType() == Material.LAVA) {
                            b.setType(y >= targetGround - 3 ? Material.DIRT : Material.STONE, false);
                        }
                    }
                });
            }
        }

        // Phase 2: Place the exact architectural LobbyBlueprint blocks
        for (LobbyBlueprint.Placement p : placements) {
            int wx = cx + p.dx();
            int wy = baseY + p.dy();
            int wz = cz + p.dz();
            if (wy <= world.getMinHeight() || wy >= world.getMaxHeight() - 1) continue;
            BlockData data = dataCache.computeIfAbsent(p.blockData(), Bukkit::createBlockData);
            blockPlacements.add(() -> world.getBlockAt(wx, wy, wz).setBlockData(data, false));
        }

        sender.sendMessage("§6Reconstrução arquitetural do Nemeton iniciada: " + columnClears.size()
                + " colunas preparadas + " + blockPlacements.size()
                + " blocos (Árvore Ancestral, Coração Cristalino, 5 casinhas e 4 portões).");

        Iterator<Runnable> clearIter = columnClears.iterator();
        Iterator<Runnable> buildIter = blockPlacements.iterator();
        new BukkitRunnable() {
            @Override public void run() {
                if (clearIter.hasNext()) {
                    int count = 0;
                    while (clearIter.hasNext() && count++ < COLUMNS_PER_TICK) clearIter.next().run();
                    return;
                }
                int count = 0;
                while (buildIter.hasNext() && count++ < BLOCKS_PER_TICK) buildIter.next().run();
                if (buildIter.hasNext()) return;
                cancel();
                building = false;
                activateBeacon(world, cx, baseY, cz);
                alignSpawnToPlaza(world, cx, baseY, cz);
                spawnLobbyEntities();
                world.save();
                sender.sendMessage("§aSantuário do Nemeton concluído! Árvore Ancestral, Coração Cristalino, "
                        + "casinhas medievais, muralha com 4 portões e NPCs posicionados nas varandas.");
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private int blendedOuterSurfaceY(World world, int wx, int wz, int baseY, double dist) {
        int natural = terrainSurfaceY(world, wx, wz);
        double t = clampDouble((dist - (LobbyBlueprint.WALL_APOTHEM + 2)) / 10.0, 0.0, 1.0);
        double smooth = t * t * (3.0 - 2.0 * t);
        return (int) Math.round(baseY * (1.0 - smooth) + natural * smooth);
    }

    private void alignSpawnToPlaza(World world, int cx, int baseY, int cz) {
        double sx = cx + LobbyBlueprint.SPAWN_DX + 0.5;
        double sy = baseY + LobbyBlueprint.SPAWN_DY;
        double sz = cz + LobbyBlueprint.SPAWN_DZ + 0.5;
        float yaw = LobbyBlueprint.SPAWN_YAW;

        plugin.getConfig().set("nemeton.x", sx);
        plugin.getConfig().set("nemeton.y", sy);
        plugin.getConfig().set("nemeton.z", sz);
        plugin.getConfig().set("nemeton.yaw", (double) yaw);
        plugin.getConfig().set("nemeton.pitch", 0.0);
        plugin.saveConfig();

        settings.updateHub(new Settings.Hub(settings.hub().world(), sx, sy, sz, yaw, 0.0f,
                settings.hub().centerX(), settings.hub().centerZ(), settings.hub().radius(),
                settings.hub().warmup(), settings.hub().cooldown()));
        world.setSpawnLocation((int) Math.floor(sx), (int) Math.floor(sy), (int) Math.floor(sz), yaw);
    }

    private void spawnLobbyEntities() {
        World world = world();
        if (world == null) return;
        int cx = blockCenterX();
        int cz = blockCenterZ();
        int baseY = lobbyBaseY(world);
        loadEntityChunks(world, cx, cz);

        Location center = new Location(world, settings.hub().centerX(), baseY + 1.0, settings.hub().centerZ());
        int scan = Math.max(settings.hub().radius(), LobbyBlueprint.CLEAR_RADIUS) + 16;
        world.getNearbyEntities(center, scan, 96, scan).stream()
                .filter(entity -> entity.getPersistentDataContainer().has(entityKey, PersistentDataType.STRING))
                .forEach(Entity::remove);
        removeLobbyMobs(world);

        NPCRegistry registry = CitizensAPI.getNPCRegistry();
        if (registry == null) {
            plugin.getLogger().severe("Citizens não disponibilizou o registro de NPCs.");
            return;
        }

        for (LobbyBlueprint.NpcSpot spot : LobbyBlueprint.NPC_SPOTS) {
            spawnNpc(registry, world, cx, baseY, cz, spot);
            spawnLabel(world, cx + spot.dx(), baseY + spot.dy() + 2.65, cz + spot.dz(),
                    Component.text(spot.commandLine() + "\n", accentColor(spot.accentColor()))
                            .append(Component.text(spot.subtitle(), NamedTextColor.GRAY)),
                    "label:cmd:" + spot.role(), 1.35f);
        }
        registry.saveToStore();

        // Grand welcome banner floating cleanly above the South arrival plaza (does not block the Crystal Heart)
        spawnLabel(world, cx, baseY + 5.8, cz + 21,
                Component.text("✦ NEMETON ✦\n", NamedTextColor.GOLD)
                        .append(Component.text("ZONA SEGURA • sem PvP • sem grife", NamedTextColor.GREEN)),
                "label:welcome", 2.0f);

        // 4 Gateway Exit Signs
        for (LobbyBlueprint.LabelSpot exit : LobbyBlueprint.EXIT_LABELS) {
            String dirName = exit.id().substring(exit.id().lastIndexOf(':') + 1).toUpperCase(Locale.ROOT);
            spawnLabel(world, cx + exit.dx(), baseY + exit.dy(), cz + exit.dz(),
                    Component.text("SAÍDA " + dirName + "\n", NamedTextColor.YELLOW)
                            .append(Component.text("além do portão: terras selvagens", NamedTextColor.GRAY)),
                    exit.id(), exit.scale());
        }
        if (crown != null) crown.spawnChampionMonument();
        if (supporters != null) supporters.spawnMural();
    }

    private void loadEntityChunks(World world, int cx, int cz) {
        for (LobbyBlueprint.NpcSpot spot : LobbyBlueprint.NPC_SPOTS) {
            world.getChunkAt((cx + spot.dx()) >> 4, (cz + spot.dz()) >> 4).load();
        }
        for (LobbyBlueprint.LabelSpot exit : LobbyBlueprint.EXIT_LABELS) {
            world.getChunkAt((cx + exit.dx()) >> 4, (cz + exit.dz()) >> 4).load();
        }
        world.getChunkAt(cx >> 4, (cz + 21) >> 4).load();
    }

    private void spawnNpc(NPCRegistry registry, World world, int cx, int baseY, int cz, LobbyBlueprint.NpcSpot spot) {
        Location location = new Location(
                world,
                cx + spot.dx() + 0.5,
                baseY + spot.dy(),
                cz + spot.dz() + 0.5,
                spot.yaw(),
                0.0f
        );
        world.getChunkAt(location).load();
        NPC npc = findLobbyNpc(registry, spot.role());
        if (npc == null) npc = registry.createNPC(EntityType.PLAYER, spot.displayName());
        npc.data().setPersistent(CITIZENS_ROLE, spot.role());
        npc.setName(spot.displayName());
        npc.setAlwaysUseNameHologram(true);
        npc.setProtected(true);
        npc.setUseMinecraftAI(false);
        LookClose look = npc.getOrAddTrait(LookClose.class);
        look.lookClose(true);
        look.setRange(9.0);
        look.setRealisticLooking(true);
        look.setPerPlayer(true);
        npc.getOrAddTrait(SkinTrait.class).setSkinName(spot.skinName(), false);
        if (npc.isSpawned()) npc.teleport(location, PlayerTeleportEvent.TeleportCause.PLUGIN);
        else if (!npc.spawn(location)) {
            plugin.getLogger().warning("Não foi possível posicionar o NPC " + spot.displayName() + ".");
            return;
        }
        if (npc.getEntity() instanceof LivingEntity living) {
            equipNpc(living.getEquipment(), spot.role());
        }
    }

    private NPC findLobbyNpc(NPCRegistry registry, String role) {
        NPC selected = null;
        List<NPC> duplicates = new ArrayList<>();
        for (NPC npc : registry) {
            if (!role.equals(npc.data().get(CITIZENS_ROLE))) continue;
            if (selected == null) selected = npc;
            else duplicates.add(npc);
        }
        duplicates.forEach(NPC::destroy);
        return selected;
    }

    private void equipNpc(EntityEquipment equipment, String role) {
        switch (role) {
            case "clans" -> {
                equipment.setHelmet(trimmed(Material.DIAMOND_HELMET, TrimMaterial.REDSTONE, TrimPattern.SENTRY, true));
                equipment.setChestplate(trimmed(Material.DIAMOND_CHESTPLATE, TrimMaterial.NETHERITE, TrimPattern.WARD, true));
                equipment.setLeggings(trimmed(Material.NETHERITE_LEGGINGS, TrimMaterial.DIAMOND, TrimPattern.SILENCE, true));
                equipment.setBoots(trimmed(Material.NETHERITE_BOOTS, TrimMaterial.REDSTONE, TrimPattern.DUNE, true));
                equipment.setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD));
                equipment.setItemInOffHand(new ItemStack(Material.SHIELD));
            }
            case "mods" -> {
                equipment.setHelmet(new ItemStack(Material.AMETHYST_SHARD));
                equipment.setChestplate(trimmed(Material.DIAMOND_CHESTPLATE, TrimMaterial.AMETHYST, TrimPattern.SPIRE, true));
                equipment.setLeggings(trimmed(Material.NETHERITE_LEGGINGS, TrimMaterial.AMETHYST, TrimPattern.EYE, true));
                equipment.setBoots(leather(Material.LEATHER_BOOTS, DyeColor.PURPLE.getColor()));
                equipment.setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD));
                equipment.setItemInOffHand(new ItemStack(Material.AMETHYST_SHARD));
            }
            case "guide" -> equipSimple(equipment, DyeColor.LIME, Material.WRITTEN_BOOK);
            case "trade" -> equipSimple(equipment, DyeColor.YELLOW, Material.EMERALD);
            case "wilds" -> equipSimple(equipment, DyeColor.LIGHT_BLUE, Material.COMPASS);
            default -> { }
        }
    }

    private void equipSimple(EntityEquipment equipment, DyeColor dyeColor, Material heldItem) {
        org.bukkit.Color color = dyeColor.getColor();
        equipment.setChestplate(leather(Material.LEATHER_CHESTPLATE, color));
        equipment.setLeggings(leather(Material.LEATHER_LEGGINGS, color));
        equipment.setBoots(leather(Material.LEATHER_BOOTS, color));
        equipment.setItemInMainHand(new ItemStack(heldItem));
    }

    private ItemStack leather(Material material, org.bukkit.Color color) {
        ItemStack item = new ItemStack(material);
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        meta.setColor(color);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack trimmed(Material material, TrimMaterial trimMaterial, TrimPattern pattern, boolean glint) {
        ItemStack item = new ItemStack(material);
        if (item.getItemMeta() instanceof ArmorMeta meta) {
            meta.setTrim(new ArmorTrim(trimMaterial, pattern));
            meta.setEnchantmentGlintOverride(glint);
            item.setItemMeta(meta);
        }
        return item;
    }

    private NamedTextColor accentColor(String key) {
        return switch (key) {
            case "green" -> NamedTextColor.GREEN;
            case "gold" -> NamedTextColor.GOLD;
            case "red" -> NamedTextColor.RED;
            case "aqua" -> NamedTextColor.AQUA;
            case "light_purple" -> NamedTextColor.LIGHT_PURPLE;
            default -> NamedTextColor.WHITE;
        };
    }

    private void spawnLabel(World world, int x, double y, int z, Component text, String id, float scale) {
        world.spawn(new Location(world, x + 0.5, y, z + 0.5), TextDisplay.class, display -> {
            display.getPersistentDataContainer().set(entityKey, PersistentDataType.STRING, id);
            display.text(text);
            display.setBillboard(Display.Billboard.CENTER);
            display.setSeeThrough(false);
            display.setShadowed(true);
            display.setViewRange(3.0f);
            display.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0),
                    new AxisAngle4f(),
                    new Vector3f(scale, scale, scale),
                    new AxisAngle4f()));
            display.setPersistent(true);
        });
    }

    private void activateBeacon(World world, int cx, int baseY, int cz) {
        Block block = world.getBlockAt(cx, baseY, cz);
        if (block.getType() != Material.BEACON) return;
        for (int y = baseY + 1; y < world.getMaxHeight(); y++) {
            Block above = world.getBlockAt(cx, y, cz);
            if (!above.getType().isAir() && !isBeaconBeamTransparent(above.getType())) {
                above.setType(Material.AIR, false);
            }
        }
        if (block.getState() instanceof Beacon beacon) {
            beacon.setPrimaryEffect(PotionEffectType.SPEED);
            beacon.setSecondaryEffect(PotionEffectType.REGENERATION);
            beacon.update(true, true);
        }
    }

    private boolean isBeaconBeamTransparent(Material material) {
        return material == Material.GLASS || material.name().endsWith("_STAINED_GLASS");
    }

    private void sealSubsoil(CommandSender sender) {
        if (building) {
            sender.sendMessage("§eUma manutenção do Nemeton já está em andamento.");
            return;
        }
        World world = world();
        if (world == null) {
            sender.sendMessage("§cMundo do Nemeton não carregado.");
            return;
        }
        building = true;
        removeLobbyMobs(world);
        int cx = blockCenterX(), cz = blockCenterZ();
        int radius = settings.hub().radius();
        int baseY = lobbyBaseY(world);
        List<Runnable> changes = new ArrayList<>();
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                if (Math.hypot(x + 0.5 - settings.hub().centerX(), z + 0.5 - settings.hub().centerZ()) > radius) continue;
                int fx = x, fz = z;
                changes.add(() -> {
                    for (int y = world.getMinHeight() + 1; y < baseY; y++) {
                        Block b = world.getBlockAt(fx, y, fz);
                        if (b.getType().isSolid()) continue;
                        b.setType(y < 0 ? Material.DEEPSLATE : Material.STONE, false);
                    }
                });
            }
        }
        sender.sendMessage("§6Selagem do subsolo iniciada (" + changes.size() + " colunas).");
        Iterator<Runnable> iterator = changes.iterator();
        new BukkitRunnable() {
            @Override public void run() {
                int count = 0;
                while (iterator.hasNext() && count++ < 300) iterator.next().run();
                if (iterator.hasNext()) return;
                cancel();
                building = false;
                world.save();
                sender.sendMessage("§aSubsolo do Nemeton totalmente selado e salvo.");
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void evaluateTerrain(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("§eUse /nemetonadmin avaliar <x> <z> [raio]");
            return;
        }
        World world = world();
        if (world == null) {
            sender.sendMessage("§cMundo do Nemeton não carregado.");
            return;
        }
        int centerX = Integer.parseInt(args[1]);
        int centerZ = Integer.parseInt(args[2]);
        int radius = args.length >= 4 ? Math.max(32, Math.min(384, Integer.parseInt(args[3]))) : 128;
        int step = radius <= 96 ? 16 : 32;
        int samples = 0, water = 0, open = 0, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        Map<Biome, Integer> biomes = new HashMap<>();
        Map<Material, Integer> surfaces = new EnumMap<>(Material.class);
        for (int x = centerX - radius; x <= centerX + radius; x += step) {
            for (int z = centerZ - radius; z <= centerZ + radius; z += step) {
                Block top = world.getHighestBlockAt(x, z, HeightMap.WORLD_SURFACE);
                Material surface = top.getType();
                Biome biome = top.getBiome();
                samples++;
                minY = Math.min(minY, top.getY());
                maxY = Math.max(maxY, top.getY());
                biomes.merge(biome, 1, Integer::sum);
                surfaces.merge(surface, 1, Integer::sum);
                if (isWaterSurface(surface)) water++;
                if (isOpenLobbyBiome(biome)) open++;
            }
        }
        sender.sendMessage("§6Avaliação " + centerX + ", " + centerZ + " raio " + radius
                + "§7 — amostras: " + samples
                + ", água: " + percent(water, samples)
                + ", aberto: " + percent(open, samples)
                + ", altura: " + minY + "–" + maxY + " (Δ" + (maxY - minY) + ")");
        sender.sendMessage("§7Biomas: " + topEntries(biomes));
        sender.sendMessage("§7Superfície: " + topEntries(surfaces));
    }

    private void setSpawn(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§eUse este comando dentro do jogo, no ponto exato do novo spawn.");
            return;
        }
        Location location = player.getLocation();
        World world = location.getWorld();
        if (world == null || !world.getName().equals(settings.hub().world())) {
            sender.sendMessage("§cO spawn do Nemeton precisa ficar no mundo " + settings.hub().world() + ".");
            return;
        }

        double x = Math.floor(location.getX()) + 0.5;
        double y = location.getY();
        double z = Math.floor(location.getZ()) + 0.5;
        float yaw = location.getYaw();
        float pitch = location.getPitch();

        plugin.getConfig().set("nemeton.x", x);
        plugin.getConfig().set("nemeton.y", y);
        plugin.getConfig().set("nemeton.z", z);
        plugin.getConfig().set("nemeton.yaw", (double) yaw);
        plugin.getConfig().set("nemeton.pitch", (double) pitch);
        plugin.saveConfig();

        settings.updateHub(new Settings.Hub(settings.hub().world(), x, y, z, yaw, pitch,
                settings.hub().centerX(), settings.hub().centerZ(), settings.hub().radius(),
                settings.hub().warmup(), settings.hub().cooldown()));
        world.setSpawnLocation(location.getBlockX(), location.getBlockY(), location.getBlockZ(), yaw);
        player.setCompassTarget(new Location(world, settings.hub().centerX(), y, settings.hub().centerZ()));
        sender.sendMessage("§aSpawn do Nemeton atualizado para §f" + world.getName() + " "
                + String.format(Locale.ROOT, "%.1f %.1f %.1f", x, y, z) + "§a.");
    }

    private void copyTree(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage("§eUse /nemetonadmin copiararvore <x> <y-do-solo> <z>");
            return;
        }
        if (building) {
            sender.sendMessage("§eUma construção do Nemeton já está em andamento.");
            return;
        }
        World world = world();
        if (world == null) {
            sender.sendMessage("§cMundo do Nemeton não carregado.");
            return;
        }

        final int targetX, targetY, targetZ;
        try {
            targetX = Integer.parseInt(args[1]);
            targetY = Integer.parseInt(args[2]);
            targetZ = Integer.parseInt(args[3]);
        } catch (NumberFormatException exception) {
            sender.sendMessage("§cAs coordenadas precisam ser números inteiros.");
            return;
        }
        if (targetY - TREE_COPY_BELOW <= world.getMinHeight()
                || targetY + TREE_COPY_ABOVE >= world.getMaxHeight()) {
            sender.sendMessage("§cA árvore não cabe nessa altura.");
            return;
        }

        int sourceX = blockCenterX(), sourceZ = blockCenterZ();
        int sourceGround = lobbyBaseY(world);
        int width = TREE_COPY_RADIUS * 2 + 1;
        int height = TREE_COPY_BELOW + TREE_COPY_ABOVE + 1;
        int layerSize = width * width;
        int scanSize = layerSize * height;
        List<TreeBlock> blocks = new ArrayList<>();
        building = true;
        sender.sendMessage("§6Copiando a árvore do Nemeton para §f" + targetX + " " + targetY + " " + targetZ + "§6.");

        new BukkitRunnable() {
            private int scanIndex;
            private boolean scanFinished;
            private Iterator<TreeBlock> placement;
            private int minimumDy;
            private int placed;

            @Override public void run() {
                if (!scanFinished) {
                    int scanned = 0;
                    while (scanIndex < scanSize && scanned++ < 6000) {
                        int yIndex = scanIndex / layerSize;
                        int remainder = scanIndex % layerSize;
                        int dx = remainder / width - TREE_COPY_RADIUS;
                        int dz = remainder % width - TREE_COPY_RADIUS;
                        int dy = yIndex - TREE_COPY_BELOW;
                        scanIndex++;

                        Block source = world.getBlockAt(sourceX + dx, sourceGround + dy, sourceZ + dz);
                        if (!isTreeReplicaMaterial(source.getType())) continue;
                        blocks.add(new TreeBlock(dx, dy, dz, source.getBlockData().clone()));
                    }
                    if (scanIndex < scanSize) return;
                    scanFinished = true;
                    minimumDy = blocks.stream().mapToInt(TreeBlock::dy).min().orElse(0);
                    placement = blocks.iterator();
                }

                int changed = 0;
                while (placement.hasNext() && changed++ < BLOCKS_PER_TICK) {
                    TreeBlock treeBlock = placement.next();
                    Block target = world.getBlockAt(targetX + treeBlock.dx(),
                            targetY + treeBlock.dy() - minimumDy, targetZ + treeBlock.dz());
                    target.setBlockData(treeBlock.data(), false);
                    placed++;
                }
                if (placement.hasNext()) return;

                cancel();
                building = false;
                world.save();
                sender.sendMessage("§aÁrvore copiada (" + placed + " blocos).");
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private boolean isTreeReplicaMaterial(Material material) {
        return switch (material) {
            case DARK_OAK_WOOD, STRIPPED_DARK_OAK_WOOD, SPRUCE_WOOD, MANGROVE_ROOTS,
                    DARK_OAK_LOG, STRIPPED_DARK_OAK_LOG, SPRUCE_LOG,
                    OAK_LEAVES, DARK_OAK_LEAVES, SPRUCE_LEAVES, AZALEA_LEAVES, FLOWERING_AZALEA_LEAVES,
                    HANGING_ROOTS, CAVE_VINES, SEA_LANTERN, SHROOMLIGHT, IRON_CHAIN, LANTERN, SOUL_LANTERN -> true;
            default -> false;
        };
    }

    public boolean isInside(Location location) {
        if (location.getWorld() == null || !location.getWorld().getName().equals(settings.hub().world())) return false;
        double dx = location.getX() - settings.hub().centerX();
        double dz = location.getZ() - settings.hub().centerZ();
        return dx * dx + dz * dz <= settings.hub().radius() * settings.hub().radius();
    }

    private void removeLobbyMobs(World world) {
        int radius = Math.max(settings.hub().radius(), LobbyBlueprint.CLEAR_RADIUS) + 4;
        BoundingBox area = new BoundingBox(settings.hub().centerX() - radius, world.getMinHeight(), settings.hub().centerZ() - radius,
                settings.hub().centerX() + radius, world.getMaxHeight(), settings.hub().centerZ() + radius);
        world.getNearbyEntities(area).forEach(entity -> {
            if (entity instanceof Player) return;
            if (entity.getPersistentDataContainer().has(entityKey, PersistentDataType.STRING)) return;
            if (entity.getPersistentDataContainer().has(monumentKey, PersistentDataType.STRING)) return;
            if (entity.getPersistentDataContainer().has(muralKey, PersistentDataType.STRING)) return;
            if (entity.getPersistentDataContainer().has(tutorialCalloutKey, PersistentDataType.STRING)) return;
            if (entity.hasMetadata("NPC")) return;
            if (!isInside(entity.getLocation())) return;
            if (entity instanceof LivingEntity || entity instanceof Projectile || entity instanceof TNTPrimed
                    || entity instanceof FallingBlock || entity instanceof AreaEffectCloud || entity instanceof EvokerFangs) {
                entity.remove();
            }
        });
    }

    private int lobbyBaseY(World world) {
        int configured = (int) Math.floor(settings.hub().y()) - 1;
        return Math.max(world.getMinHeight() + 8, Math.min(world.getMaxHeight() - LobbyBlueprint.MAX_BUILD_Y - 12, configured));
    }

    private int terrainSurfaceY(World world, int x, int z) {
        int maximum = Math.min(world.getMaxHeight() - 2, 130);
        for (int y = maximum; y >= world.getMinHeight(); y--) {
            Material material = world.getBlockAt(x, y, z).getType();
            if (isTerrainBase(material)) return y;
        }
        return world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
    }

    private boolean isTerrainBase(Material material) {
        return switch (material) {
            case GRASS_BLOCK, DIRT, COARSE_DIRT, ROOTED_DIRT, PODZOL, MYCELIUM, MOSS_BLOCK,
                    STONE, ANDESITE, DIORITE, GRANITE, SAND, RED_SAND, GRAVEL, CLAY,
                    DIRT_PATH, PACKED_MUD, MUD_BRICKS, COBBLESTONE, MOSSY_COBBLESTONE,
                    STONE_BRICKS, MOSSY_STONE_BRICKS, POLISHED_DEEPSLATE, SMOOTH_BASALT,
                    DEEPSLATE_BRICKS, SNOW_BLOCK -> true;
            default -> false;
        };
    }

    private boolean isWaterSurface(Material material) {
        return material == Material.WATER || material == Material.SEAGRASS || material == Material.TALL_SEAGRASS
                || material == Material.KELP || material == Material.KELP_PLANT || material == Material.BUBBLE_COLUMN
                || material == Material.ICE || material == Material.FROSTED_ICE || material == Material.BLUE_ICE
                || material == Material.PACKED_ICE;
    }

    private boolean isOpenLobbyBiome(Biome biome) {
        String name = biome.name();
        return name.contains("PLAINS") || name.contains("MEADOW") || name.contains("SAVANNA")
                || name.contains("CHERRY_GROVE") || name.contains("FOREST");
    }

    private String percent(int value, int total) {
        return String.format(Locale.ROOT, "%.1f%%", total == 0 ? 0.0 : value * 100.0 / total);
    }

    private <T> String topEntries(Map<T, Integer> counts) {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<T, Integer>comparingByValue().reversed())
                .limit(4)
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .reduce((left, right) -> left + ", " + right)
                .orElse("nenhum");
    }

    private double clampDouble(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private World world() { return Bukkit.getWorld(settings.hub().world()); }
    private int blockCenterX() { return (int) Math.floor(settings.hub().centerX()); }
    private int blockCenterZ() { return (int) Math.floor(settings.hub().centerZ()); }
}
