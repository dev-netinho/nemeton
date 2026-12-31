package dev.nemeton.service;

import dev.nemeton.command.ChatHelpFormatter;
import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.BedrockForms;
import dev.nemeton.persistence.NemetonRepository;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Instant;
import java.util.*;

public final class MarketService implements Listener, TabExecutor {
    private static final int PAGE_SIZE = 45;
    private static final int BEDROCK_PAGE_SIZE = 8;

    private final JavaPlugin plugin;
    private final Settings settings;
    private final NemetonRepository repository;
    private final NamespacedKey backpackTokenKey;
    private final NamespacedKey wandKey;
    private final Object marketLock = new Object();

    public MarketService(JavaPlugin plugin, Settings settings, NemetonRepository repository) {
        this.plugin = plugin;
        this.settings = settings;
        this.repository = repository;
        this.backpackTokenKey = new NamespacedKey(plugin, "backpack_token");
        this.wandKey = new NamespacedKey(plugin, "claim_wand_mode");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Comando disponível apenas em jogo.");
            return true;
        }
        try {
            if (args.length == 0 || args[0].equalsIgnoreCase("abrir")) {
                openMarket(player);
                return true;
            }
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "vender", "anunciar", "sell" -> sellCommand(player, args);
                case "meus", "minha", "anuncios" -> openMyMarket(player);
                case "coletar", "resgatar", "pagamentos" -> collectDeliveries(player);
                case "ajuda", "help" -> sendHelp(player);
                default -> sendHelp(player);
            }
        } catch (IllegalArgumentException exception) {
            player.sendMessage("§c" + exception.getMessage());
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("abrir", "vender", "meus", "coletar", "ajuda", "help").stream()
                    .filter(opt -> opt.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("vender")) {
            return List.of("8", "16", "32", "64");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("vender")) {
            return List.of("esmeraldas", "diamantes").stream()
                    .filter(opt -> opt.startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            int pending = repository.countUnclaimedMarketDeliveries(player.getUniqueId());
            if (pending > 0) {
                player.sendMessage("§6[Mercado da Mara] §eVocê tem §a" + pending
                        + " §epagamento(s)/item(ns) aguardando coleta! Use §f/mercado coletar§e.");
            }
        }, 60L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof BrowseHolder || holder instanceof ConfirmHolder || holder instanceof MineHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (!(holder instanceof BrowseHolder || holder instanceof ConfirmHolder || holder instanceof MineHolder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int raw = event.getRawSlot();
        if (raw < 0 || raw >= event.getView().getTopInventory().getSize()) return;

        if (holder instanceof BrowseHolder browse) {
            handleBrowseClick(player, browse, raw);
        } else if (holder instanceof ConfirmHolder confirm) {
            handleConfirmClick(player, confirm, raw);
        } else if (holder instanceof MineHolder mine) {
            handleMineClick(player, mine, raw);
        }
    }

    public void openMarket(Player player) {
        if (BedrockForms.isBedrock(player)) {
            openBedrockMain(player);
            return;
        }
        openJavaBrowse(player, 0, null);
    }

    public void openMyMarket(Player player) {
        if (BedrockForms.isBedrock(player)) {
            openBedrockMyListings(player);
            return;
        }
        openJavaMine(player);
    }

    private void openJavaBrowse(Player player, int page, MarketCurrency filter) {
        List<MarketListing> all = repository.activeMarketListings(filter);
        int totalPages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(all.size(), start + PAGE_SIZE);

        Map<Integer, UUID> slotMap = new HashMap<>();
        String filterLabel = filter == null ? "Todos" : filter.plural();
        Inventory inventory = Bukkit.createInventory(
                new BrowseHolder(safePage, filter, slotMap),
                54,
                Component.text("Mercado (" + filterLabel + ") • " + (safePage + 1) + "/" + totalPages));

        if (all.isEmpty()) {
            inventory.setItem(22, uiItem(Material.SUNFLOWER, "§eNenhum anúncio ainda",
                    "§7Seja o primeiro a anunciar na Mara!",
                    "§f/mercado vender <preço> esmeraldas",
                    "§f/mercado vender <preço> diamantes"));
        } else {
            for (int i = start; i < end; i++) {
                MarketListing listing = all.get(i);
                int slot = i - start;
                slotMap.put(slot, listing.id());
                inventory.setItem(slot, renderListingItem(listing, player.getUniqueId()));
            }
        }

        ItemStack bar = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 45; i < 54; i++) inventory.setItem(i, bar);

        if (safePage > 0) inventory.setItem(45, uiItem(Material.ARROW, "§e⬅ Página anterior"));
        inventory.setItem(47, uiItem(Material.HOPPER, "§bFiltro: §f" + filterLabel,
                "§7Clique para alternar entre",
                "§7Todos, Esmeraldas e Diamantes."));
        inventory.setItem(48, uiItem(Material.EMERALD, "§aTroca Presencial (/troca)",
                "§7Clique para abrir o menu de troca",
                "§7direta entre jogadores online."));

        int pending = repository.countUnclaimedMarketDeliveries(player.getUniqueId());
        inventory.setItem(49, uiItem(Material.CHEST, "§6Meus Anúncios & Pagamentos",
                "§7Gerencie seus anúncios ativos.",
                pending > 0 ? "§a" + pending + " entrega(s) pronta(s) para coletar!" : "§8Nenhuma entrega pendente."));
        inventory.setItem(50, uiItem(pending > 0 ? Material.GOLD_INGOT : Material.IRON_INGOT,
                pending > 0 ? "§aColetar Pagamentos (" + pending + ")" : "§7Coletar Pagamentos (0)",
                "§7Resgata Esmeraldas, Diamantes",
                "§7e itens devolvidos offline."));
        inventory.setItem(51, uiItem(Material.BOOK, "§eComo Vender",
                "§7Segure o item na mão e digite:",
                "§f/mercado vender <preço> esmeraldas",
                "§f/mercado vender <preço> diamantes",
                "§8100% moeda física, zero taxa virtual."));
        if (safePage + 1 < totalPages) inventory.setItem(53, uiItem(Material.ARROW, "§ePróxima página ➡"));

        player.openInventory(inventory);
    }

    private void openJavaConfirm(Player player, MarketListing listing, int returnPage, MarketCurrency returnFilter) {
        Inventory inventory = Bukkit.createInventory(
                new ConfirmHolder(listing.id(), returnPage, returnFilter),
                27,
                Component.text("Confirmar Compra • Mercado"));
        ItemStack pane = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < 27; i++) inventory.setItem(i, pane);

        inventory.setItem(13, renderListingItem(listing, player.getUniqueId()));
        inventory.setItem(11, uiItem(Material.LIME_CONCRETE, "§a§lCONFIRMAR COMPRA",
                "§7Pagar: " + listing.currency().colored(listing.price()),
                "§7Vendedor: §f" + listing.sellerName(),
                "§8Retirado do seu inventário físico."));
        inventory.setItem(15, uiItem(Material.RED_CONCRETE, "§cCancelar / Voltar",
                "§7Retorna ao Mercado da Mara."));
        player.openInventory(inventory);
    }

    private void openJavaMine(Player player) {
        List<MarketListing> mine = repository.activeMarketListingsBySeller(player.getUniqueId());
        List<MarketDelivery> deliveries = repository.unclaimedMarketDeliveries(player.getUniqueId());
        Map<Integer, UUID> cancelMap = new HashMap<>();
        Inventory inventory = Bukkit.createInventory(
                new MineHolder(cancelMap),
                54,
                Component.text("Meus Anúncios & Pagamentos"));

        int limit = Math.min(27, mine.size());
        for (int i = 0; i < limit; i++) {
            MarketListing listing = mine.get(i);
            cancelMap.put(i, listing.id());
            ItemStack icon = deserializeItem(listing.itemData(), listing.itemMaterial(), listing.itemAmount());
            ItemMeta meta = icon.getItemMeta();
            List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            lore.add(Component.text("§8§m------------------------"));
            lore.add(Component.text("§7Preço: " + listing.currency().colored(listing.price())));
            lore.add(Component.text("§cClique para cancelar e recuperar o item"));
            meta.lore(lore);
            icon.setItemMeta(meta);
            inventory.setItem(i, icon);
        }

        ItemStack divider = uiItem(Material.BLACK_STAINED_GLASS_PANE, "§8Pagamentos & Devoluções abaixo");
        for (int i = 27; i < 36; i++) inventory.setItem(i, divider);

        int deliveryLimit = Math.min(9, deliveries.size());
        for (int i = 0; i < deliveryLimit; i++) {
            MarketDelivery delivery = deliveries.get(i);
            Material iconMat = delivery.type() == MarketDelivery.Type.PAYMENT
                    ? currencyMaterial(delivery.currency())
                    : Material.CHEST;
            inventory.setItem(36 + i, uiItem(iconMat, "§a" + delivery.summary(),
                    "§7Clique no botão Coletar Tudo abaixo."));
        }

        ItemStack bar = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 45; i < 54; i++) inventory.setItem(i, bar);
        inventory.setItem(45, uiItem(Material.ARROW, "§e⬅ Voltar ao Mercado"));
        inventory.setItem(49, uiItem(deliveries.isEmpty() ? Material.IRON_INGOT : Material.EMERALD_BLOCK,
                "§aColetar Tudo (" + deliveries.size() + ")",
                "§7Transfere todos os pagamentos e itens",
                "§7pendentes para o seu inventário."));
        inventory.setItem(53, uiItem(Material.BARRIER, "§cFechar"));
        player.openInventory(inventory);
    }

    private void handleBrowseClick(Player player, BrowseHolder browse, int raw) {
        if (raw == 45 && browse.page() > 0) {
            openJavaBrowse(player, browse.page() - 1, browse.filter());
            return;
        }
        if (raw == 47) {
            MarketCurrency next = browse.filter() == null ? MarketCurrency.EMERALD
                    : browse.filter() == MarketCurrency.EMERALD ? MarketCurrency.DIAMOND : null;
            openJavaBrowse(player, 0, next);
            return;
        }
        if (raw == 48) {
            player.closeInventory();
            player.performCommand("troca");
            return;
        }
        if (raw == 49) {
            openJavaMine(player);
            return;
        }
        if (raw == 50) {
            collectDeliveries(player);
            openJavaBrowse(player, browse.page(), browse.filter());
            return;
        }
        if (raw == 51) {
            player.closeInventory();
            sendHelp(player);
            return;
        }
        if (raw == 53) {
            openJavaBrowse(player, browse.page() + 1, browse.filter());
            return;
        }
        UUID listingId = browse.slots().get(raw);
        if (listingId == null) return;
        Optional<MarketListing> listingOpt = repository.findMarketListing(listingId);
        if (listingOpt.isEmpty() || listingOpt.get().status() != MarketListing.Status.ACTIVE) {
            player.sendMessage("§eEste anúncio acabou de ser comprado ou removido.");
            openJavaBrowse(player, browse.page(), browse.filter());
            return;
        }
        MarketListing listing = listingOpt.get();
        if (listing.sellerId().equals(player.getUniqueId())) {
            openJavaMine(player);
            return;
        }
        openJavaConfirm(player, listing, browse.page(), browse.filter());
    }

    private void handleConfirmClick(Player player, ConfirmHolder confirm, int raw) {
        if (raw == 15) {
            openJavaBrowse(player, confirm.returnPage(), confirm.returnFilter());
            return;
        }
        if (raw != 11) return;
        try {
            buyListing(player, confirm.listingId());
        } catch (IllegalArgumentException exception) {
            player.sendMessage("§c" + exception.getMessage());
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
        }
        openJavaBrowse(player, confirm.returnPage(), confirm.returnFilter());
    }

    private void handleMineClick(Player player, MineHolder mine, int raw) {
        if (raw == 45) {
            openJavaBrowse(player, 0, null);
            return;
        }
        if (raw == 49) {
            collectDeliveries(player);
            openJavaMine(player);
            return;
        }
        if (raw == 53) {
            player.closeInventory();
            return;
        }
        UUID cancelId = mine.cancelSlots().get(raw);
        if (cancelId == null) return;
        try {
            cancelListing(player, cancelId);
        } catch (IllegalArgumentException exception) {
            player.sendMessage("§c" + exception.getMessage());
        }
        openJavaMine(player);
    }

    private void openBedrockMain(Player player) {
        int activeCount = repository.activeMarketListings(null).size();
        int pendingCount = repository.countUnclaimedMarketDeliveries(player.getUniqueId());
        BedrockForms.sendSimple(plugin, player,
                "Mercado Offline da Mara",
                "Economia 100% física em Esmeraldas e Diamantes.\nSem moeda virtual.\n\n"
                        + "Anúncios ativos: " + activeCount + "\n"
                        + "Pagamentos/itens para coletar: " + pendingCount,
                index -> {
                    switch (index) {
                        case 0 -> openBedrockBrowse(player, 0, null);
                        case 1 -> openBedrockSellForm(player);
                        case 2 -> openBedrockMyListings(player);
                        case 3 -> {
                            collectDeliveries(player);
                            Bukkit.getScheduler().runTaskLater(plugin, () -> openBedrockMain(player), 10L);
                        }
                        case 4 -> player.performCommand("troca");
                        default -> { }
                    }
                },
                "🛒 Ver anúncios (" + activeCount + ")",
                "📤 Anunciar item da mão",
                "📦 Meus anúncios",
                "💰 Coletar pagamentos (" + pendingCount + ")",
                "🤝 Troca presencial (/troca)",
                "Fechar");
    }

    private void openBedrockBrowse(Player player, int page, MarketCurrency filter) {
        List<MarketListing> all = repository.activeMarketListings(filter);
        int totalPages = Math.max(1, (all.size() + BEDROCK_PAGE_SIZE - 1) / BEDROCK_PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * BEDROCK_PAGE_SIZE;
        int end = Math.min(all.size(), start + BEDROCK_PAGE_SIZE);
        List<MarketListing> slice = all.subList(start, end);

        List<String> buttons = new ArrayList<>();
        for (MarketListing listing : slice) {
            buttons.add(listing.itemAmount() + "x " + listing.itemName()
                    + " — " + listing.currency().format(listing.price()) + " (" + listing.sellerName() + ")");
        }
        int filterIdx = buttons.size();
        buttons.add("🧭 Filtro: " + (filter == null ? "Todos" : filter.plural()));
        int prevIdx = -1;
        if (safePage > 0) {
            prevIdx = buttons.size();
            buttons.add("⬅ Página anterior");
        }
        int nextIdx = -1;
        if (safePage + 1 < totalPages) {
            nextIdx = buttons.size();
            buttons.add("➡ Próxima página");
        }
        int backIdx = buttons.size();
        buttons.add("⬅ Voltar");

        final int fPrev = prevIdx;
        final int fNext = nextIdx;
        BedrockForms.sendSimple(plugin, player,
                "Mercado • Pág " + (safePage + 1) + "/" + totalPages,
                slice.isEmpty() ? "Nenhum anúncio disponível neste filtro." : "Toque em um item para comprar com Esmeraldas ou Diamantes do seu inventário.",
                index -> {
                    if (index >= 0 && index < slice.size()) {
                        MarketListing selected = slice.get(index);
                        BedrockForms.sendModal(plugin, player,
                                "Confirmar Compra",
                                "Item: " + selected.itemAmount() + "x " + selected.itemName()
                                        + "\nVendedor: " + selected.sellerName()
                                        + "\nPreço: " + selected.currency().format(selected.price()),
                                "Comprar agora", "Voltar",
                                confirmed -> {
                                    if (confirmed) {
                                        try { buyListing(player, selected.id()); }
                                        catch (IllegalArgumentException ex) { player.sendMessage("§c" + ex.getMessage()); }
                                    }
                                    openBedrockBrowse(player, safePage, filter);
                                });
                    } else if (index == filterIdx) {
                        MarketCurrency nextFilter = filter == null ? MarketCurrency.EMERALD
                                : filter == MarketCurrency.EMERALD ? MarketCurrency.DIAMOND : null;
                        openBedrockBrowse(player, 0, nextFilter);
                    } else if (index == fPrev) {
                        openBedrockBrowse(player, safePage - 1, filter);
                    } else if (index == fNext) {
                        openBedrockBrowse(player, safePage + 1, filter);
                    } else if (index == backIdx) {
                        openBedrockMain(player);
                    }
                },
                buttons.toArray(String[]::new));
    }

    private void openBedrockSellForm(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || hand.getType() == Material.AIR) {
            player.sendMessage("§cSegure o item que deseja vender na mão principal antes de anunciar.");
            return;
        }
        String label = hand.getAmount() + "x " + displayNameOf(hand);
        BedrockForms.sendInput(plugin, player, "Anunciar: " + label,
                values -> {
                    try {
                        int price = Integer.parseInt(values.get(0).trim());
                        MarketCurrency currency = MarketCurrency.parse(values.get(1).trim())
                                .orElseThrow(() -> new IllegalArgumentException("Use 'esmeraldas' ou 'diamantes' como moeda."));
                        String rawQty = values.get(2).trim();
                        int qty = rawQty.isBlank() || rawQty.equalsIgnoreCase("tudo") ? hand.getAmount() : Integer.parseInt(rawQty);
                        createListingFromHand(player, price, currency, qty);
                    } catch (NumberFormatException ex) {
                        player.sendMessage("§cInforme números inteiros válidos para preço e quantidade.");
                    } catch (IllegalArgumentException ex) {
                        player.sendMessage("§c" + ex.getMessage());
                    }
                },
                new BedrockForms.Input("Preço", "16", "16"),
                new BedrockForms.Input("Moeda (esmeraldas ou diamantes)", "esmeraldas", "esmeraldas"),
                new BedrockForms.Input("Quantidade (ou 'tudo')", "tudo", "tudo"));
    }

    private void openBedrockMyListings(Player player) {
        List<MarketListing> mine = repository.activeMarketListingsBySeller(player.getUniqueId());
        List<String> buttons = new ArrayList<>();
        for (MarketListing listing : mine) {
            buttons.add("❌ Cancelar: " + listing.itemAmount() + "x " + listing.itemName()
                    + " (" + listing.currency().format(listing.price()) + ")");
        }
        int collectIdx = buttons.size();
        int pending = repository.countUnclaimedMarketDeliveries(player.getUniqueId());
        buttons.add("💰 Coletar pagamentos (" + pending + ")");
        int backIdx = buttons.size();
        buttons.add("⬅ Voltar");

        BedrockForms.sendSimple(plugin, player,
                "Meus Anúncios",
                mine.isEmpty() ? "Você não possui anúncios ativos." : "Toque em um anúncio para cancelar e receber o item de volta.",
                index -> {
                    if (index >= 0 && index < mine.size()) {
                        MarketListing target = mine.get(index);
                        BedrockForms.sendModal(plugin, player,
                                "Cancelar Anúncio",
                                "Remover " + target.itemAmount() + "x " + target.itemName() + " do mercado?",
                                "Sim, cancelar", "Manter",
                                confirmed -> {
                                    if (confirmed) {
                                        try { cancelListing(player, target.id()); }
                                        catch (IllegalArgumentException ex) { player.sendMessage("§c" + ex.getMessage()); }
                                    }
                                    openBedrockMyListings(player);
                                });
                    } else if (index == collectIdx) {
                        collectDeliveries(player);
                        openBedrockMyListings(player);
                    } else if (index == backIdx) {
                        openBedrockMain(player);
                    }
                },
                buttons.toArray(String[]::new));
    }

    private void sellCommand(Player player, String[] args) {
        if (args.length < 3) {
            throw new IllegalArgumentException("Use /mercado vender <preço> <esmeraldas|diamantes> [quantidade]");
        }
        int price;
        try { price = Integer.parseInt(args[1]); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException("O preço deve ser um número inteiro."); }
        MarketCurrency currency = MarketCurrency.parse(args[2])
                .orElseThrow(() -> new IllegalArgumentException("Moeda inválida. Use 'esmeraldas' ou 'diamantes'."));
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || hand.getType() == Material.AIR) {
            throw new IllegalArgumentException("Segure o item que deseja vender na mão principal.");
        }
        int amount = hand.getAmount();
        if (args.length >= 4) {
            try { amount = Integer.parseInt(args[3]); }
            catch (NumberFormatException ex) { throw new IllegalArgumentException("Quantidade inválida."); }
        }
        createListingFromHand(player, price, currency, amount);
    }

    private void createListingFromHand(Player player, int price, MarketCurrency currency, int requestedAmount) {
        synchronized (marketLock) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand == null || hand.getType() == Material.AIR) {
                throw new IllegalArgumentException("Segure o item que deseja anunciar na mão principal.");
            }
            if (hand.getPersistentDataContainer().has(backpackTokenKey, PersistentDataType.BYTE)
                    || hand.getPersistentDataContainer().has(wandKey, PersistentDataType.STRING)) {
                throw new IllegalArgumentException("Itens vinculados ou temporários não podem ser anunciados no mercado.");
            }
            int activeCount = repository.countActiveMarketListings(player.getUniqueId());
            MarketRules.validateCreateListing(activeCount, settings.market().maxListingsPerPlayer(), price, settings.market().maxPrice());
            if (requestedAmount <= 0 || requestedAmount > hand.getAmount()) {
                throw new IllegalArgumentException("Quantidade deve estar entre 1 e " + hand.getAmount() + ".");
            }

            ItemStack toList = hand.clone();
            toList.setAmount(requestedAmount);
            String encoded = Base64.getEncoder().encodeToString(toList.serializeAsBytes());
            String displayName = displayNameOf(toList);
            MarketListing listing = new MarketListing(
                    UUID.randomUUID(),
                    player.getUniqueId(),
                    player.getName(),
                    encoded,
                    toList.getType().name(),
                    truncate(displayName, 120),
                    requestedAmount,
                    currency,
                    price,
                    MarketListing.Status.ACTIVE,
                    null,
                    null,
                    Instant.now(),
                    null);

            if (requestedAmount == hand.getAmount()) {
                player.getInventory().setItemInMainHand(null);
            } else {
                hand.setAmount(hand.getAmount() - requestedAmount);
            }

            try {
                repository.insertMarketListing(listing);
            } catch (RuntimeException error) {
                player.getInventory().addItem(toList).values()
                        .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
                throw new IllegalArgumentException("Erro ao registrar anúncio; item devolvido.");
            }

            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
            player.sendMessage("§a[Mercado] §fAnunciado: §e" + requestedAmount + "x " + displayName
                    + " §7por " + currency.colored(price) + "§7!");
        }
    }

    private void buyListing(Player buyer, UUID listingId) {
        synchronized (marketLock) {
            MarketListing listing = repository.findMarketListing(listingId)
                    .orElseThrow(() -> new IllegalArgumentException("Anúncio não encontrado."));
            Material currencyMat = currencyMaterial(listing.currency());
            int balance = countMaterial(buyer, currencyMat);
            MarketRules.validatePurchase(listing, buyer.getUniqueId(), balance);

            MarketDelivery sellerPayment = new MarketDelivery(
                    UUID.randomUUID(),
                    listing.sellerId(),
                    MarketDelivery.Type.PAYMENT,
                    listing.currency(),
                    listing.price(),
                    null,
                    truncate("Venda de " + listing.itemAmount() + "x " + listing.itemName()
                            + " para " + buyer.getName() + " (+" + listing.currency().format(listing.price()) + ")", 155),
                    false,
                    Instant.now());

            boolean purchased = repository.purchaseMarketListingAtomically(
                    listing.id(), buyer.getUniqueId(), buyer.getName(), sellerPayment);
            if (!purchased) {
                throw new IllegalArgumentException("Este anúncio acabou de ser comprado ou cancelado.");
            }

            removeMaterial(buyer, currencyMat, listing.price());
            ItemStack item = deserializeItem(listing.itemData(), listing.itemMaterial(), listing.itemAmount());
            Map<Integer, ItemStack> overflow = buyer.getInventory().addItem(item);
            if (!overflow.isEmpty()) {
                for (ItemStack left : overflow.values()) {
                    String encoded = Base64.getEncoder().encodeToString(left.serializeAsBytes());
                    repository.insertMarketDelivery(new MarketDelivery(
                            UUID.randomUUID(),
                            buyer.getUniqueId(),
                            MarketDelivery.Type.ITEM,
                            null,
                            0,
                            encoded,
                            truncate("Compra no Mercado: " + left.getAmount() + "x " + listing.itemName(), 155),
                            false,
                            Instant.now()));
                }
                buyer.sendMessage("§eSeu inventário estava cheio; o item ficou guardado em §f/mercado coletar§e.");
            }

            buyer.playSound(buyer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.3f);
            buyer.sendMessage("§a[Mercado] §fVocê comprou §e" + listing.itemAmount() + "x " + listing.itemName()
                    + " §7por " + listing.currency().colored(listing.price()) + "§7!");

            Player seller = Bukkit.getPlayer(listing.sellerId());
            if (seller != null && seller.isOnline()) {
                seller.playSound(seller.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
                seller.sendMessage("§a[Mercado] §f" + buyer.getName() + " comprou §e"
                        + listing.itemAmount() + "x " + listing.itemName()
                        + " §7por " + listing.currency().colored(listing.price())
                        + "§7! Use §f/mercado coletar§7.");
            }
        }
    }

    private void cancelListing(Player seller, UUID listingId) {
        synchronized (marketLock) {
            MarketListing listing = repository.findMarketListing(listingId)
                    .orElseThrow(() -> new IllegalArgumentException("Anúncio não encontrado."));
            if (!listing.sellerId().equals(seller.getUniqueId())) {
                throw new IllegalArgumentException("Este anúncio não pertence a você.");
            }
            if (listing.status() != MarketListing.Status.ACTIVE) {
                throw new IllegalArgumentException("Este anúncio já não está mais ativo.");
            }

            MarketDelivery returnDelivery = new MarketDelivery(
                    UUID.randomUUID(),
                    seller.getUniqueId(),
                    MarketDelivery.Type.ITEM,
                    null,
                    0,
                    listing.itemData(),
                    truncate("Anúncio cancelado: " + listing.itemAmount() + "x " + listing.itemName(), 155),
                    false,
                    Instant.now());
            boolean cancelled = repository.cancelMarketListingAtomically(listing.id(), seller.getUniqueId(), returnDelivery);
            if (!cancelled) {
                throw new IllegalArgumentException("Não foi possível cancelar; talvez tenha sido vendido agora.");
            }
            seller.sendMessage("§e[Mercado] §7Anúncio cancelado. Resgatando item...");
            collectDeliveries(seller);
        }
    }

    public void collectDeliveries(Player player) {
        synchronized (marketLock) {
            List<MarketDelivery> deliveries = repository.unclaimedMarketDeliveries(player.getUniqueId());
            if (deliveries.isEmpty()) {
                player.sendMessage("§7Você não tem pagamentos ou itens pendentes no Mercado da Mara.");
                return;
            }
            int claimed = 0;
            int skippedForSpace = 0;
            for (MarketDelivery delivery : deliveries) {
                int emptySlots = countEmptyStorageSlots(player);
                if (delivery.type() == MarketDelivery.Type.PAYMENT) {
                    int needed = MarketRules.requiredStacksForCurrency(delivery.currencyAmount());
                    if (emptySlots < needed) {
                        skippedForSpace++;
                        continue;
                    }
                    if (!repository.markMarketDeliveryClaimed(delivery.id())) continue;
                    giveCurrencyStacks(player, currencyMaterial(delivery.currency()), delivery.currencyAmount());
                    claimed++;
                } else {
                    if (emptySlots < 1) {
                        skippedForSpace++;
                        continue;
                    }
                    if (!repository.markMarketDeliveryClaimed(delivery.id())) continue;
                    ItemStack item = deserializeItem(delivery.itemData(), Material.PAPER.name(), 1);
                    player.getInventory().addItem(item).values()
                            .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
                    claimed++;
                }
            }
            if (claimed > 0) {
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.25f);
                player.sendMessage("§a[Mercado] §f" + claimed + " entrega(s) coletada(s) no seu inventário!");
            }
            if (skippedForSpace > 0) {
                player.sendMessage("§eLibere mais espaço no inventário e digite §f/mercado coletar §epara resgatar as "
                        + skippedForSpace + " entrega(s) restante(s).");
            }
        }
    }

    private void sendHelp(Player player) {
        ChatHelpFormatter.send(player,
                "Mercado Offline da Mara (/mercado)",
                "Economia 100% física em Esmeraldas e Diamantes (zero moeda virtual).",
                List.of(
                        ChatHelpFormatter.Entry.of("/mercado", "Abre a loja comunitária (Java GUI / Bedrock Forms)"),
                        ChatHelpFormatter.Entry.of("/mercado vender <preço> <moeda> [qtd]", "Anuncia o item da mão (esmeraldas ou diamantes)", "/mercado vender "),
                        ChatHelpFormatter.Entry.of("/mercado meus", "Gerencia seus anúncios ativos e pagamentos offline"),
                        ChatHelpFormatter.Entry.of("/mercado coletar", "Resgata Esmeraldas, Diamantes e itens devolvidos"),
                        ChatHelpFormatter.Entry.of("/troca <jogador>", "Inicia uma troca presencial segura entre jogadores", "/troca ")
                ),
                "Clique em qualquer comando acima para preenchê-lo no chat.");
    }

    private ItemStack renderListingItem(MarketListing listing, UUID viewer) {
        ItemStack stack = deserializeItem(listing.itemData(), listing.itemMaterial(), listing.itemAmount());
        ItemMeta meta = stack.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(Component.text("§8§m------------------------"));
        lore.add(Component.text("§7Vendedor: §f" + listing.sellerName()));
        lore.add(Component.text("§7Preço: " + listing.currency().colored(listing.price())));
        lore.add(Component.text(listing.sellerId().equals(viewer)
                ? "§eSeu anúncio — clique para gerenciar"
                : "§aClique para comprar"));
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack deserializeItem(String base64, String fallbackMaterial, int fallbackAmount) {
        try {
            byte[] bytes = Base64.getDecoder().decode(base64);
            return ItemStack.deserializeBytes(bytes);
        } catch (Exception ignored) {
            Material mat = Material.matchMaterial(fallbackMaterial);
            return new ItemStack(mat == null ? Material.PAPER : mat, Math.max(1, fallbackAmount));
        }
    }

    private Material currencyMaterial(MarketCurrency currency) {
        return currency == MarketCurrency.DIAMOND ? Material.DIAMOND : Material.EMERALD;
    }

    private int countMaterial(Player player, Material material) {
        int total = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getType() == material) total += item.getAmount();
        }
        return total;
    }

    private void removeMaterial(Player player, Material material, int amount) {
        int remaining = amount;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType() != material) continue;
            int take = Math.min(remaining, item.getAmount());
            item.setAmount(item.getAmount() - take);
            if (item.getAmount() <= 0) contents[i] = null;
            remaining -= take;
        }
        player.getInventory().setStorageContents(contents);
    }

    private void giveCurrencyStacks(Player player, Material material, int totalAmount) {
        int left = totalAmount;
        while (left > 0) {
            int chunk = Math.min(64, left);
            player.getInventory().addItem(new ItemStack(material, chunk)).values()
                    .forEach(overflow -> player.getWorld().dropItemNaturally(player.getLocation(), overflow));
            left -= chunk;
        }
    }

    private int countEmptyStorageSlots(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.getType() == Material.AIR) count++;
        }
        return count;
    }

    private String displayNameOf(ItemStack stack) {
        if (stack.hasItemMeta() && stack.getItemMeta().displayName() != null) {
            String plain = PlainTextComponentSerializer.plainText().serialize(stack.getItemMeta().displayName()).trim();
            if (!plain.isBlank()) return plain;
        }
        return stack.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private ItemStack uiItem(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name));
        if (lore.length > 0) meta.lore(Arrays.stream(lore).map(Component::text).toList());
        stack.setItemMeta(meta);
        return stack;
    }

    private String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private record BrowseHolder(int page, MarketCurrency filter, Map<Integer, UUID> slots) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
    private record ConfirmHolder(UUID listingId, int returnPage, MarketCurrency returnFilter) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
    private record MineHolder(Map<Integer, UUID> cancelSlots) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
}
