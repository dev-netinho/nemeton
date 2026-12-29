package dev.nemeton.service;

import dev.nemeton.domain.BossType;
import dev.nemeton.integration.BedrockForms;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public final class NemetonPlusService implements Listener, TabExecutor {
    public static final String ROOT_ESSENCE = "root_essence";
    public static final String ROOT_BLADE = "root_blade";
    public static final String WARDEN_AXE = "warden_axe";
    public static final String SENTINEL_CHESTPLATE = "sentinel_chestplate";
    public static final String ABYSS_HEART = "abyss_heart";
    public static final String END_HEART = "end_heart";
    public static final String SIEGE_CHARGE = "siege_charge";
    public static final String TIDAL_EYE = "tidal_eye";
    public static final String DEEP_ECHO = "deep_echo";
    public static final String BACKPACK_PREVIEW = "backpack_preview";
    public static final String TIDAL_TRIDENT = "tidal_trident";
    public static final String ECHO_BOOTS = "echo_boots";
    public static final String TIDAL_OFFERING = "tidal_offering";
    public static final String ECHO_OFFERING = "echo_offering";

    private static final Set<String> PACKED_MODELS = Set.of(
            ROOT_ESSENCE, ROOT_BLADE, WARDEN_AXE, SENTINEL_CHESTPLATE, ABYSS_HEART, END_HEART
    );

    private static final int[] GRID_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};

    private static final Set<Material> ESSENCE_ORES = EnumSet.of(
            Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE,
            Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE,
            Material.GOLD_ORE, Material.DEEPSLATE_GOLD_ORE,
            Material.REDSTONE_ORE, Material.DEEPSLATE_REDSTONE_ORE,
            Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE,
            Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE,
            Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE);

    private final JavaPlugin plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey trophyBossKey;
    private final Random random = new Random();
    private java.util.function.Consumer<Player> essenceFoundHook;

    public NemetonPlusService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "plus_item");
        this.trophyBossKey = new NamespacedKey(plugin, "trophy_boss");
        registerRecipes();
    }

    public void setEssenceFoundHook(java.util.function.Consumer<Player> hook) {
        this.essenceFoundHook = hook;
    }

    public List<ItemStack> showcaseRelics() {
        return List.of(axe(), chestplate(), tidalTrident(), echoBoots());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Comando disponível apenas em jogo.");
            return true;
        }
        String sub = args.length == 0 ? "guia" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "itens", "items", "receitas" -> openItemsCatalog(player);
            case "mods", "guia", "ajuda" -> sendGuide(player);
            case "restaurar", "corrigir" -> {
                int fixed = repairInventory(player);
                player.sendMessage(fixed == 0
                        ? "§eNenhum item Nemeton+ antigo foi encontrado no seu inventário."
                        : "§a" + fixed + " item(ns) Nemeton+ foram restaurados.");
            }
            case "give", "pegar" -> giveShowcase(player, args.length >= 2 ? args[1] : null);
            default -> {
                player.sendMessage("§cUse /mods, /mods itens, /mods restaurar ou /mods give [item].");
                return true;
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("guia", "itens", "restaurar", "give").stream()
                    .filter(option -> option.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give") && sender.hasPermission("nemeton.admin")) {
            return List.of("tudo", "essencia", "lamina", "machado", "peitoral", "tridente", "botas",
                            "cerco", "oferenda_mares", "oferenda_eco", "trofeus")
                    .stream().filter(option -> option.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMine(BlockBreakEvent event) {
        if (event.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        Material type = event.getBlock().getType();
        if (!ESSENCE_ORES.contains(type)) return;
        double chance = switch (type) {
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE, EMERALD_ORE, DEEPSLATE_EMERALD_ORE -> 0.085;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE, LAPIS_ORE, DEEPSLATE_LAPIS_ORE -> 0.048;
            case IRON_ORE, DEEPSLATE_IRON_ORE, REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE -> 0.028;
            default -> 0.018;
        };
        if (random.nextDouble() > chance) return;
        event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), essence(1));
        event.getPlayer().sendActionBar(Component.text("✦ Você encontrou uma Essência do Nemeton.", NamedTextColor.LIGHT_PURPLE));
        if (essenceFoundHook != null) essenceFoundHook.accept(event.getPlayer());
    }

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        String id = plusId(result);
        if (id == null) return;
        if (!matchesRecipe(id, event.getInventory().getMatrix())) {
            event.getInventory().setResult(new ItemStack(Material.AIR));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        String id = plusId(event.getCurrentItem());
        if (id == null) return;
        if (!matchesRecipe(id, event.getInventory().getMatrix())) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                player.sendMessage("§cUse Essências/Relíquias de Boss verdadeiras do Nemeton+. Itens comuns não servem na forja.");
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> repairInventory(event.getPlayer()), 40L);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> repairInventory(event.getPlayer()), 40L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onGuiDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof CatalogHolder || holder instanceof RecipeHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof CatalogHolder catalog) {
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player player)) return;
            int raw = event.getRawSlot();
            if (raw == 40) {
                player.closeInventory();
                return;
            }
            String selectedId = catalog.entries().get(raw);
            if (selectedId != null) {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.15f);
                openRecipeGui(player, selectedId);
            }
            return;
        }
        if (holder instanceof RecipeHolder) {
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player player)) return;
            int raw = event.getRawSlot();
            if (raw == 40) {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.0f);
                openItemsCatalog(player);
            } else if (raw == 44) {
                player.closeInventory();
            }
            return;
        }
        if (event.getWhoClicked() instanceof Player player) {
            Bukkit.getScheduler().runTask(plugin, () -> repairInventory(player));
        }
    }

    private void registerRecipes() {
        register(new NamespacedKey(plugin, "root_blade"), sword(), recipe -> {
            recipe.shape(" E ", "ESE", " E ");
            recipe.setIngredient('E', Material.AMETHYST_SHARD);
            recipe.setIngredient('S', Material.DIAMOND_SWORD);
        });
        register(new NamespacedKey(plugin, "warden_axe"), axe(), recipe -> {
            recipe.shape(" H ", "EAE", " E ");
            recipe.setIngredient('H', Material.NETHER_STAR);
            recipe.setIngredient('E', Material.AMETHYST_SHARD);
            recipe.setIngredient('A', Material.DIAMOND_AXE);
        });
        register(new NamespacedKey(plugin, "sentinel_chestplate"), chestplate(), recipe -> {
            recipe.shape("EHE", "ECE", "EEE");
            recipe.setIngredient('H', Material.DRAGON_BREATH);
            recipe.setIngredient('E', Material.AMETHYST_SHARD);
            recipe.setIngredient('C', Material.DIAMOND_CHESTPLATE);
        });
        register(new NamespacedKey(plugin, "tidal_trident"), tidalTrident(), recipe -> {
            recipe.shape("ETE", "PRP", " E ");
            recipe.setIngredient('E', Material.AMETHYST_SHARD);
            recipe.setIngredient('T', Material.HEART_OF_THE_SEA);
            recipe.setIngredient('P', Material.PRISMARINE_SHARD);
            recipe.setIngredient('R', Material.TRIDENT);
        });
        register(new NamespacedKey(plugin, "echo_boots"), echoBoots(), recipe -> {
            recipe.shape("EDE", "EBE", "SES");
            recipe.setIngredient('E', Material.AMETHYST_SHARD);
            recipe.setIngredient('D', Material.ECHO_SHARD);
            recipe.setIngredient('B', Material.DIAMOND_BOOTS);
            recipe.setIngredient('S', Material.SCULK);
        });
        register(new NamespacedKey(plugin, "siege_charge"), siegeCharge(1), recipe -> {
            recipe.shape("TET", "EOE", "TET");
            recipe.setIngredient('T', Material.TNT);
            recipe.setIngredient('E', Material.AMETHYST_SHARD);
            recipe.setIngredient('O', Material.ENDER_EYE);
        });
        register(new NamespacedKey(plugin, "tidal_offering"), tidalOffering(1), recipe -> {
            recipe.shape("PEP", "EHE", "PEP");
            recipe.setIngredient('P', Material.PRISMARINE_SHARD);
            recipe.setIngredient('E', Material.AMETHYST_SHARD);
            recipe.setIngredient('H', Material.HEART_OF_THE_SEA);
        });
        register(new NamespacedKey(plugin, "echo_offering"), echoOffering(1), recipe -> {
            recipe.shape("SES", "EFE", "SES");
            recipe.setIngredient('S', Material.SCULK);
            recipe.setIngredient('E', Material.AMETHYST_SHARD);
            recipe.setIngredient('F', Material.ECHO_SHARD);
        });
    }

    public boolean isSiegeCharge(ItemStack item) { return SIEGE_CHARGE.equals(plusId(item)); }
    public boolean isTidalOffering(ItemStack item) { return TIDAL_OFFERING.equals(plusId(item)); }
    public boolean isEchoOffering(ItemStack item) { return ECHO_OFFERING.equals(plusId(item)); }

    public Optional<BossType> trophyBoss(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) return Optional.empty();
        ItemMeta meta = item.getItemMeta();
        String bossName = meta.getPersistentDataContainer().get(trophyBossKey, PersistentDataType.STRING);
        if (bossName != null) {
            try { return Optional.of(BossType.valueOf(bossName)); }
            catch (IllegalArgumentException ignored) { }
        }
        return BossType.fromTrophyId(plusId(item));
    }

    public ItemStack essence(int amount) { return item(ROOT_ESSENCE, amount); }

    public ItemStack bossDrop(BossType boss) {
        return item(boss.dropItemId(), 1);
    }

    public ItemStack trophy(BossType boss) {
        Material material = trophyMaterial(boss);
        ItemStack stack = tagged(material, boss.trophyItemId(), 1, "§6✦ " + boss.trophyName(),
                "§7Relíquia física do " + boss.displayName() + ".",
                "§aColoque dentro do claim do seu Clã para pontuar na Coroa.",
                "§cAtenção: roubável por invasores durante Cerco 24/7!");
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(trophyBossKey, PersistentDataType.STRING, boss.name());
        meta.setRarity(ItemRarity.EPIC);
        stack.setItemMeta(meta);
        return stack;
    }

    public Material trophyMaterial(BossType boss) {
        return switch (boss) {
            case WITHER -> Material.WITHER_SKELETON_SKULL;
            case ENDER_DRAGON -> Material.DRAGON_HEAD;
            case ELDER_GUARDIAN -> Material.CONDUIT;
            case WARDEN -> Material.SCULK_CATALYST;
        };
    }

    public ItemStack siegeCharge(int amount) {
        return tagged(Material.TNT, SIEGE_CHARGE, amount, "§cCarga de Cerco",
                "§7Clique direito perto de um Clã inimigo para iniciar Cerco 24/7.",
                "§83 min de preparo + 30 min de explosões/saque · Alarme no Discord.");
    }

    public ItemStack tidalOffering(int amount) {
        return tagged(Material.PRISMARINE_CRYSTALS, TIDAL_OFFERING, amount, "§bOferenda das Marés",
                "§7Ritual de re-invocação do Elder Guardian Ancestral.",
                "§8Clique direito numa Lanterna do Mar cercada por 8 Prismarinos.");
    }

    public ItemStack echoOffering(int amount) {
        return tagged(Material.DISC_FRAGMENT_5, ECHO_OFFERING, amount, "§3Oferenda do Eco",
                "§7Ritual de re-invocação do Warden Ancestral.",
                "§8Clique direito num Sculk Shrieker/Sensor cercado por Sculk.");
    }

    public ItemStack tidalTrident() {
        ItemStack item = tagged(Material.TRIDENT, TIDAL_TRIDENT, "§bTridente das Marés",
                "§7Relíquia marítima forjada com o Olho das Marés.",
                "§8Receita: Tridente + Olho das Marés + 2 Prismarinos + 3 Essências.");
        enchant(item, "loyalty", 3);
        enchant(item, "impaling", 5);
        enchant(item, "channeling", 1);
        enchant(item, "unbreaking", 3);
        enchant(item, "mending", 1);
        return item;
    }

    public ItemStack echoBoots() {
        ItemStack item = tagged(Material.DIAMOND_BOOTS, ECHO_BOOTS, "§3Botas do Eco Silencioso",
                "§7Passos silenciosos forjados com o Eco Profundo do Warden.",
                "§8Receita: Botas de Diamante + Eco Profundo + 2 Sculks + 5 Essências.");
        applyTrim(item, TrimMaterial.DIAMOND, TrimPattern.SILENCE);
        enchant(item, "swift_sneak", 3);
        enchant(item, "feather_falling", 4);
        enchant(item, "unbreaking", 3);
        enchant(item, "mending", 1);
        return item;
    }

    private void register(NamespacedKey key, ItemStack result, java.util.function.Consumer<ShapedRecipe> setup) {
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        setup.accept(recipe);
        Bukkit.addRecipe(recipe, true);
    }

    private void sendGuide(Player player) {
        if (BedrockForms.sendSimple(plugin, player,
                "Nemeton+ Vanilla+",
                "O servidor é 100% crossplay sem modpack obrigatório.\n\n"
                        + "• Essência do Nemeton: drop raro ao minerar minérios no Survival.\n"
                        + "• 4 Grandes Bosses: Wither, Dragão, Elder Guardian e Warden dropam materiais de relíquia e Troféus físicos colocáveis na base do Clã.\n"
                        + "• Rituais: re-invoque Elder Guardian e Warden com Oferendas em altares Survival.\n"
                        + "• Cerco 24/7: forje a Carga de Cerco para atacar bases de Clãs.",
                index -> {
                    if (index == 0) openItemsCatalog(player);
                    else if (index == 1) player.performCommand("mapa");
                    else if (index == 2 && player.hasPermission("nemeton.admin")) giveShowcase(player, "tudo");
                },
                player.hasPermission("nemeton.admin")
                        ? new String[]{"Ver receitas e itens", "Abrir /mapa", "Receber vitrine admin", "Fechar"}
                        : new String[]{"Ver receitas e itens", "Abrir /mapa", "Fechar"})) {
            return;
        }
        player.sendMessage("§d§lNemeton+ Vanilla+");
        player.sendMessage("§7Itens autorais sem modpack — compatível com Java, Bedrock e Horizon.");
        player.sendMessage("§fEssências: §7drop raro ao minerar minérios (maior chance em Diamante/Esmeralda).");
        player.sendMessage("§f4 Grandes Bosses: §7Wither, Dragão, Elder Guardian e Warden dropam relíquias e Troféus de Clã.");
        player.sendMessage("§fReceitas 3×3: §7abra §f/mods itens §7para visualizar cada grade 3×3 montada.");
        String mapUrl = liveMapUrl();
        if (!mapUrl.isBlank()) {
            player.sendMessage(Component.text("§bAbrir mapa ao vivo").clickEvent(ClickEvent.openUrl(mapUrl)));
        }
        player.sendMessage("§7Use §f/mods restaurar §7caso algum item antigo precise atualizar metadados.");
    }

    public void openItemsCatalog(Player player) {
        if (openBedrockCatalog(player)) return;
        Map<Integer, String> entries = new HashMap<>();
        Inventory inventory = Bukkit.createInventory(new CatalogHolder(entries), 45, Component.text("Nemeton+ • Catálogo & Receitas"));
        ItemStack pane = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < inventory.getSize(); i++) inventory.setItem(i, pane);

        inventory.setItem(4, uiItem(Material.CRAFTING_TABLE, "§d§lCatálogo Nemeton+",
                "§7Clique em qualquer item para abrir",
                "§7a grade 3×3 montada ou a origem do drop."));

        placeCatalogItem(inventory, entries, 10, ROOT_ESSENCE, essence(1), "§eClique para ver onde minerar");
        placeCatalogItem(inventory, entries, 11, ROOT_BLADE, sword(), "§eClique para ver a receita 3×3");
        placeCatalogItem(inventory, entries, 12, WARDEN_AXE, axe(), "§eClique para ver a receita 3×3");
        placeCatalogItem(inventory, entries, 13, SENTINEL_CHESTPLATE, chestplate(), "§eClique para ver a receita 3×3");
        placeCatalogItem(inventory, entries, 14, TIDAL_TRIDENT, tidalTrident(), "§eClique para ver a receita 3×3");
        placeCatalogItem(inventory, entries, 15, ECHO_BOOTS, echoBoots(), "§eClique para ver a receita 3×3");
        placeCatalogItem(inventory, entries, 16, BACKPACK_PREVIEW, backpackPreview(), "§eClique para ver a receita 3×3");

        placeCatalogItem(inventory, entries, 19, SIEGE_CHARGE, siegeCharge(1), "§eClique para ver a receita 3×3");
        placeCatalogItem(inventory, entries, 20, TIDAL_OFFERING, tidalOffering(1), "§eClique para ver receita & altar");
        placeCatalogItem(inventory, entries, 21, ECHO_OFFERING, echoOffering(1), "§eClique para ver receita & altar");
        placeCatalogItem(inventory, entries, 22, ABYSS_HEART, item(ABYSS_HEART, 1), "§eDrop do Wither");
        placeCatalogItem(inventory, entries, 23, END_HEART, item(END_HEART, 1), "§eDrop do Dragão do End");
        placeCatalogItem(inventory, entries, 24, TIDAL_EYE, item(TIDAL_EYE, 1), "§eDrop do Elder Guardian");
        placeCatalogItem(inventory, entries, 25, DEEP_ECHO, item(DEEP_ECHO, 1), "§eDrop do Warden");

        placeCatalogItem(inventory, entries, 29, BossType.WITHER.trophyItemId(), trophy(BossType.WITHER), "§eTroféu colocável de Clã");
        placeCatalogItem(inventory, entries, 30, BossType.ENDER_DRAGON.trophyItemId(), trophy(BossType.ENDER_DRAGON), "§eTroféu colocável de Clã");
        placeCatalogItem(inventory, entries, 32, BossType.ELDER_GUARDIAN.trophyItemId(), trophy(BossType.ELDER_GUARDIAN), "§eTroféu colocável de Clã");
        placeCatalogItem(inventory, entries, 33, BossType.WARDEN.trophyItemId(), trophy(BossType.WARDEN), "§eTroféu colocável de Clã");

        inventory.setItem(40, uiItem(Material.BARRIER, "§cFechar"));
        player.openInventory(inventory);
    }

    private void openRecipeGui(Player player, String id) {
        RecipeVisual visual = recipeVisual(id);
        String guiTitle = "3×3 • " + visual.title();
        if (guiTitle.length() > 28) guiTitle = visual.title();
        Inventory inventory = Bukkit.createInventory(new RecipeHolder(id), 45, Component.text(guiTitle));
        ItemStack pane = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < inventory.getSize(); i++) inventory.setItem(i, pane);

        ItemStack[] matrix = visual.matrix();
        for (int i = 0; i < 9; i++) {
            inventory.setItem(GRID_SLOTS[i], matrix == null || matrix[i] == null ? new ItemStack(Material.AIR) : matrix[i]);
        }

        if (matrix != null) {
            inventory.setItem(23, uiItem(Material.CRAFTING_TABLE, "§aForja na Bancada 3×3",
                    "§7Coloque os ingredientes exatamente",
                    "§7nas posições mostradas à esquerda."));
        } else {
            inventory.setItem(23, uiItem(Material.COMPASS, "§bOrigem Survival",
                    "§7Este item não é forjado na bancada.",
                    "§7Veja os detalhes no livro abaixo."));
        }

        inventory.setItem(25, visual.result());
        inventory.setItem(34, uiItem(Material.BOOK, "§eDetalhes & Dicas", visual.notes()));
        inventory.setItem(40, uiItem(Material.ARROW, "§a⬅ Voltar ao Catálogo"));
        inventory.setItem(44, uiItem(Material.BARRIER, "§cFechar"));
        player.openInventory(inventory);
    }

    private boolean openBedrockCatalog(Player player) {
        if (!BedrockForms.isBedrock(player)) return false;
        List<String> ids = List.of(
                ROOT_ESSENCE, ROOT_BLADE, WARDEN_AXE, SENTINEL_CHESTPLATE,
                TIDAL_TRIDENT, ECHO_BOOTS, SIEGE_CHARGE, TIDAL_OFFERING, ECHO_OFFERING,
                BACKPACK_PREVIEW, BossType.WITHER.trophyItemId(), BossType.ELDER_GUARDIAN.trophyItemId(),
                BossType.WARDEN.trophyItemId(), BossType.ENDER_DRAGON.trophyItemId()
        );
        String[] buttons = new String[ids.size() + 1];
        for (int i = 0; i < ids.size(); i++) {
            buttons[i] = recipeVisual(ids.get(i)).title();
        }
        buttons[buttons.length - 1] = "Fechar";
        return BedrockForms.sendSimple(plugin, player,
                "Nemeton+ • Itens & Receitas",
                "Escolha um item para ver a receita 3×3 exata, ritual de invocação ou origem no Survival.",
                index -> {
                    if (index >= 0 && index < ids.size()) openBedrockItemDetail(player, ids.get(index));
                }, buttons);
    }

    private void openBedrockItemDetail(Player player, String id) {
        RecipeVisual visual = recipeVisual(id);
        StringBuilder body = new StringBuilder();
        body.append(visual.bedrockGrid()).append("\n\n");
        for (String note : visual.notes()) {
            body.append("• ").append(stripColors(note)).append("\n");
        }
        BedrockForms.sendSimple(plugin, player,
                visual.title(),
                body.toString().trim(),
                index -> {
                    if (index == 0) openBedrockCatalog(player);
                },
                "⬅ Voltar ao catálogo", "Fechar");
    }

    private RecipeVisual recipeVisual(String id) {
        ItemStack ess = essence(1);
        return switch (id) {
            case ROOT_BLADE -> new RecipeVisual("Lâmina do Nemeton", sword(),
                    new ItemStack[]{null, ess, null, ess, new ItemStack(Material.DIAMOND_SWORD), ess, null, ess, null},
                    "Grade 3×3:\n[ _ ] [ Essência ] [ _ ]\n[ Essência ] [ Espada Diam. ] [ Essência ]\n[ _ ] [ Essência ] [ _ ]",
                    "§7Sharpness IV · Looting II · Sweeping III · Unbreaking III",
                    "§7Exige 4 Essências do Nemeton genuínas.");
            case WARDEN_AXE -> new RecipeVisual("Machado do Guardião", axe(),
                    new ItemStack[]{null, item(ABYSS_HEART, 1), null, ess, new ItemStack(Material.DIAMOND_AXE), ess, null, ess, null},
                    "Grade 3×3:\n[ _ ] [ Coração Abissal ] [ _ ]\n[ Essência ] [ Machado Diam. ] [ Essência ]\n[ _ ] [ Essência ] [ _ ]",
                    "§7Sharpness IV · Efficiency IV · Unbreaking III",
                    "§7Coração Abissal dropa ao derrotar o Wither.");
            case SENTINEL_CHESTPLATE -> new RecipeVisual("Peitoral Sentinela", chestplate(),
                    new ItemStack[]{ess, item(END_HEART, 1), ess, ess, new ItemStack(Material.DIAMOND_CHESTPLATE), ess, ess, ess, ess},
                    "Grade 3×3:\n[ Essência ] [ Coração do Fim ] [ Essência ]\n[ Essência ] [ Peitoral Diam. ] [ Essência ]\n[ Essência ] [ Essência ] [ Essência ]",
                    "§7Protection IV · Thorns II · Unbreaking III · Mending",
                    "§7Coração do Fim dropa ao derrotar o Dragão do End.");
            case TIDAL_TRIDENT -> new RecipeVisual("Tridente das Marés", tidalTrident(),
                    new ItemStack[]{ess, item(TIDAL_EYE, 1), ess, new ItemStack(Material.PRISMARINE_SHARD), new ItemStack(Material.TRIDENT), new ItemStack(Material.PRISMARINE_SHARD), null, ess, null},
                    "Grade 3×3:\n[ Essência ] [ Olho das Marés ] [ Essência ]\n[ Prismarino ] [ Tridente ] [ Prismarino ]\n[ _ ] [ Essência ] [ _ ]",
                    "§7Loyalty III · Impaling V · Channeling · Unbreaking III · Mending",
                    "§7Olho das Marés dropa ao derrotar o Elder Guardian.");
            case ECHO_BOOTS -> new RecipeVisual("Botas do Eco Silencioso", echoBoots(),
                    new ItemStack[]{ess, item(DEEP_ECHO, 1), ess, ess, new ItemStack(Material.DIAMOND_BOOTS), ess, new ItemStack(Material.SCULK), ess, new ItemStack(Material.SCULK)},
                    "Grade 3×3:\n[ Essência ] [ Eco Profundo ] [ Essência ]\n[ Essência ] [ Botas Diam. ] [ Essência ]\n[ Sculk ] [ Essência ] [ Sculk ]",
                    "§7Swift Sneak III · Feather Falling IV · Unbreaking III · Mending",
                    "§7Eco Profundo dropa ao derrotar o Warden.");
            case SIEGE_CHARGE -> new RecipeVisual("Carga de Cerco", siegeCharge(1),
                    new ItemStack[]{new ItemStack(Material.TNT), ess, new ItemStack(Material.TNT), ess, new ItemStack(Material.ENDER_EYE), ess, new ItemStack(Material.TNT), ess, new ItemStack(Material.TNT)},
                    "Grade 3×3:\n[ TNT ] [ Essência ] [ TNT ]\n[ Essência ] [ Olho do Fim ] [ Essência ]\n[ TNT ] [ Essência ] [ TNT ]",
                    "§7Clique direito a até 64 blocos de um Clã inimigo.",
                    "§7Alarme por DM no Discord → 3m preparo → 30m explosões/saque.");
            case TIDAL_OFFERING -> new RecipeVisual("Oferenda das Marés", tidalOffering(1),
                    new ItemStack[]{new ItemStack(Material.PRISMARINE_SHARD), ess, new ItemStack(Material.PRISMARINE_SHARD), ess, new ItemStack(Material.HEART_OF_THE_SEA), ess, new ItemStack(Material.PRISMARINE_SHARD), ess, new ItemStack(Material.PRISMARINE_SHARD)},
                    "Grade 3×3:\n[ Prismarino ] [ Essência ] [ Prismarino ]\n[ Essência ] [ Coração do Mar ] [ Essência ]\n[ Prismarino ] [ Essência ] [ Prismarino ]",
                    "§bAltar Survival: §73×3 de blocos de Prismarino com Lanterna do Mar no centro.",
                    "§7Clique direito na Lanterna do Mar para invocar o Elder Guardian Ancestral.");
            case ECHO_OFFERING -> new RecipeVisual("Oferenda do Eco", echoOffering(1),
                    new ItemStack[]{new ItemStack(Material.SCULK), ess, new ItemStack(Material.SCULK), ess, new ItemStack(Material.ECHO_SHARD), ess, new ItemStack(Material.SCULK), ess, new ItemStack(Material.SCULK)},
                    "Grade 3×3:\n[ Sculk ] [ Essência ] [ Sculk ]\n[ Essência ] [ Frag. de Eco ] [ Essência ]\n[ Sculk ] [ Essência ] [ Sculk ]",
                    "§3Altar Survival: §73×3 de Sculk (mín. 4 Sculk) com Sculk Shrieker/Sensor no centro.",
                    "§7Clique direito no centro para invocar o Warden Ancestral.");
            case BACKPACK_PREVIEW -> new RecipeVisual("Mochila do Nemeton", backpackPreview(),
                    new ItemStack[]{new ItemStack(Material.LEATHER), new ItemStack(Material.STRING), new ItemStack(Material.LEATHER), new ItemStack(Material.LEATHER), new ItemStack(Material.CHEST), new ItemStack(Material.LEATHER), new ItemStack(Material.LEATHER), new ItemStack(Material.LEATHER), new ItemStack(Material.LEATHER)},
                    "Grade 3×3:\n[ Couro ] [ Linha ] [ Couro ]\n[ Couro ] [ Baú ] [ Couro ]\n[ Couro ] [ Couro ] [ Couro ]",
                    "§727 espaços pessoais que ficam salvos mesmo após morrer.",
                    "§7Fabricação com clique normal (sem shift) para vincular ao dono.");
            case ROOT_ESSENCE -> new RecipeVisual("Essência do Nemeton", ess, null,
                    "Origem: Mineração Survival",
                    "§7Drop raro ao quebrar minérios no Survival.",
                    "§7Melhor chance em Diamante/Esmeralda (8.5%) e drop garantido em Bosses.");
            case ABYSS_HEART -> new RecipeVisual("Coração Abissal", item(ABYSS_HEART, 1), null,
                    "Origem: Boss Wither",
                    "§7Dropado ao derrotar o Wither (junto com 16 Essências + Troféu Abissal).",
                    "§7Ingrediente principal do Machado do Guardião.");
            case END_HEART -> new RecipeVisual("Coração do Fim", item(END_HEART, 1), null,
                    "Origem: Dragão do End",
                    "§7Dropado ao derrotar o Dragão do End (24 Essências + Troféu do Fim).",
                    "§7Ingrediente principal do Peitoral Sentinela.");
            case TIDAL_EYE -> new RecipeVisual("Olho das Marés", item(TIDAL_EYE, 1), null,
                    "Origem: Elder Guardian",
                    "§7Dropado ao derrotar o Elder Guardian (12 Essências + Troféu das Marés).",
                    "§7Re-invocável via Oferenda das Marés em altar de Prismarino.");
            case DEEP_ECHO -> new RecipeVisual("Eco Profundo", item(DEEP_ECHO, 1), null,
                    "Origem: Warden",
                    "§7Dropado ao derrotar o Warden (20 Essências + Troféu do Eco).",
                    "§7Re-invocável via Oferenda do Eco em altar de Sculk.");
            default -> {
                BossType boss = BossType.fromTrophyId(id).orElse(BossType.WITHER);
                yield new RecipeVisual(boss.trophyName(), trophy(boss), null,
                        "Origem: Drop do " + boss.displayName(),
                        "§aColoque fisicamente dentro do território do seu Clã.",
                        "§eGera pontos contínuos para a Coroa da Clareira (/coroa).",
                        "§cRoubável por invasores durante Cerco 24/7!");
            }
        };
    }

    private void placeCatalogItem(Inventory inventory, Map<Integer, String> entries, int slot, String id, ItemStack stack, String hint) {
        ItemStack icon = stack.clone();
        ItemMeta meta = icon.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(Component.text(" "));
        lore.add(Component.text(hint));
        meta.lore(lore);
        icon.setItemMeta(meta);
        inventory.setItem(slot, icon);
        entries.put(slot, id);
    }

    private ItemStack backpackPreview() {
        ItemStack item = new ItemStack(Material.BUNDLE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("§6Mochila do Nemeton"));
        meta.lore(List.of(Component.text("§727 espaços pessoais persistentes."), Component.text("§8Use /mochila após fabricar.")));
        meta.setCustomModelData(7110);
        item.setItemMeta(meta);
        return item;
    }

    private void giveShowcase(Player player, String filter) {
        if (!player.hasPermission("nemeton.admin")) {
            player.sendMessage("§cApenas administração pode gerar vitrine de itens.");
            return;
        }
        String mode = filter == null ? "tudo" : filter.toLowerCase(Locale.ROOT);
        switch (mode) {
            case "essencia" -> give(player, essence(32));
            case "lamina" -> give(player, sword());
            case "machado" -> give(player, axe());
            case "peitoral" -> give(player, chestplate());
            case "tridente" -> give(player, tidalTrident());
            case "botas" -> give(player, echoBoots());
            case "cerco" -> give(player, siegeCharge(4));
            case "oferenda_mares" -> give(player, tidalOffering(2));
            case "oferenda_eco" -> give(player, echoOffering(2));
            case "trofeus" -> {
                for (BossType boss : BossType.values()) give(player, trophy(boss));
            }
            default -> {
                give(player, essence(16));
                give(player, sword());
                give(player, axe());
                give(player, chestplate());
                give(player, tidalTrident());
                give(player, echoBoots());
                give(player, item(ABYSS_HEART, 1));
                give(player, item(END_HEART, 1));
                give(player, item(TIDAL_EYE, 1));
                give(player, item(DEEP_ECHO, 1));
                give(player, siegeCharge(2));
                give(player, tidalOffering(1));
                give(player, echoOffering(1));
                for (BossType boss : BossType.values()) give(player, trophy(boss));
            }
        }
        player.sendMessage("§aVitrine Nemeton+ (" + mode + ") entregue.");
    }

    private void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    private ItemStack sword() {
        ItemStack item = tagged(Material.DIAMOND_SWORD, ROOT_BLADE, "§dLâmina do Nemeton",
                "§7Forjada com essência encontrada nas profundezas.",
                "§8Receita: espada de diamante + 4 essências.");
        enchant(item, "sharpness", 4);
        enchant(item, "looting", 2);
        enchant(item, "sweeping_edge", 3);
        enchant(item, "unbreaking", 3);
        return item;
    }

    private ItemStack axe() {
        ItemStack item = tagged(Material.DIAMOND_AXE, WARDEN_AXE, "§5Machado do Guardião",
                "§7Uma arma pesada nascida de um Coração Abissal.",
                "§8Receita: machado de diamante + Wither + essências.");
        enchant(item, "sharpness", 4);
        enchant(item, "efficiency", 4);
        enchant(item, "unbreaking", 3);
        return item;
    }

    private ItemStack chestplate() {
        ItemStack item = tagged(Material.DIAMOND_CHESTPLATE, SENTINEL_CHESTPLATE, "§aPeitoral Sentinela",
                "§7Armadura cerimonial marcada pelo Coração do Fim.",
                "§8Receita: peitoral de diamante + Dragon + essências.");
        applyTrim(item, TrimMaterial.AMETHYST, TrimPattern.WARD);
        enchant(item, "protection", 4);
        enchant(item, "thorns", 2);
        enchant(item, "unbreaking", 3);
        enchant(item, "mending", 1);
        return item;
    }

    private ItemStack item(String id, int amount) {
        return switch (id) {
            case ROOT_ESSENCE -> tagged(Material.AMETHYST_SHARD, id, amount, "§dEssência do Nemeton",
                    "§7Pulsa como uma raiz antiga.", "§8Forja itens autorais; ametista comum não serve.");
            case ABYSS_HEART -> tagged(Material.NETHER_STAR, id, amount, "§5Coração Abissal",
                    "§7Núcleo de evento contra o Wither.", "§8Ingrediente do Machado do Guardião.");
            case END_HEART -> tagged(Material.DRAGON_BREATH, id, amount, "§dCoração do Fim",
                    "§7Núcleo de evento contra o Dragão.", "§8Ingrediente do Peitoral Sentinela.");
            case TIDAL_EYE -> tagged(Material.HEART_OF_THE_SEA, id, amount, "§bOlho das Marés",
                    "§7Núcleo aquático do Elder Guardian.", "§8Ingrediente do Tridente das Marés.");
            case DEEP_ECHO -> tagged(Material.ECHO_SHARD, id, amount, "§3Eco Profundo",
                    "§7Ressonância rara arrancada do Warden.", "§8Ingrediente das Botas do Eco Silencioso.");
            default -> throw new IllegalArgumentException("Item Nemeton+ desconhecido: " + id);
        };
    }

    private ItemStack tagged(Material material, String id, String name, String... lore) {
        return tagged(material, id, 1, name, lore);
    }

    private ItemStack tagged(Material material, String id, int amount, String name, String... lore) {
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name));
        meta.lore(Arrays.stream(lore).map(Component::text).toList());
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, id);
        meta.setCustomModelData(modelId(id));
        if (PACKED_MODELS.contains(id)) {
            meta.setItemModel(new NamespacedKey("nemeton", id));
        }
        meta.setEnchantmentGlintOverride(true);
        boolean epic = id.contains("heart") || id.equals(TIDAL_EYE) || id.equals(DEEP_ECHO) || id.startsWith("trophy_");
        meta.setRarity(epic ? ItemRarity.EPIC : ItemRarity.RARE);
        item.setItemMeta(meta);
        return item;
    }

    private boolean matchesRecipe(String id, ItemStack[] matrix) {
        if (matrix == null || matrix.length < 9) return false;
        return switch (id) {
            case ROOT_BLADE -> isAir(matrix[0]) && isEssence(matrix[1]) && isAir(matrix[2])
                    && isEssence(matrix[3]) && isMaterial(matrix[4], Material.DIAMOND_SWORD) && isEssence(matrix[5])
                    && isAir(matrix[6]) && isEssence(matrix[7]) && isAir(matrix[8]);
            case WARDEN_AXE -> isAir(matrix[0]) && isPlusItem(matrix[1], ABYSS_HEART) && isAir(matrix[2])
                    && isEssence(matrix[3]) && isMaterial(matrix[4], Material.DIAMOND_AXE) && isEssence(matrix[5])
                    && isAir(matrix[6]) && isEssence(matrix[7]) && isAir(matrix[8]);
            case SENTINEL_CHESTPLATE -> isEssence(matrix[0]) && isPlusItem(matrix[1], END_HEART) && isEssence(matrix[2])
                    && isEssence(matrix[3]) && isMaterial(matrix[4], Material.DIAMOND_CHESTPLATE) && isEssence(matrix[5])
                    && isEssence(matrix[6]) && isEssence(matrix[7]) && isEssence(matrix[8]);
            case TIDAL_TRIDENT -> isEssence(matrix[0]) && isPlusItem(matrix[1], TIDAL_EYE) && isEssence(matrix[2])
                    && isMaterial(matrix[3], Material.PRISMARINE_SHARD) && isMaterial(matrix[4], Material.TRIDENT) && isMaterial(matrix[5], Material.PRISMARINE_SHARD)
                    && isAir(matrix[6]) && isEssence(matrix[7]) && isAir(matrix[8]);
            case ECHO_BOOTS -> isEssence(matrix[0]) && isPlusItem(matrix[1], DEEP_ECHO) && isEssence(matrix[2])
                    && isEssence(matrix[3]) && isMaterial(matrix[4], Material.DIAMOND_BOOTS) && isEssence(matrix[5])
                    && isMaterial(matrix[6], Material.SCULK) && isEssence(matrix[7]) && isMaterial(matrix[8], Material.SCULK);
            case SIEGE_CHARGE -> isMaterial(matrix[0], Material.TNT) && isEssence(matrix[1]) && isMaterial(matrix[2], Material.TNT)
                    && isEssence(matrix[3]) && isMaterial(matrix[4], Material.ENDER_EYE) && isEssence(matrix[5])
                    && isMaterial(matrix[6], Material.TNT) && isEssence(matrix[7]) && isMaterial(matrix[8], Material.TNT);
            case TIDAL_OFFERING -> isMaterial(matrix[0], Material.PRISMARINE_SHARD) && isEssence(matrix[1]) && isMaterial(matrix[2], Material.PRISMARINE_SHARD)
                    && isEssence(matrix[3]) && isMaterial(matrix[4], Material.HEART_OF_THE_SEA) && isEssence(matrix[5])
                    && isMaterial(matrix[6], Material.PRISMARINE_SHARD) && isEssence(matrix[7]) && isMaterial(matrix[8], Material.PRISMARINE_SHARD);
            case ECHO_OFFERING -> isMaterial(matrix[0], Material.SCULK) && isEssence(matrix[1]) && isMaterial(matrix[2], Material.SCULK)
                    && isEssence(matrix[3]) && isMaterial(matrix[4], Material.ECHO_SHARD) && isEssence(matrix[5])
                    && isMaterial(matrix[6], Material.SCULK) && isEssence(matrix[7]) && isMaterial(matrix[8], Material.SCULK);
            default -> true;
        };
    }

    private boolean isEssence(ItemStack item) { return isPlusItem(item, ROOT_ESSENCE); }
    private boolean isPlusItem(ItemStack item, String expected) { return expected.equals(plusId(item)); }
    private boolean isMaterial(ItemStack item, Material material) { return item != null && item.getType() == material; }
    private boolean isAir(ItemStack item) { return item == null || item.getType() == Material.AIR; }

    private int repairInventory(Player player) {
        int fixed = 0;
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            ItemStack repaired = repaired(item);
            if (repaired == null) continue;
            inventory.setItem(slot, repaired);
            fixed++;
        }
        return fixed;
    }

    private ItemStack repaired(ItemStack original) {
        String id = plusId(original);
        if (id == null) return null;
        ItemStack replacement = switch (id) {
            case ROOT_ESSENCE, ABYSS_HEART, END_HEART, TIDAL_EYE, DEEP_ECHO -> item(id, original.getAmount());
            case ROOT_BLADE -> sword();
            case WARDEN_AXE -> axe();
            case SENTINEL_CHESTPLATE -> chestplate();
            case TIDAL_TRIDENT -> tidalTrident();
            case ECHO_BOOTS -> echoBoots();
            case SIEGE_CHARGE -> siegeCharge(original.getAmount());
            case TIDAL_OFFERING -> tidalOffering(original.getAmount());
            case ECHO_OFFERING -> echoOffering(original.getAmount());
            default -> BossType.fromTrophyId(id).map(this::trophy).orElse(null);
        };
        if (replacement == null || similarPlus(original, replacement)) return null;
        copyDamage(original, replacement);
        original.getEnchantments().forEach((ench, level) -> {
            if (replacement.getEnchantmentLevel(ench) < level) {
                replacement.addUnsafeEnchantment(ench, level);
            }
        });
        replacement.setAmount(Math.max(1, Math.min(original.getAmount(), replacement.getMaxStackSize())));
        return replacement;
    }

    private boolean similarPlus(ItemStack left, ItemStack right) {
        if (left == null || right == null || left.getType() != right.getType()) return false;
        ItemStack normalizedLeft = left.clone();
        ItemStack normalizedRight = right.clone();
        clearDamage(normalizedLeft);
        clearDamage(normalizedRight);
        return normalizedLeft.isSimilar(normalizedRight);
    }

    private void copyDamage(ItemStack original, ItemStack replacement) {
        if (original.getItemMeta() instanceof Damageable oldMeta && replacement.getItemMeta() instanceof Damageable newMeta) {
            newMeta.setDamage(oldMeta.getDamage());
            replacement.setItemMeta((ItemMeta) newMeta);
        }
    }

    private void clearDamage(ItemStack item) {
        if (item.getItemMeta() instanceof Damageable meta) {
            meta.setDamage(0);
            item.setItemMeta((ItemMeta) meta);
        }
    }

    public String plusId(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        String tagged = meta.getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        if (tagged != null) return tagged;
        if (meta.hasCustomModelData()) {
            return switch (meta.getCustomModelData()) {
                case 7101 -> ROOT_ESSENCE;
                case 7102 -> ROOT_BLADE;
                case 7103 -> WARDEN_AXE;
                case 7104 -> SENTINEL_CHESTPLATE;
                case 7105 -> ABYSS_HEART;
                case 7106 -> END_HEART;
                case 7107 -> SIEGE_CHARGE;
                case 7108 -> TIDAL_EYE;
                case 7109 -> DEEP_ECHO;
                case 7111 -> TIDAL_TRIDENT;
                case 7112 -> ECHO_BOOTS;
                case 7113 -> TIDAL_OFFERING;
                case 7114 -> ECHO_OFFERING;
                case 7121 -> BossType.WITHER.trophyItemId();
                case 7122 -> BossType.ENDER_DRAGON.trophyItemId();
                case 7123 -> BossType.ELDER_GUARDIAN.trophyItemId();
                case 7124 -> BossType.WARDEN.trophyItemId();
                default -> null;
            };
        }
        if (meta.displayName() == null) return null;
        String name = PlainTextComponentSerializer.plainText().serialize(meta.displayName()).toLowerCase(Locale.ROOT);
        if (name.contains("essência do nemeton") || name.contains("essencia do nemeton")) return ROOT_ESSENCE;
        if (name.contains("lâmina do nemeton") || name.contains("lamina do nemeton")) return ROOT_BLADE;
        if (name.contains("machado do guardião") || name.contains("machado do guardiao")) return WARDEN_AXE;
        if (name.contains("peitoral sentinela")) return SENTINEL_CHESTPLATE;
        if (name.contains("coração abissal") || name.contains("coracao abissal")) return ABYSS_HEART;
        if (name.contains("coração do fim") || name.contains("coracao do fim")) return END_HEART;
        if (name.contains("carga de cerco")) return SIEGE_CHARGE;
        if (name.contains("olho das marés") || name.contains("olho das mares")) return TIDAL_EYE;
        if (name.contains("eco profundo")) return DEEP_ECHO;
        if (name.contains("tridente das marés") || name.contains("tridente das mares")) return TIDAL_TRIDENT;
        if (name.contains("botas do eco silencioso")) return ECHO_BOOTS;
        if (name.contains("oferenda das marés") || name.contains("oferenda das mares")) return TIDAL_OFFERING;
        if (name.contains("oferenda do eco")) return ECHO_OFFERING;
        return null;
    }

    private int modelId(String id) {
        return switch (id) {
            case ROOT_ESSENCE -> 7101;
            case ROOT_BLADE -> 7102;
            case WARDEN_AXE -> 7103;
            case SENTINEL_CHESTPLATE -> 7104;
            case ABYSS_HEART -> 7105;
            case END_HEART -> 7106;
            case SIEGE_CHARGE -> 7107;
            case TIDAL_EYE -> 7108;
            case DEEP_ECHO -> 7109;
            case TIDAL_TRIDENT -> 7111;
            case ECHO_BOOTS -> 7112;
            case TIDAL_OFFERING -> 7113;
            case ECHO_OFFERING -> 7114;
            default -> BossType.fromTrophyId(id).map(BossType::trophyModelId).orElse(7199);
        };
    }

    private String liveMapUrl() {
        java.io.File file = new java.io.File(plugin.getDataFolder(), "map-url.txt");
        String base = "";
        if (file.isFile()) {
            try { base = java.nio.file.Files.readString(file.toPath()).trim(); }
            catch (java.io.IOException ignored) { }
        }
        if (base.isBlank()) base = plugin.getConfig().getString("map.public-url", "").trim();
        if (base.isBlank()) return "";
        if (base.contains("world=") || base.contains("uuid=")) return base;
        String sep = base.contains("?") ? "&" : "?";
        long cx = Math.round(plugin.getConfig().getDouble("nemeton.center-x", 1340.5));
        long cz = Math.round(plugin.getConfig().getDouble("nemeton.center-z", 1460.5));
        return base + sep + "world=minecraft_overworld&zoom=3&x=" + cx + "&z=" + cz;
    }

    private ItemStack uiItem(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name));
        if (lore.length > 0) meta.lore(Arrays.stream(lore).map(Component::text).toList());
        stack.setItemMeta(meta);
        return stack;
    }

    private String stripColors(String text) {
        return text.replaceAll("§[0-9a-fk-or]", "");
    }

    private void applyTrim(ItemStack item, TrimMaterial material, TrimPattern pattern) {
        if (item.getItemMeta() instanceof ArmorMeta meta) {
            meta.setTrim(new ArmorTrim(material, pattern));
            meta.setEnchantmentGlintOverride(true);
            item.setItemMeta(meta);
        }
    }

    @SuppressWarnings("deprecation")
    private void enchant(ItemStack item, String key, int level) {
        Enchantment enchantment = Enchantment.getByKey(NamespacedKey.minecraft(key));
        if (enchantment == null) return;
        item.addUnsafeEnchantment(enchantment, level);
    }

    private record RecipeVisual(String title, ItemStack result, ItemStack[] matrix, String bedrockGrid, String... notes) {}
    private record CatalogHolder(Map<Integer, String> entries) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
    private record RecipeHolder(String itemId) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
}
