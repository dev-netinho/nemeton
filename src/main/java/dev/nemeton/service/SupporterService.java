package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.BedrockForms;
import dev.nemeton.integration.DiscordBridge;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class SupporterService implements Listener, TabExecutor {
    public static final String TITLE_MAIN = "Apoiador • Painel";
    public static final String TITLE_INFO = "Apoiador • 0% Pay-to-Win";
    public static final String TITLE_NICK_COLOR = "Apoiador • Cor do Nick";
    public static final String TITLE_TITLE = "Apoiador • Título";
    public static final String TITLE_PARTICLES = "Apoiador • Partículas";
    public static final String TITLE_JOIN_EFFECT = "Apoiador • Entrada";
    public static final String TITLE_CLAN_COLOR = "Apoiador • Cor do Clã";
    public static final String TITLE_BORDER_COLOR = "Apoiador • Cor da Borda";

    private static final ZoneId ZONE = ZoneId.of("America/Belem");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZONE);
    private static final int MURAL_DX = 9;
    private static final int MURAL_DZ = 26;

    private final JavaPlugin plugin;
    private final Settings settings;
    private final ServerState state;
    private final NemetonRepository repository;
    private final ClaimService claims;
    private final TeleportService teleports;
    private final CrownService crown;
    private final NemetonPlusService plus;
    private final DiscordBridge discord;
    private final NamespacedKey muralKey;
    private final NamespacedKey backpackTokenKey;
    private final NamespacedKey wandKey;

    private final Set<UUID> flyEnabled = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Instant> fallProtectedUntil = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastTerritoryByPlayer = new ConcurrentHashMap<>();
    private volatile boolean luckPermsGroupInitialized;

    public SupporterService(JavaPlugin plugin, Settings settings, ServerState state, NemetonRepository repository,
                            ClaimService claims, TeleportService teleports, CrownService crown,
                            NemetonPlusService plus, DiscordBridge discord) {
        this.plugin = plugin;
        this.settings = settings;
        this.state = state;
        this.repository = repository;
        this.claims = claims;
        this.teleports = teleports;
        this.crown = crown;
        this.plus = plus;
        this.discord = discord;
        this.muralKey = new NamespacedKey(plugin, "supporter_mural");
        this.backpackTokenKey = new NamespacedKey(plugin, "backpack_token");
        this.wandKey = new NamespacedKey(plugin, "claim_wand_mode");
    }

    public NamespacedKey muralKey() { return muralKey; }

    public SupporterCosmetics.BorderColor borderColorFor(UUID playerId) {
        return activeSupporter(playerId)
                .map(s -> SupporterCosmetics.BorderColor.resolve(s.borderColor()))
                .orElse(SupporterCosmetics.BorderColor.DEFAULT);
    }

    public Optional<Supporter> activeSupporter(UUID playerId) {
        if (!settings.supporter().enabled()) return Optional.empty();
        return state.activeSupporter(playerId, Instant.now());
    }

    public Supporter grant(UUID playerId, String playerName, SupporterTier tier,
                           PaymentProvider provider, String externalPaymentId) {
        Instant now = Instant.now();
        Supporter existing = state.supporter(playerId).orElse(null);
        String discordId = discord.linkedDiscordId(playerId).orElse(existing == null ? null : existing.discordId());
        Supporter granted = SupporterRules.computeGrant(existing, playerId, playerName, discordId, tier,
                provider, externalPaymentId, settings.supporter().monthlyDays(), now);
        repository.saveSupporter(granted);
        state.putSupporter(granted);
        syncLuckPerms(granted, true);
        discord.syncSupporterRole(playerId, granted.discordId(), true, true);
        Player online = Bukkit.getPlayer(playerId);
        if (online != null && online.isOnline()) {
            runOnMainThread(() -> {
                if (!online.isOnline()) return;
                refreshVisual(online);
                state.clanOf(playerId).ifPresent(this::refreshClanVisuals);
                online.playSound(online.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.15f);
                online.sendMessage("§8§m                                                ");
                online.sendMessage("§a§l✨ OBRIGADO POR APOIAR O NEMETON!");
                online.sendMessage("§7Passe ativado: §e" + granted.tier().displayName()
                        + (granted.expiresAt() == null ? " §a(sem expiração)" : " §7até §f" + DATE_FORMAT.format(granted.expiresAt())));
                online.sendMessage("§7Use §f/apoiador §7para configurar cor, título, partículas, §f/fly§7, §f/hat §7e bancadas.");
                online.sendMessage("§8§m                                                ");
            });
        }
        runOnMainThread(this::spawnMural);
        return granted;
    }

    public boolean revoke(UUID playerId) {
        Optional<Supporter> existingOpt = state.supporter(playerId);
        if (existingOpt.isEmpty()) return false;
        Instant now = Instant.now();
        Supporter revoked = existingOpt.get().withStatus(SupporterStatus.REVOKED, now);
        repository.saveSupporter(revoked);
        state.putSupporter(revoked);
        syncLuckPerms(revoked, false);
        discord.syncSupporterRole(playerId, revoked.discordId(), false, true);
        Player online = Bukkit.getPlayer(playerId);
        if (online != null && online.isOnline()) {
            runOnMainThread(() -> {
                if (flyEnabled.remove(playerId)) {
                    disableSupporterFlight(online, "§eSeu passe de Apoiador foi revogado; voo desativado com segurança.", true);
                }
                refreshVisual(online);
                state.clanOf(playerId).ifPresent(this::refreshClanVisuals);
                online.sendMessage("§eSeu status de Apoiador foi removido pela administração.");
            });
        } else {
            flyEnabled.remove(playerId);
            state.clanOf(playerId).ifPresent(this::refreshClanVisuals);
        }
        runOnMainThread(this::spawnMural);
        return true;
    }

    public void syncKnownPlayersOnStartup() {
        try {
            Instant now = Instant.now();
            for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
                if (offline.getName() != null && !offline.getName().isBlank()) {
                    long seenMs = offline.getLastSeen();
                    Instant seenAt = seenMs > 0L ? Instant.ofEpochMilli(seenMs) : now;
                    repository.upsertKnownPlayer(offline.getUniqueId(), offline.getName(), seenAt);
                }
            }
            for (Supporter supporter : state.supporters()) {
                repository.upsertKnownPlayer(supporter.playerId(), supporter.playerName(), supporter.updatedAt());
            }
        } catch (Exception error) {
            plugin.getLogger().warning("Falha ao sincronizar known_players no boot: " + error.getMessage());
        }
    }

    public void pollApprovedOrders() {
        if (!settings.supporter().enabled()) return;
        List<NemetonRepository.ApprovedSupporterOrder> approved;
        try {
            approved = repository.findApprovedSupporterOrders(20);
        } catch (Exception error) {
            plugin.getLogger().warning("Falha ao consultar pedidos aprovados do Mercado Pago: " + error.getMessage());
            return;
        }
        if (approved.isEmpty()) return;

        for (NemetonRepository.ApprovedSupporterOrder order : approved) {
            try {
                String externalId = (order.mpPaymentId() != null && !order.mpPaymentId().isBlank())
                        ? "mp:" + order.mpPaymentId().trim()
                        : "order:" + order.orderId();
                if (repository.findSupporterByExternalPaymentId(externalId).isEmpty()) {
                    grant(order.playerId(), order.playerName(), order.tier(), PaymentProvider.MERCADOPAGO, externalId);
                }
                repository.markSupporterOrderFulfilled(order.orderId(), Instant.now());
                plugin.getLogger().info("Pedido Mercado Pago " + order.orderId()
                        + " entregue para " + order.playerName() + " (" + order.tier().name() + ").");
            } catch (Exception error) {
                plugin.getLogger().warning("Falha ao entregar pedido " + order.orderId() + ": " + error.getMessage());
            }
        }
    }

    public void tickExpirations() {
        Instant now = Instant.now();
        List<Supporter> expired = state.supporters().stream()
                .filter(s -> s.isExpiredAt(now))
                .toList();
        if (expired.isEmpty()) return;
        for (Supporter current : expired) {
            Supporter updated = current.withStatus(SupporterStatus.EXPIRED, now);
            repository.saveSupporter(updated);
            state.putSupporter(updated);
            syncLuckPerms(updated, false);
            discord.syncSupporterRole(updated.playerId(), updated.discordId(), false, true);
            Player online = Bukkit.getPlayer(updated.playerId());
            if (online != null && online.isOnline()) {
                runOnMainThread(() -> {
                    if (flyEnabled.remove(updated.playerId())) {
                        disableSupporterFlight(online, "§eSeu passe mensal de Apoiador expirou; voo desativado com segurança.", true);
                    }
                    refreshVisual(online);
                    state.clanOf(updated.playerId()).ifPresent(this::refreshClanVisuals);
                    online.sendMessage("§eSeu passe mensal de Apoiador expirou. Obrigado por apoiar o Nemeton! Use §f/apoiador §epara saber mais.");
                });
            } else {
                flyEnabled.remove(updated.playerId());
                state.clanOf(updated.playerId()).ifPresent(this::refreshClanVisuals);
            }
        }
        runOnMainThread(this::spawnMural);
    }

    public void syncDiscordRoles() {
        Instant now = Instant.now();
        for (Supporter supporter : state.supporters()) {
            boolean active = supporter.isActiveAt(now);
            Optional<String> linked = discord.linkedDiscordId(supporter.playerId());
            if (linked.isPresent() && !linked.get().equals(supporter.discordId())) {
                Supporter updated = supporter.withIdentity(supporter.playerName(), linked.get(), now);
                repository.saveSupporter(updated);
                state.putSupporter(updated);
                supporter = updated;
            }
            discord.syncSupporterRole(supporter.playerId(), supporter.discordId(), active, false);
        }
    }

    public void tickFlightGuard() {
        Instant now = Instant.now();
        for (UUID playerId : List.copyOf(flyEnabled)) {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                flyEnabled.remove(playerId);
                continue;
            }
            if (isCreativeOrSpectator(player)) continue;
            if (!isFlightCurrentlyAllowed(player, now)) {
                flyEnabled.remove(playerId);
                disableSupporterFlight(player, flightDeniedReason(player, now), true);
            }
        }
    }

    public void tickParticles() {
        if (!settings.supporter().enabled()) return;
        Instant now = Instant.now();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Optional<Supporter> opt = state.activeSupporter(player.getUniqueId(), now);
            if (opt.isEmpty()) continue;
            SupporterCosmetics.ParticleStyle style = SupporterCosmetics.ParticleStyle.resolve(opt.get().particleStyle());
            if (style == SupporterCosmetics.ParticleStyle.NONE) continue;
            boolean inCombat = teleports.isInCombat(player.getUniqueId());
            boolean inSiegeOrRaid = isSiegeOrRaidAt(player.getLocation());
            boolean hidden = player.getGameMode() == GameMode.SPECTATOR
                    || player.isInvisible()
                    || player.hasPotionEffect(PotionEffectType.INVISIBILITY);
            if (!SupporterRules.canShowParticles(true, inCombat, inSiegeOrRaid, hidden)) continue;
            spawnSubtleParticle(player, style);
        }
    }

    public void onCombatTagged(Player player) {
        if (player == null || isCreativeOrSpectator(player)) return;
        if (flyEnabled.remove(player.getUniqueId()) || player.isFlying() || player.getAllowFlight()) {
            disableSupporterFlight(player, "§c✈ Voo desativado ao entrar em combate (anti-queda ativo).", true);
        }
    }

    public String clanTagColorCode(Clan clan) {
        if (clan == null || !settings.supporter().enabled()) return "§b";
        Instant now = Instant.now();
        Optional<SupporterCosmetics.ClanTagColor> ownerColor = activeClanColorOf(clan.owner(), now);
        if (ownerColor.isPresent()) return ownerColor.get().legacyCode();
        return clan.members().entrySet().stream()
                .filter(entry -> entry.getValue() == ClanRole.OFFICER)
                .map(Map.Entry::getKey)
                .sorted()
                .map(id -> activeClanColorOf(id, now))
                .flatMap(Optional::stream)
                .findFirst()
                .map(SupporterCosmetics.ClanTagColor::legacyCode)
                .orElse("§b");
    }

    public SupporterCosmetics.ClanTagColor resolveClanTagColor(Clan clan) {
        if (clan == null || !settings.supporter().enabled()) return SupporterCosmetics.ClanTagColor.NONE;
        return resolveClanColor(clan);
    }

    public void openClanColorSelector(Player player) {
        Optional<Supporter> active = activeSupporter(player.getUniqueId());
        if (active.isEmpty()) {
            openNonSupporterInfo(player);
            return;
        }
        if (BedrockForms.isBedrock(player)) {
            openBedrockClanColor(player, active.get());
            return;
        }
        openClanColorPicker(player, active.get());
    }

    public void applyClanTagColor(Player player, SupporterCosmetics.ClanTagColor color) {
        Supporter supporter = requireActiveSupporter(player);
        Supporter updated = supporter.withClanTagColor(color.name(), Instant.now());
        repository.saveSupporter(updated);
        state.putSupporter(updated);
        state.clanOf(player.getUniqueId()).ifPresent(this::refreshClanVisuals);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
        player.sendMessage("§aCor cosmética da tag do Clã atualizada para " + color.legacyCode() + color.displayName() + "§a.");
    }

    public void refreshClanVisuals(Clan clan) {
        if (clan == null) return;
        refreshMembersVisuals(clan.members().keySet());
    }

    public void refreshMembersVisuals(Collection<UUID> playerIds) {
        if (playerIds == null || playerIds.isEmpty()) return;
        List<UUID> snapshot = List.copyOf(playerIds);
        runOnMainThread(() -> {
            for (UUID id : snapshot) {
                Player online = Bukkit.getPlayer(id);
                if (online != null && online.isOnline()) {
                    refreshVisual(online);
                }
            }
        });
    }

    public void refreshVisual(Player player) {
        if (player == null || !player.isOnline()) return;
        boolean champion = crown.isReigningChampion(player.getUniqueId());
        Supporter supporter = activeSupporter(player.getUniqueId()).orElse(null);
        Clan clan = state.clanOf(player.getUniqueId()).orElse(null);

        ClanVisual clanVisual = clan == null ? null : buildClanVisual(clan);
        Component styled = buildDisplayComponent(player.getName(), supporter, champion, clanVisual);
        if (styled == null) {
            player.playerListName(null);
            player.displayName(null);
            return;
        }
        player.playerListName(styled);
        player.displayName(styled);
    }

    public static Component buildDisplayComponent(String playerName, Supporter supporter, boolean champion, ClanVisual clanVisual) {
        if (supporter == null && !champion && clanVisual == null) {
            return null;
        }
        TextComponent.Builder builder = Component.text();
        if (clanVisual != null) {
            Component tagComponent = Component.text("[", NamedTextColor.DARK_GRAY)
                    .append(Component.text(clanVisual.tag(), TextColor.color(clanVisual.colorRgb())))
                    .append(Component.text("]", NamedTextColor.DARK_GRAY))
                    .hoverEvent(HoverEvent.showText(clanVisual.hoverText()))
                    .clickEvent(ClickEvent.runCommand(clanVisual.clickCommand()));
            builder.append(tagComponent).append(Component.text(" "));
        }
        if (champion) {
            builder.append(Component.text("👑 ", NamedTextColor.GOLD));
        } else if (supporter != null) {
            builder.append(Component.text("✨ ", TextColor.color(0xF5B349)));
        }
        if (supporter != null) {
            SupporterCosmetics.NickColor color = SupporterCosmetics.NickColor.resolve(supporter.nickColor());
            SupporterCosmetics.TitlePreset title = SupporterCosmetics.TitlePreset.resolve(supporter.titleText());
            builder.append(color.format(playerName));
            if (title != SupporterCosmetics.TitlePreset.NONE) {
                builder.append(Component.text(" [", NamedTextColor.DARK_GRAY))
                        .append(Component.text(title.badge(), TextColor.color(0xF5B349)))
                        .append(Component.text("]", NamedTextColor.DARK_GRAY));
            }
        } else if (champion) {
            builder.append(Component.text(playerName, NamedTextColor.YELLOW));
        } else {
            builder.append(Component.text(playerName, NamedTextColor.WHITE));
        }
        if (champion) {
            builder.append(Component.text(" [Campeão]", NamedTextColor.GOLD));
        }
        return builder.build();
    }

    public static Component buildClanHover(String name, String tag, int colorRgb, String leaderName,
                                           int onlineMembers, int totalMembers,
                                           long claimedBlocks, long maxBlocks,
                                           List<String> allyTags, List<String> enemyTags,
                                           int cofferDiamonds) {
        TextComponent.Builder hover = Component.text()
                .append(Component.text(name + " ", TextColor.color(colorRgb), TextDecoration.BOLD))
                .append(Component.text("[" + tag + "]", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("Líder: ", NamedTextColor.GRAY))
                .append(Component.text(leaderName, NamedTextColor.YELLOW))
                .append(Component.newline())
                .append(Component.text("Membros: ", NamedTextColor.GRAY))
                .append(Component.text(onlineMembers + "/" + totalMembers + " online", NamedTextColor.WHITE))
                .append(Component.newline())
                .append(Component.text("Área: ", NamedTextColor.GRAY))
                .append(Component.text(claimedBlocks + "/" + maxBlocks + " blocos²", NamedTextColor.AQUA))
                .append(Component.newline())
                .append(Component.text("Aliados: ", NamedTextColor.GRAY))
                .append(Component.text(allyTags.isEmpty() ? "nenhum" : String.join(", ", allyTags),
                        allyTags.isEmpty() ? NamedTextColor.DARK_GRAY : NamedTextColor.GREEN))
                .append(Component.newline())
                .append(Component.text("Inimigos: ", NamedTextColor.GRAY))
                .append(Component.text(enemyTags.isEmpty() ? "nenhum" : String.join(", ", enemyTags),
                        enemyTags.isEmpty() ? NamedTextColor.DARK_GRAY : NamedTextColor.RED))
                .append(Component.newline())
                .append(Component.text("Cofre: ", NamedTextColor.GRAY))
                .append(Component.text(cofferDiamonds + "♦", NamedTextColor.AQUA))
                .append(Component.newline())
                .append(Component.text("Clique para ver /clan info " + tag, NamedTextColor.DARK_GRAY));
        return hover.build();
    }

    private ClanVisual buildClanVisual(Clan clan) {
        SupporterCosmetics.ClanTagColor tagColor = resolveClanTagColor(clan);
        String leaderName = Optional.ofNullable(Bukkit.getOfflinePlayer(clan.owner()).getName())
                .filter(n -> !n.isBlank())
                .orElse(clan.owner().toString().substring(0, 8));
        int onlineCount = (int) clan.members().keySet().stream()
                .map(Bukkit::getPlayer)
                .filter(p -> p != null && p.isOnline())
                .count();
        List<String> allyTags = state.activeAllyIds(clan.id()).stream()
                .map(state::clan)
                .flatMap(Optional::stream)
                .map(Clan::tag)
                .sorted()
                .toList();
        List<String> enemyTags = state.enemyIds(clan.id()).stream()
                .map(state::clan)
                .flatMap(Optional::stream)
                .map(Clan::tag)
                .sorted()
                .toList();
        Component hover = buildClanHover(
                clan.name(), clan.tag(), tagColor.rgb(), leaderName,
                onlineCount, clan.members().size(),
                clan.claimedBlocks(), claims.clanMaxBlocks(clan),
                allyTags, enemyTags, clan.cofferDiamonds());
        return new ClanVisual(clan.tag(), tagColor.rgb(), hover, "/clan info " + clan.tag());
    }

    public record ClanVisual(String tag, int colorRgb, Component hoverText, String clickCommand) {}

    public void spawnMural() {
        World world = Bukkit.getWorld(settings.hub().world());
        if (world == null) return;
        int cx = (int) Math.floor(settings.hub().centerX());
        int cz = (int) Math.floor(settings.hub().centerZ());
        int baseY = (int) Math.floor(settings.hub().y()) - 1;

        Location anchor = new Location(world, cx + MURAL_DX + 0.5, baseY + 3.8, cz + MURAL_DZ + 0.5);
        world.getChunkAt(anchor).load();
        world.getNearbyEntities(anchor, 12, 12, 12).stream()
                .filter(e -> e.getPersistentDataContainer().has(muralKey, PersistentDataType.STRING))
                .forEach(Entity::remove);

        List<Supporter> active = state.activeSupporters(Instant.now());
        List<Supporter> lifetime = active.stream().filter(s -> s.tier() == SupporterTier.LIFETIME).toList();
        List<Supporter> monthly = active.stream().filter(s -> s.tier() == SupporterTier.MONTHLY).toList();

        TextComponent.Builder text = Component.text()
                .append(Component.text("✨ MURAL DE APOIADORES ✨\n", TextColor.color(0xF5B349)))
                .append(Component.text("0% Pay-to-Win · Mantêm o Nemeton vivo\n", TextColor.color(0x4ADE80)));

        if (active.isEmpty()) {
            text.append(Component.text("\nNenhum Apoiador listado ainda.\n", NamedTextColor.GRAY))
                    .append(Component.text("Use /apoiador para conhecer os cosméticos!", NamedTextColor.YELLOW));
        } else {
            int max = settings.supporter().muralMaxEntries();
            int shown = 0;
            if (!lifetime.isEmpty()) {
                text.append(Component.text("\n★ Vitalícios\n", TextColor.color(0xF5B349)));
                for (Supporter supporter : lifetime) {
                    if (shown >= max) break;
                    SupporterCosmetics.NickColor color = SupporterCosmetics.NickColor.resolve(supporter.nickColor());
                    text.append(Component.text("• ", NamedTextColor.DARK_GRAY))
                            .append(color.format(supporter.playerName()))
                            .append(Component.newline());
                    shown++;
                }
            }
            if (!monthly.isEmpty() && shown < max) {
                text.append(Component.text("\n✦ Mensais (30d)\n", TextColor.color(0x38BDF8)));
                for (Supporter supporter : monthly) {
                    if (shown >= max) break;
                    SupporterCosmetics.NickColor color = SupporterCosmetics.NickColor.resolve(supporter.nickColor());
                    text.append(Component.text("• ", NamedTextColor.DARK_GRAY))
                            .append(color.format(supporter.playerName()))
                            .append(Component.newline());
                    shown++;
                }
            }
            if (active.size() > shown) {
                text.append(Component.text("+" + (active.size() - shown) + " apoiador(es)\n", NamedTextColor.GRAY));
            }
            text.append(Component.text("\nUse /apoiador para ver os benefícios", NamedTextColor.GRAY));
        }

        world.spawn(anchor, TextDisplay.class, display -> {
            display.getPersistentDataContainer().set(muralKey, PersistentDataType.STRING, "board");
            display.text(text.build());
            display.setBillboard(Display.Billboard.CENTER);
            display.setShadowed(true);
            display.setSeeThrough(false);
            display.setLineWidth(250);
            display.setViewRange(3.5f);
            display.setBackgroundColor(Color.fromARGB(165, 11, 18, 15));
            display.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0), new AxisAngle4f(),
                    new Vector3f(1.35f, 1.35f, 1.35f), new AxisAngle4f()));
            display.setPersistent(true);
        });
    }

    public boolean handleAdminCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§eUse /nemetonadmin apoiador dar <jogador> <30d|vitalicio> | revogar <jogador> | listar | mural");
            return true;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "dar" -> {
                if (args.length < 4) {
                    sender.sendMessage("§eUse /nemetonadmin apoiador dar <jogador> <30d|vitalicio>");
                    return true;
                }
                SupporterTier tier = SupporterTier.parse(args[3]).orElse(null);
                if (tier == null) {
                    sender.sendMessage("§cPlano inválido. Use 30d ou vitalicio.");
                    return true;
                }
                OfflinePlayer target = resolvePlayer(args[2]);
                String name = target.getName() != null && !target.getName().isBlank() ? target.getName() : args[2];
                Supporter granted = grant(target.getUniqueId(), name, tier, PaymentProvider.MANUAL, null);
                String validity = granted.expiresAt() == null ? "Vitalício" : "até " + DATE_FORMAT.format(granted.expiresAt());
                sender.sendMessage("§aApoiador concedido para §f" + granted.playerName() + " §a(" + granted.tier().displayName() + ", " + validity + ").");
                return true;
            }
            case "revogar" -> {
                if (args.length < 3) {
                    sender.sendMessage("§eUse /nemetonadmin apoiador revogar <jogador>");
                    return true;
                }
                OfflinePlayer target = resolvePlayer(args[2]);
                if (revoke(target.getUniqueId())) {
                    sender.sendMessage("§eStatus de Apoiador revogado para §f" + args[2] + "§e.");
                } else {
                    sender.sendMessage("§cNenhum registro de Apoiador encontrado para §f" + args[2] + "§c.");
                }
                return true;
            }
            case "listar" -> {
                List<Supporter> active = state.activeSupporters(Instant.now());
                if (active.isEmpty()) {
                    sender.sendMessage("§7Nenhum Apoiador ativo no momento.");
                    return true;
                }
                sender.sendMessage("§6✨ Apoiadores Ativos (" + active.size() + "):");
                for (Supporter supporter : active) {
                    String valid = supporter.expiresAt() == null
                            ? "Vitalício"
                            : "expira " + DATE_FORMAT.format(supporter.expiresAt());
                    sender.sendMessage("§7• §a" + supporter.playerName() + " §8(" + supporter.tier().displayName()
                            + " · " + valid + " · " + supporter.paymentProvider().name() + ")");
                }
                return true;
            }
            case "mural" -> {
                spawnMural();
                sender.sendMessage("§aMural de Apoiadores atualizado na praça Sul-Leste da Clareira.");
                return true;
            }
            default -> {
                sender.sendMessage("§eUse /nemetonadmin apoiador dar <jogador> <30d|vitalicio> | revogar <jogador> | listar | mural");
                return true;
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Comando disponível apenas em jogo. No console use /nemetonadmin apoiador listar.");
            return true;
        }
        try {
            switch (command.getName().toLowerCase(Locale.ROOT)) {
                case "apoiador" -> handleSupporterCommand(player, args);
                case "fly" -> toggleFly(player);
                case "hat" -> equipHat(player);
                case "craft" -> openPortableWorkbench(player, PortableBench.CRAFT);
                case "loom" -> openPortableWorkbench(player, PortableBench.LOOM);
                case "stonecutter" -> openPortableWorkbench(player, PortableBench.STONECUTTER);
                default -> { return false; }
            }
        } catch (IllegalArgumentException exception) {
            player.sendMessage("§c" + exception.getMessage());
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!command.getName().equalsIgnoreCase("apoiador")) return List.of();
        if (args.length == 1) {
            return List.of("mensagem", "fly").stream()
                    .filter(opt -> opt.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("mensagem")) {
            return List.of("limpar");
        }
        return List.of();
    }

    private void handleSupporterCommand(Player player, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("fly")) {
            toggleFly(player);
            return;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("mensagem")) {
            Supporter supporter = requireActiveSupporter(player);
            if (args.length < 2) {
                player.sendMessage("§eUse §f/apoiador mensagem <texto até 64 chars> §eou §f/apoiador mensagem limpar§e.");
                return;
            }
            String raw = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            String sanitized = raw.equalsIgnoreCase("limpar") ? null : SupporterRules.sanitizeTerritoryGreeting(raw);
            Supporter updated = supporter.withTerritoryGreeting(sanitized, Instant.now());
            repository.saveSupporter(updated);
            state.putSupporter(updated);
            if (sanitized == null) {
                player.sendMessage("§eMensagem personalizada de território removida.");
            } else {
                player.sendMessage("§aMensagem de território salva: §f" + sanitized);
            }
            return;
        }
        openSupporterPanel(player);
    }

    public void openSupporterPanel(Player player) {
        Optional<Supporter> active = activeSupporter(player.getUniqueId());
        if (active.isEmpty()) {
            openNonSupporterInfo(player);
            return;
        }
        if (BedrockForms.isBedrock(player)) {
            openBedrockSupporterMenu(player, active.get());
            return;
        }
        openJavaSupporterMenu(player, active.get());
    }

    private void toggleFly(Player player) {
        requireActiveSupporter(player);
        if (isCreativeOrSpectator(player)) {
            player.sendMessage("§7Você já tem voo livre no modo " + player.getGameMode().name().toLowerCase(Locale.ROOT) + ".");
            return;
        }
        if (flyEnabled.contains(player.getUniqueId())) {
            flyEnabled.remove(player.getUniqueId());
            disableSupporterFlight(player, "§e✈ Voo do Apoiador desativado.", true);
            return;
        }
        Instant now = Instant.now();
        if (!isFlightCurrentlyAllowed(player, now)) {
            throw new IllegalArgumentException(stripColor(flightDeniedReason(player, now)));
        }
        flyEnabled.add(player.getUniqueId());
        player.setAllowFlight(true);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.3f);
        player.sendMessage("§a✈ Voo do Apoiador ativado! §7(Exclusivo na Clareira e no seu próprio Santuário.)");
    }

    private void equipHat(Player player) {
        requireActiveSupporter(player);
        PlayerInventory inv = player.getInventory();
        ItemStack hand = inv.getItemInMainHand();
        if (hand.getType().isAir() || hand.getAmount() <= 0) {
            throw new IllegalArgumentException("Segure o bloco ou item na mão principal para usar /hat.");
        }
        if (SupporterRules.isForbiddenHatMaterial(hand.getType().name()) || isBlockedCustomHat(hand)) {
            throw new IllegalArgumentException("Este item não pode ser equipado com /hat.");
        }
        ItemStack currentHelmet = inv.getHelmet();
        if (currentHelmet != null && currentHelmet.containsEnchantment(Enchantment.BINDING_CURSE)) {
            throw new IllegalArgumentException("Você não pode remover um capacete com Maldição da Ligação.");
        }
        if (hand.getAmount() == 1) {
            inv.setHelmet(hand.clone());
            inv.setItemInMainHand(currentHelmet == null ? null : currentHelmet.clone());
        } else {
            if (currentHelmet != null && !currentHelmet.getType().isAir() && inv.firstEmpty() == -1) {
                throw new IllegalArgumentException("Libere 1 espaço no inventário para guardar seu capacete atual.");
            }
            ItemStack single = hand.clone();
            single.setAmount(1);
            hand.setAmount(hand.getAmount() - 1);
            inv.setHelmet(single);
            if (currentHelmet != null && !currentHelmet.getType().isAir()) {
                inv.addItem(currentHelmet.clone());
            }
        }
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_GENERIC, 0.8f, 1.1f);
        player.sendMessage("§a🎩 Chapéu equipado com segurança!");
    }

    private void openPortableWorkbench(Player player, PortableBench bench) {
        requireActiveSupporter(player);
        boolean inCombat = teleports.isInCombat(player.getUniqueId());
        boolean inSiegeOrRaid = isSiegeOrRaidAt(player.getLocation());
        if (!SupporterRules.canUsePortableWorkbench(true, inCombat, inSiegeOrRaid)) {
            if (inCombat) throw new IllegalArgumentException("Bancadas portáteis ficam bloqueadas em combate.");
            throw new IllegalArgumentException("Bancadas portáteis ficam bloqueadas durante Cerco ou Raid ativo.");
        }
        switch (bench) {
            case CRAFT -> MenuType.CRAFTING.builder().checkReachable(false).build(player).open();
            case LOOM -> MenuType.LOOM.builder().checkReachable(false).build(player).open();
            case STONECUTTER -> MenuType.STONECUTTER.builder().checkReachable(false).build(player).open();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        String playerName = player.getName();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                repository.upsertKnownPlayer(playerId, playerName, Instant.now());
            } catch (Exception ignored) { }
        });
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            Optional<Supporter> existing = state.supporter(player.getUniqueId());
            if (existing.isPresent()) {
                Supporter current = existing.get();
                String linkedDiscord = discord.linkedDiscordId(player.getUniqueId()).orElse(current.discordId());
                if (!player.getName().equals(current.playerName()) || !Objects.equals(linkedDiscord, current.discordId())) {
                    Supporter updated = current.withIdentity(player.getName(), linkedDiscord, Instant.now());
                    repository.saveSupporter(updated);
                    state.putSupporter(updated);
                }
            }
            if (!isCreativeOrSpectator(player) && player.getAllowFlight() && !flyEnabled.contains(player.getUniqueId())) {
                disableSupporterFlight(player, null, true);
            }
            refreshVisual(player);
            state.clanOf(player.getUniqueId()).ifPresent(this::refreshClanVisuals);
            activeSupporter(player.getUniqueId()).ifPresent(supporter -> {
                discord.syncSupporterRole(player.getUniqueId(), supporter.discordId(), true, false);
                playJoinEffect(player, SupporterCosmetics.JoinEffect.resolve(supporter.joinEffect()));
            });
        }, 35L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        lastTerritoryByPlayer.remove(player.getUniqueId());
        if (flyEnabled.remove(player.getUniqueId()) && !isCreativeOrSpectator(player)) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
        state.clanOf(player.getUniqueId()).ifPresent(clan ->
                Bukkit.getScheduler().runTaskLater(plugin, () -> refreshClanVisuals(clan), 2L));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null) return;
        Player player = event.getPlayer();
        Location from = event.getFrom();
        Location to = event.getTo();
        boolean blockChanged = from.getBlockX() != to.getBlockX() || from.getBlockZ() != to.getBlockZ()
                || from.getWorld() != to.getWorld();
        if (!blockChanged) return;

        if (flyEnabled.contains(player.getUniqueId()) && !isCreativeOrSpectator(player)) {
            Instant now = Instant.now();
            if (!isLocationFlightAllowed(player, to, now)) {
                flyEnabled.remove(player.getUniqueId());
                disableSupporterFlight(player, "§e✈ Você saiu da área de voo (Clareira/Santuário). Anti-queda ativado!", true);
            }
        }

        handleTerritoryGreeting(player, to);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null) return;
        Player player = event.getPlayer();
        if (flyEnabled.contains(player.getUniqueId()) && !isCreativeOrSpectator(player)) {
            Instant now = Instant.now();
            if (!isLocationFlightAllowed(player, event.getTo(), now)) {
                flyEnabled.remove(player.getUniqueId());
                disableSupporterFlight(player, "§e✈ Voo desativado após teleporte para fora da área permitida.", true);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCombatDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim) {
            onCombatTagged(victim);
        }
        Player attacker = null;
        if (event.getDamager() instanceof Player direct) attacker = direct;
        else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player shooter) attacker = shooter;
        if (attacker != null) {
            onCombatTagged(attacker);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFallDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (!(event.getEntity() instanceof Player player)) return;
        Instant until = fallProtectedUntil.get(player.getUniqueId());
        if (until != null && until.isAfter(Instant.now())) {
            event.setCancelled(true);
            player.setFallDistance(0f);
            fallProtectedUntil.remove(player.getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof SupporterHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryHolder rawHolder = event.getView().getTopInventory().getHolder();
        if (!(rawHolder instanceof SupporterHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) return;

        switch (holder.view()) {
            case INFO -> {
                if (slot == 26) player.closeInventory();
            }
            case MAIN -> handleMainGuiClick(player, slot, event.getClick());
            case NICK_COLOR -> handleNickColorGuiClick(player, slot);
            case TITLE -> handleTitleGuiClick(player, slot);
            case PARTICLES -> handleParticleGuiClick(player, slot);
            case JOIN_EFFECT -> handleJoinEffectGuiClick(player, slot);
            case CLAN_COLOR -> handleClanColorGuiClick(player, slot);
            case BORDER_COLOR -> handleBorderColorGuiClick(player, slot);
        }
    }

    private void openJavaSupporterMenu(Player player, Supporter supporter) {
        Inventory inv = Bukkit.createInventory(new SupporterHolder(View.MAIN), 45, Component.text(TITLE_MAIN));
        ItemStack frame = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < 45; i++) inv.setItem(i, frame);

        String validity = supporter.expiresAt() == null
                ? "§aVitalício (sem expiração)"
                : "§bMensal · válido até §f" + DATE_FORMAT.format(supporter.expiresAt());
        inv.setItem(4, uiItem(Material.NETHER_STAR, "§6✨ Status de Apoiador",
                "§7Plano: " + validity,
                "§7Compromisso: §a0% Pay-to-Win",
                "§7Discord: §fCargo ✨ Apoiador sincronizado"));

        boolean flyingOn = flyEnabled.contains(player.getUniqueId());
        inv.setItem(10, uiItem(Material.FEATHER, flyingOn ? "§a✈ Voo Seguro: LIGADO" : "§e✈ Voo Seguro: DESLIGADO",
                "§7Exclusivo na Clareira e no próprio Santuário.",
                "§7Desliga automaticamente fora da área",
                "§7com proteção anti-queda.",
                "§eClique para alternar (/fly)"));

        SupporterCosmetics.NickColor nickColor = SupporterCosmetics.NickColor.resolve(supporter.nickColor());
        inv.setItem(11, uiItem(Material.NAME_TAG, "§bCor / Gradiente do Nick",
                "§7Atual: §f" + nickColor.displayName(),
                "§7Aplicado no Tab, chat e LuckPerms.",
                "§eClique para escolher"));

        SupporterCosmetics.TitlePreset title = SupporterCosmetics.TitlePreset.resolve(supporter.titleText());
        inv.setItem(12, uiItem(Material.GOLDEN_HELMET, "§6Título Cosmético",
                "§7Atual: §f" + title.displayName(),
                "§7Títulos pré-aprovados (zero abuso).",
                "§eClique para escolher"));

        SupporterCosmetics.ParticleStyle particle = SupporterCosmetics.ParticleStyle.resolve(supporter.particleStyle());
        inv.setItem(13, uiItem(Material.AMETHYST_SHARD, "§dPartículas Sutis",
                "§7Atual: §f" + particle.displayName(),
                "§7Desligam automaticamente em PvP/Cerco.",
                "§eClique para escolher"));

        SupporterCosmetics.JoinEffect join = SupporterCosmetics.JoinEffect.resolve(supporter.joinEffect());
        inv.setItem(14, uiItem(Material.BELL, "§eEfeito de Entrada",
                "§7Atual: §f" + join.displayName(),
                "§7Som e partículas discretas ao logar.",
                "§eClique para escolher"));

        SupporterCosmetics.ClanTagColor clanColor = SupporterCosmetics.ClanTagColor.resolve(supporter.clanTagColor());
        inv.setItem(15, uiItem(Material.WHITE_BANNER, "§bCor da Tag do Clã",
                "§7Atual: " + clanColor.legacyCode() + clanColor.displayName(),
                "§7Ativa se Líder ou Vice-Líder do Clã.",
                "§eClique para escolher"));

        String greeting = supporter.territoryGreeting();
        inv.setItem(16, uiItem(Material.OAK_SIGN, "§aMensagem de Território",
                "§7Atual: " + (greeting == null ? "§8nenhuma" : "§f" + greeting),
                "§7Exibida em ActionBar no Santuário/Clã.",
                "§eClique esq.: como definir",
                "§cClique dir.: limpar mensagem"));

        inv.setItem(20, uiItem(Material.CRAFTING_TABLE, "§eBancada Portátil (/craft)",
                "§7Bloqueada em combate e Cerco/Raid.",
                "§eClique para abrir"));
        inv.setItem(21, uiItem(Material.LOOM, "§eTear Portátil (/loom)",
                "§7Bloqueado em combate e Cerco/Raid.",
                "§eClique para abrir"));
        inv.setItem(22, uiItem(Material.STONECUTTER, "§eCortador (/stonecutter)",
                "§7Bloqueado em combate e Cerco/Raid.",
                "§eClique para abrir"));
        inv.setItem(23, uiItem(Material.CARVED_PUMPKIN, "§6Chapéu (/hat)",
                "§7Equipa o item da mão na cabeça.",
                "§eClique para equipar"));
        inv.setItem(24, uiItem(Material.ARMOR_STAND, "§dPoses de Suporte",
                "§7Shift + Clique Direito no Armor Stand",
                "§7ou use §f/armorstand §7no Santuário/Clã.",
                "§8Proibido no Hub e terrenos alheios."));

        SupporterCosmetics.BorderColor borderColor = SupporterCosmetics.BorderColor.resolve(supporter.borderColor());
        inv.setItem(25, uiItem(Material.GLOWSTONE_DUST, "§aCor da Borda (Poeira)",
                "§7Atual: " + borderColor.legacyCode() + borderColor.displayName(),
                "§7Poeira leve nas bordas do Santuário/Clã.",
                "§7Alterne com §f/santuario borda §7ou §f/clan borda§7.",
                "§eClique para escolher"));

        inv.setItem(40, uiItem(Material.BARRIER, "§cFechar"));
        player.openInventory(inv);
    }

    private void openNonSupporterInfo(Player player) {
        if (BedrockForms.isBedrock(player)) {
            String body = "O Nemeton é 100% 0% Pay-to-Win e sem moeda virtual.\n"
                    + "O Passe Mensal (30 dias) ou Vitalício ajuda a manter o servidor online com 6 benefícios cosméticos e de conforto seguro:\n\n"
                    + "1. Cargo Discord ✨ Apoiador + cor/gradiente de nick + título cosmético\n"
                    + "2. /fly seguro apenas na Clareira e no próprio Santuário (com anti-queda)\n"
                    + "3. Partículas sutis (desligam em PvP/Cerco), efeito de entrada, /hat e poses de Armor Stand\n"
                    + "4. Nome no Mural de Apoiadores na praça Sul-Leste da Clareira\n"
                    + "5. Bancadas portáteis /craft, /loom e /stonecutter fora de combate (sem /enderchest)\n"
                    + "6. Mensagem personalizada de território e cor da tag do Clã\n\n"
                    + "Nenhum dano extra, vida extra, claim extra ou vantagem em PvP/Cerco.";
            if (BedrockForms.sendSimple(plugin, player, "✨ Apoiador • 0% P2W", body, ignored -> {}, "Entendi")) {
                return;
            }
        }
        Inventory inv = Bukkit.createInventory(new SupporterHolder(View.INFO), 27, Component.text(TITLE_INFO));
        ItemStack pane = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);

        inv.setItem(4, uiItem(Material.EMERALD, "§a§lApoie o Nemeton (0% P2W)",
                "§7Passe Mensal (30d) ou Vitalício sustenta",
                "§7a hospedagem e melhorias do servidor.",
                "§aZero vantagem de combate, claims ou /ec."));
        inv.setItem(10, uiItem(Material.NAME_TAG, "§e1. Identidade Visual",
                "§7Cargo §e✨ Apoiador §7no Discord,",
                "§7nick colorido/gradiente e título."));
        inv.setItem(11, uiItem(Material.FEATHER, "§e2. /fly Seguro",
                "§7Exclusivo na Clareira e próprio",
                "§7Santuário, com proteção anti-queda."));
        inv.setItem(12, uiItem(Material.AMETHYST_SHARD, "§e3. Cosméticos Seguros",
                "§7Partículas (desligam em PvP/Cerco),",
                "§7efeito de entrada, /hat e Armor Stands."));
        inv.setItem(13, uiItem(Material.OAK_HANGING_SIGN, "§e4. Mural da Clareira",
                "§7Seu nome em destaque no Mural",
                "§7da praça Sul-Leste da Clareira."));
        inv.setItem(14, uiItem(Material.CRAFTING_TABLE, "§e5. Bancadas Portáteis",
                "§7/craft, /loom e /stonecutter fora",
                "§7de combate/cerco (sem /enderchest)."));
        inv.setItem(15, uiItem(Material.WHITE_BANNER, "§e6. Flair de Território",
                "§7Mensagem personalizada ao entrar",
                "§7no Santuário/Clã e cor da tag do Clã."));
        inv.setItem(22, uiItem(Material.PAPER, "§6Como Apoiar",
                "§7Planos: §bMensal (30 dias) §7ou §aVitalício§7.",
                "§7Consulte o Discord do Nemeton ou",
                "§7nemeton.olua.me para participar."));
        inv.setItem(26, uiItem(Material.BARRIER, "§cFechar"));
        player.openInventory(inv);
    }

    private void openNickColorPicker(Player player, Supporter supporter) {
        Inventory inv = Bukkit.createInventory(new SupporterHolder(View.NICK_COLOR), 27, Component.text(TITLE_NICK_COLOR));
        fillPickerFrame(inv);
        SupporterCosmetics.NickColor current = SupporterCosmetics.NickColor.resolve(supporter.nickColor());
        Material[] icons = {
                Material.EMERALD, Material.GOLD_INGOT, Material.DIAMOND, Material.AMETHYST_SHARD,
                Material.PINK_DYE, Material.SLIME_BALL, Material.BLAZE_POWDER, Material.PRISMARINE_CRYSTALS
        };
        SupporterCosmetics.NickColor[] values = SupporterCosmetics.NickColor.values();
        for (int i = 0; i < values.length; i++) {
            SupporterCosmetics.NickColor c = values[i];
            boolean selected = c == current;
            ItemStack item = new ItemStack(icons[i % icons.length]);
            ItemMeta meta = item.getItemMeta();
            meta.displayName(c.format(c.displayName()));
            meta.lore(List.of(
                    Component.text("Prévia: ", NamedTextColor.GRAY).append(c.format(player.getName())),
                    Component.text(selected ? "✓ Selecionado" : "Clique para aplicar", selected ? NamedTextColor.GREEN : NamedTextColor.YELLOW)
            ));
            if (selected) meta.setEnchantmentGlintOverride(true);
            item.setItemMeta(meta);
            inv.setItem(10 + i, item);
        }
        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar"));
        player.openInventory(inv);
    }

    private void openTitlePicker(Player player, Supporter supporter) {
        Inventory inv = Bukkit.createInventory(new SupporterHolder(View.TITLE), 27, Component.text(TITLE_TITLE));
        fillPickerFrame(inv);
        SupporterCosmetics.TitlePreset current = SupporterCosmetics.TitlePreset.resolve(supporter.titleText());
        SupporterCosmetics.TitlePreset[] values = SupporterCosmetics.TitlePreset.values();
        for (int i = 0; i < values.length; i++) {
            SupporterCosmetics.TitlePreset preset = values[i];
            boolean selected = preset == current;
            Material mat = preset == SupporterCosmetics.TitlePreset.NONE ? Material.PAPER : Material.NAME_TAG;
            inv.setItem(10 + i, uiItem(mat, (selected ? "§a" : "§e") + preset.displayName(),
                    preset == SupporterCosmetics.TitlePreset.NONE ? "§7Remove o título do nick." : "§7Selo: §6[" + preset.badge() + "]",
                    selected ? "§a✓ Selecionado" : "§eClique para aplicar"));
        }
        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar"));
        player.openInventory(inv);
    }

    private void openParticlePicker(Player player, Supporter supporter) {
        Inventory inv = Bukkit.createInventory(new SupporterHolder(View.PARTICLES), 27, Component.text(TITLE_PARTICLES));
        fillPickerFrame(inv);
        SupporterCosmetics.ParticleStyle current = SupporterCosmetics.ParticleStyle.resolve(supporter.particleStyle());
        Material[] icons = {
                Material.BARRIER, Material.EMERALD, Material.END_ROD, Material.CHERRY_LEAVES,
                Material.SOUL_LANTERN, Material.ENCHANTING_TABLE, Material.NOTE_BLOCK
        };
        SupporterCosmetics.ParticleStyle[] values = SupporterCosmetics.ParticleStyle.values();
        for (int i = 0; i < values.length; i++) {
            SupporterCosmetics.ParticleStyle style = values[i];
            boolean selected = style == current;
            inv.setItem(10 + i, uiItem(icons[i % icons.length], (selected ? "§a" : "§d") + style.displayName(),
                    "§7Desliga automaticamente em PvP e Cerco.",
                    selected ? "§a✓ Selecionado" : "§eClique para aplicar"));
        }
        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar"));
        player.openInventory(inv);
    }

    private void openJoinEffectPicker(Player player, Supporter supporter) {
        Inventory inv = Bukkit.createInventory(new SupporterHolder(View.JOIN_EFFECT), 27, Component.text(TITLE_JOIN_EFFECT));
        fillPickerFrame(inv);
        SupporterCosmetics.JoinEffect current = SupporterCosmetics.JoinEffect.resolve(supporter.joinEffect());
        Material[] icons = {Material.BARRIER, Material.AMETHYST_SHARD, Material.CHERRY_SAPLING, Material.EMERALD, Material.FIREWORK_STAR};
        SupporterCosmetics.JoinEffect[] values = SupporterCosmetics.JoinEffect.values();
        for (int i = 0; i < values.length; i++) {
            SupporterCosmetics.JoinEffect effect = values[i];
            boolean selected = effect == current;
            inv.setItem(11 + i, uiItem(icons[i % icons.length], (selected ? "§a" : "§e") + effect.displayName(),
                    "§7Som e partículas sutis ao entrar no servidor.",
                    selected ? "§a✓ Selecionado" : "§eClique para aplicar"));
        }
        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar"));
        player.openInventory(inv);
    }

    private void openClanColorPicker(Player player, Supporter supporter) {
        Inventory inv = Bukkit.createInventory(new SupporterHolder(View.CLAN_COLOR), 27, Component.text(TITLE_CLAN_COLOR));
        fillPickerFrame(inv);
        SupporterCosmetics.ClanTagColor current = SupporterCosmetics.ClanTagColor.resolve(supporter.clanTagColor());
        Material[] icons = {
                Material.CYAN_DYE, Material.LIME_DYE, Material.ORANGE_DYE,
                Material.MAGENTA_DYE, Material.RED_DYE, Material.WHITE_DYE
        };
        SupporterCosmetics.ClanTagColor[] values = SupporterCosmetics.ClanTagColor.values();
        for (int i = 0; i < values.length; i++) {
            SupporterCosmetics.ClanTagColor color = values[i];
            boolean selected = color == current;
            inv.setItem(10 + i, uiItem(icons[i % icons.length], color.legacyCode() + color.displayName(),
                    "§7Cor aplicada na tag do Clã (se Líder/Vice).",
                    selected ? "§a✓ Selecionado" : "§eClique para aplicar"));
        }
        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar"));
        player.openInventory(inv);
    }

    private void openBorderColorPicker(Player player, Supporter supporter) {
        Inventory inv = Bukkit.createInventory(new SupporterHolder(View.BORDER_COLOR), 27, Component.text(TITLE_BORDER_COLOR));
        fillPickerFrame(inv);
        SupporterCosmetics.BorderColor current = SupporterCosmetics.BorderColor.resolve(supporter.borderColor());
        Material[] icons = {
                Material.GLOWSTONE_DUST, Material.LIME_DYE, Material.ORANGE_DYE,
                Material.LIGHT_BLUE_DYE, Material.PURPLE_DYE, Material.PINK_DYE, Material.WHITE_DYE
        };
        SupporterCosmetics.BorderColor[] values = SupporterCosmetics.BorderColor.values();
        for (int i = 0; i < values.length; i++) {
            SupporterCosmetics.BorderColor color = values[i];
            boolean selected = color == current;
            inv.setItem(10 + i, uiItem(icons[i % icons.length], color.legacyCode() + color.displayName(),
                    "§7Poeira fina que delimita seu Santuário/Clã.",
                    selected ? "§a✓ Selecionado" : "§eClique para aplicar"));
        }
        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar"));
        player.openInventory(inv);
    }

    private void handleMainGuiClick(Player player, int slot, ClickType click) {
        Optional<Supporter> opt = activeSupporter(player.getUniqueId());
        if (opt.isEmpty()) {
            player.closeInventory();
            player.sendMessage("§cSeu status de Apoiador não está ativo.");
            return;
        }
        Supporter supporter = opt.get();
        switch (slot) {
            case 10 -> {
                player.closeInventory();
                runSafely(player, () -> toggleFly(player));
            }
            case 11 -> openNickColorPicker(player, supporter);
            case 12 -> openTitlePicker(player, supporter);
            case 13 -> openParticlePicker(player, supporter);
            case 14 -> openJoinEffectPicker(player, supporter);
            case 15 -> openClanColorPicker(player, supporter);
            case 16 -> {
                player.closeInventory();
                if (click.isRightClick()) {
                    Supporter updated = supporter.withTerritoryGreeting(null, Instant.now());
                    repository.saveSupporter(updated);
                    state.putSupporter(updated);
                    player.sendMessage("§eMensagem personalizada de território removida.");
                } else {
                    player.sendMessage("§aDigite §f/apoiador mensagem <sua frase até 64 chars> §apara definir sua mensagem de entrada no Santuário/Clã (ou §f/apoiador mensagem limpar§a).");
                }
            }
            case 20 -> {
                player.closeInventory();
                runSafely(player, () -> openPortableWorkbench(player, PortableBench.CRAFT));
            }
            case 21 -> {
                player.closeInventory();
                runSafely(player, () -> openPortableWorkbench(player, PortableBench.LOOM));
            }
            case 22 -> {
                player.closeInventory();
                runSafely(player, () -> openPortableWorkbench(player, PortableBench.STONECUTTER));
            }
            case 23 -> {
                player.closeInventory();
                runSafely(player, () -> equipHat(player));
            }
            case 24 -> {
                player.closeInventory();
                player.sendMessage("§dPoses de Armor Stand: §7use §fShift + Clique Direito §7em um Suporte de Armaduras (ou §f/armorstand§7) dentro do seu Santuário ou Clã.");
            }
            case 25 -> openBorderColorPicker(player, supporter);
            case 40 -> player.closeInventory();
            default -> { }
        }
    }

    private void handleNickColorGuiClick(Player player, int slot) {
        Optional<Supporter> opt = activeSupporter(player.getUniqueId());
        if (opt.isEmpty()) { player.closeInventory(); return; }
        if (slot == 22) { openJavaSupporterMenu(player, opt.get()); return; }
        int index = slot - 10;
        SupporterCosmetics.NickColor[] values = SupporterCosmetics.NickColor.values();
        if (index < 0 || index >= values.length) return;
        Supporter updated = opt.get().withNickColor(values[index].name(), Instant.now());
        repository.saveSupporter(updated);
        state.putSupporter(updated);
        syncLuckPerms(updated, true);
        refreshVisual(player);
        spawnMural();
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
        player.sendMessage("§aCor do nick atualizada para §f" + values[index].displayName() + "§a.");
        openJavaSupporterMenu(player, updated);
    }

    private void handleTitleGuiClick(Player player, int slot) {
        Optional<Supporter> opt = activeSupporter(player.getUniqueId());
        if (opt.isEmpty()) { player.closeInventory(); return; }
        if (slot == 22) { openJavaSupporterMenu(player, opt.get()); return; }
        int index = slot - 10;
        SupporterCosmetics.TitlePreset[] values = SupporterCosmetics.TitlePreset.values();
        if (index < 0 || index >= values.length) return;
        Supporter updated = opt.get().withTitleText(values[index].name(), Instant.now());
        repository.saveSupporter(updated);
        state.putSupporter(updated);
        syncLuckPerms(updated, true);
        refreshVisual(player);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
        player.sendMessage("§aTítulo atualizado para §f" + values[index].displayName() + "§a.");
        openJavaSupporterMenu(player, updated);
    }

    private void handleParticleGuiClick(Player player, int slot) {
        Optional<Supporter> opt = activeSupporter(player.getUniqueId());
        if (opt.isEmpty()) { player.closeInventory(); return; }
        if (slot == 22) { openJavaSupporterMenu(player, opt.get()); return; }
        int index = slot - 10;
        SupporterCosmetics.ParticleStyle[] values = SupporterCosmetics.ParticleStyle.values();
        if (index < 0 || index >= values.length) return;
        Supporter updated = opt.get().withParticleStyle(values[index].name(), Instant.now());
        repository.saveSupporter(updated);
        state.putSupporter(updated);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
        player.sendMessage("§aPartículas atualizadas para §f" + values[index].displayName() + "§a.");
        openJavaSupporterMenu(player, updated);
    }

    private void handleJoinEffectGuiClick(Player player, int slot) {
        Optional<Supporter> opt = activeSupporter(player.getUniqueId());
        if (opt.isEmpty()) { player.closeInventory(); return; }
        if (slot == 22) { openJavaSupporterMenu(player, opt.get()); return; }
        int index = slot - 11;
        SupporterCosmetics.JoinEffect[] values = SupporterCosmetics.JoinEffect.values();
        if (index < 0 || index >= values.length) return;
        Supporter updated = opt.get().withJoinEffect(values[index].name(), Instant.now());
        repository.saveSupporter(updated);
        state.putSupporter(updated);
        playJoinEffect(player, values[index]);
        player.sendMessage("§aEfeito de entrada atualizado para §f" + values[index].displayName() + "§a.");
        openJavaSupporterMenu(player, updated);
    }

    private void handleClanColorGuiClick(Player player, int slot) {
        Optional<Supporter> opt = activeSupporter(player.getUniqueId());
        if (opt.isEmpty()) { player.closeInventory(); return; }
        if (slot == 22) { openJavaSupporterMenu(player, opt.get()); return; }
        int index = slot - 10;
        SupporterCosmetics.ClanTagColor[] values = SupporterCosmetics.ClanTagColor.values();
        if (index < 0 || index >= values.length) return;
        Supporter updated = opt.get().withClanTagColor(values[index].name(), Instant.now());
        repository.saveSupporter(updated);
        state.putSupporter(updated);
        state.clanOf(player.getUniqueId()).ifPresent(this::refreshClanVisuals);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
        player.sendMessage("§aCor cosmética da tag do Clã atualizada para " + values[index].legacyCode() + values[index].displayName() + "§a.");
        openJavaSupporterMenu(player, updated);
    }

    private void handleBorderColorGuiClick(Player player, int slot) {
        Optional<Supporter> opt = activeSupporter(player.getUniqueId());
        if (opt.isEmpty()) { player.closeInventory(); return; }
        if (slot == 22) { openJavaSupporterMenu(player, opt.get()); return; }
        int index = slot - 10;
        SupporterCosmetics.BorderColor[] values = SupporterCosmetics.BorderColor.values();
        if (index < 0 || index >= values.length) return;
        Supporter updated = opt.get().withBorderColor(values[index].name(), Instant.now());
        repository.saveSupporter(updated);
        state.putSupporter(updated);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
        player.sendMessage("§aCor da poeira de borda atualizada para " + values[index].legacyCode() + values[index].displayName() + "§a.");
        openJavaSupporterMenu(player, updated);
    }

    private void openBedrockSupporterMenu(Player player, Supporter supporter) {
        String validity = supporter.expiresAt() == null
                ? "Vitalício"
                : "Mensal até " + DATE_FORMAT.format(supporter.expiresAt());
        String content = "Plano: " + validity + "\n"
                + "Voo (/fly): " + (flyEnabled.contains(player.getUniqueId()) ? "LIGADO" : "DESLIGADO") + "\n"
                + "Cor do nick: " + SupporterCosmetics.NickColor.resolve(supporter.nickColor()).displayName() + "\n"
                + "Título: " + SupporterCosmetics.TitlePreset.resolve(supporter.titleText()).displayName() + "\n"
                + "Partículas: " + SupporterCosmetics.ParticleStyle.resolve(supporter.particleStyle()).displayName() + "\n"
                + "Entrada: " + SupporterCosmetics.JoinEffect.resolve(supporter.joinEffect()).displayName() + "\n"
                + "Borda: " + SupporterCosmetics.BorderColor.resolve(supporter.borderColor()).displayName() + "\n"
                + "Mensagem: " + (supporter.territoryGreeting() == null ? "nenhuma" : supporter.territoryGreeting());

        BedrockForms.sendSimple(plugin, player, "✨ Painel do Apoiador", content, index -> {
            switch (index) {
                case 0 -> runSafely(player, () -> toggleFly(player));
                case 1 -> openBedrockNickColor(player, supporter);
                case 2 -> openBedrockTitle(player, supporter);
                case 3 -> openBedrockParticle(player, supporter);
                case 4 -> openBedrockJoinEffect(player, supporter);
                case 5 -> openBedrockClanColor(player, supporter);
                case 6 -> openBedrockBorderColor(player, supporter);
                case 7 -> openBedrockGreetingForm(player, supporter);
                case 8 -> runSafely(player, () -> openPortableWorkbench(player, PortableBench.CRAFT));
                case 9 -> runSafely(player, () -> openPortableWorkbench(player, PortableBench.LOOM));
                case 10 -> runSafely(player, () -> openPortableWorkbench(player, PortableBench.STONECUTTER));
                case 11 -> runSafely(player, () -> equipHat(player));
                default -> { }
            }
        }, "✈ Alternar /fly", "Cor / Gradiente do Nick", "Título Cosmético", "Partículas Sutis",
                "Efeito de Entrada", "Cor da Tag do Clã", "Cor da Borda (Poeira)", "Mensagem de Território",
                "Abrir /craft", "Abrir /loom", "Abrir /stonecutter", "Equipar /hat", "Fechar");
    }

    private void openBedrockNickColor(Player player, Supporter supporter) {
        SupporterCosmetics.NickColor[] values = SupporterCosmetics.NickColor.values();
        String[] buttons = Arrays.stream(values).map(SupporterCosmetics.NickColor::displayName).toArray(String[]::new);
        BedrockForms.sendSimple(plugin, player, "Cor do Nick", "Escolha a cor ou gradiente do seu nick:", index -> {
            if (index < 0 || index >= values.length) return;
            Supporter updated = supporter.withNickColor(values[index].name(), Instant.now());
            repository.saveSupporter(updated);
            state.putSupporter(updated);
            syncLuckPerms(updated, true);
            refreshVisual(player);
            spawnMural();
            player.sendMessage("§aCor do nick atualizada para §f" + values[index].displayName() + "§a.");
        }, buttons);
    }

    private void openBedrockTitle(Player player, Supporter supporter) {
        SupporterCosmetics.TitlePreset[] values = SupporterCosmetics.TitlePreset.values();
        String[] buttons = Arrays.stream(values).map(SupporterCosmetics.TitlePreset::displayName).toArray(String[]::new);
        BedrockForms.sendSimple(plugin, player, "Título Cosmético", "Escolha seu título pré-aprovado:", index -> {
            if (index < 0 || index >= values.length) return;
            Supporter updated = supporter.withTitleText(values[index].name(), Instant.now());
            repository.saveSupporter(updated);
            state.putSupporter(updated);
            syncLuckPerms(updated, true);
            refreshVisual(player);
            player.sendMessage("§aTítulo atualizado para §f" + values[index].displayName() + "§a.");
        }, buttons);
    }

    private void openBedrockParticle(Player player, Supporter supporter) {
        SupporterCosmetics.ParticleStyle[] values = SupporterCosmetics.ParticleStyle.values();
        String[] buttons = Arrays.stream(values).map(SupporterCosmetics.ParticleStyle::displayName).toArray(String[]::new);
        BedrockForms.sendSimple(plugin, player, "Partículas Sutis", "Desligam automaticamente em PvP ou Cerco:", index -> {
            if (index < 0 || index >= values.length) return;
            Supporter updated = supporter.withParticleStyle(values[index].name(), Instant.now());
            repository.saveSupporter(updated);
            state.putSupporter(updated);
            player.sendMessage("§aPartículas atualizadas para §f" + values[index].displayName() + "§a.");
        }, buttons);
    }

    private void openBedrockJoinEffect(Player player, Supporter supporter) {
        SupporterCosmetics.JoinEffect[] values = SupporterCosmetics.JoinEffect.values();
        String[] buttons = Arrays.stream(values).map(SupporterCosmetics.JoinEffect::displayName).toArray(String[]::new);
        BedrockForms.sendSimple(plugin, player, "Efeito de Entrada", "Escolha o efeito discreto ao entrar:", index -> {
            if (index < 0 || index >= values.length) return;
            Supporter updated = supporter.withJoinEffect(values[index].name(), Instant.now());
            repository.saveSupporter(updated);
            state.putSupporter(updated);
            playJoinEffect(player, values[index]);
            player.sendMessage("§aEfeito de entrada atualizado para §f" + values[index].displayName() + "§a.");
        }, buttons);
    }

    private void openBedrockClanColor(Player player, Supporter supporter) {
        SupporterCosmetics.ClanTagColor[] values = SupporterCosmetics.ClanTagColor.values();
        String[] buttons = Arrays.stream(values).map(SupporterCosmetics.ClanTagColor::displayName).toArray(String[]::new);
        BedrockForms.sendSimple(plugin, player, "Cor da Tag do Clã", "Aplicada no chat do clã e boas-vindas (Líder/Vice):", index -> {
            if (index < 0 || index >= values.length) return;
            Supporter updated = supporter.withClanTagColor(values[index].name(), Instant.now());
            repository.saveSupporter(updated);
            state.putSupporter(updated);
            state.clanOf(player.getUniqueId()).ifPresent(this::refreshClanVisuals);
            player.sendMessage("§aCor da tag do Clã atualizada para " + values[index].legacyCode() + values[index].displayName() + "§a.");
        }, buttons);
    }

    private void openBedrockBorderColor(Player player, Supporter supporter) {
        SupporterCosmetics.BorderColor[] values = SupporterCosmetics.BorderColor.values();
        String[] buttons = Arrays.stream(values).map(SupporterCosmetics.BorderColor::displayName).toArray(String[]::new);
        BedrockForms.sendSimple(plugin, player, "Cor da Borda (Poeira)", "Escolha a cor da poeira das bordas do seu Santuário/Clã:", index -> {
            if (index < 0 || index >= values.length) return;
            Supporter updated = supporter.withBorderColor(values[index].name(), Instant.now());
            repository.saveSupporter(updated);
            state.putSupporter(updated);
            player.sendMessage("§aCor da poeira de borda atualizada para " + values[index].legacyCode() + values[index].displayName() + "§a.");
        }, buttons);
    }

    private void openBedrockGreetingForm(Player player, Supporter supporter) {
        String current = supporter.territoryGreeting() == null ? "" : supporter.territoryGreeting();
        BedrockForms.sendInput(plugin, player, "Mensagem de Território", values -> runSafely(player, () -> {
            String raw = values.isEmpty() ? "" : values.getFirst();
            String sanitized = SupporterRules.sanitizeTerritoryGreeting(raw);
            Supporter updated = supporter.withTerritoryGreeting(sanitized, Instant.now());
            repository.saveSupporter(updated);
            state.putSupporter(updated);
            player.sendMessage(sanitized == null
                    ? "§eMensagem personalizada de território removida."
                    : "§aMensagem salva: §f" + sanitized);
        }), new BedrockForms.Input("Boas-vindas (máx. 64 chars, vazio limpa)", "Bem-vindo ao nosso refúgio!", current));
    }

    private void handleTerritoryGreeting(Player player, Location toLocation) {
        Optional<UUID> sanctuaryOwner = state.sanctuaryOwnerAt(toLocation);
        if (sanctuaryOwner.isPresent()) {
            UUID owner = sanctuaryOwner.get();
            String key = "S:" + owner;
            if (key.equals(lastTerritoryByPlayer.put(player.getUniqueId(), key))) return;
            if (!state.sanctuaryTrusted(owner, player.getUniqueId())) return;
            activeSupporter(owner).ifPresent(supporter -> {
                if (supporter.territoryGreeting() == null || supporter.territoryGreeting().isBlank()) return;
                player.sendActionBar(Component.text("🌿 " + supporter.playerName() + ": ", TextColor.color(0x4ADE80))
                        .append(Component.text(supporter.territoryGreeting(), NamedTextColor.WHITE)));
            });
            return;
        }
        Optional<Clan> clanOpt = state.clanAt(toLocation);
        if (clanOpt.isPresent()) {
            Clan clan = clanOpt.get();
            String key = "C:" + clan.id();
            if (key.equals(lastTerritoryByPlayer.put(player.getUniqueId(), key))) return;
            findClanGreeting(clan).ifPresent(greeting -> {
                SupporterCosmetics.ClanTagColor color = resolveClanColor(clan);
                player.sendActionBar(Component.text("[" + clan.tag() + "] ", TextColor.color(color.rgb()))
                        .append(Component.text(greeting, NamedTextColor.WHITE)));
            });
            return;
        }
        lastTerritoryByPlayer.remove(player.getUniqueId());
    }

    private Optional<String> findClanGreeting(Clan clan) {
        Instant now = Instant.now();
        Optional<String> leaderGreeting = state.activeSupporter(clan.owner(), now)
                .map(Supporter::territoryGreeting)
                .filter(g -> g != null && !g.isBlank());
        if (leaderGreeting.isPresent()) return leaderGreeting;
        return clan.members().entrySet().stream()
                .filter(e -> e.getValue() == ClanRole.OFFICER)
                .map(Map.Entry::getKey)
                .sorted()
                .map(id -> state.activeSupporter(id, now))
                .flatMap(Optional::stream)
                .map(Supporter::territoryGreeting)
                .filter(g -> g != null && !g.isBlank())
                .findFirst();
    }

    private SupporterCosmetics.ClanTagColor resolveClanColor(Clan clan) {
        Instant now = Instant.now();
        Optional<SupporterCosmetics.ClanTagColor> leader = activeClanColorOf(clan.owner(), now);
        if (leader.isPresent()) return leader.get();
        return clan.members().entrySet().stream()
                .filter(e -> e.getValue() == ClanRole.OFFICER)
                .map(Map.Entry::getKey)
                .sorted()
                .map(id -> activeClanColorOf(id, now))
                .flatMap(Optional::stream)
                .findFirst()
                .orElse(SupporterCosmetics.ClanTagColor.NONE);
    }

    private Optional<SupporterCosmetics.ClanTagColor> activeClanColorOf(UUID playerId, Instant now) {
        return state.activeSupporter(playerId, now)
                .map(s -> SupporterCosmetics.ClanTagColor.resolve(s.clanTagColor()))
                .filter(c -> c != SupporterCosmetics.ClanTagColor.NONE);
    }

    private void syncLuckPerms(Supporter supporter, boolean active) {
        runOnMainThread(() -> {
            if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) return;
            String group = settings.supporter().luckPermsGroup();
            if (group == null || group.isBlank()) group = "apoiador";
            CommandSender console = Bukkit.getConsoleSender();
            if (!luckPermsGroupInitialized) {
                luckPermsGroupInitialized = true;
                Bukkit.dispatchCommand(console, "lp creategroup " + group);
                Bukkit.dispatchCommand(console, "lp group " + group + " permission set nemeton.supporter true");
            }
            String uuid = supporter.playerId().toString();
            if (active) {
                SupporterCosmetics.NickColor color = SupporterCosmetics.NickColor.resolve(supporter.nickColor());
                SupporterCosmetics.TitlePreset title = SupporterCosmetics.TitlePreset.resolve(supporter.titleText());
                Bukkit.dispatchCommand(console, "lp user " + uuid + " parent add " + group);
                Bukkit.dispatchCommand(console, "lp user " + uuid + " meta setprefix 80 \"&e✨ " + color.lpColor() + "\"");
                if (title != SupporterCosmetics.TitlePreset.NONE) {
                    Bukkit.dispatchCommand(console, "lp user " + uuid + " meta setsuffix 80 \"" + title.lpSuffix() + "\"");
                } else {
                    Bukkit.dispatchCommand(console, "lp user " + uuid + " meta removesuffix 80");
                }
            } else {
                Bukkit.dispatchCommand(console, "lp user " + uuid + " parent remove " + group);
                Bukkit.dispatchCommand(console, "lp user " + uuid + " meta removeprefix 80");
                Bukkit.dispatchCommand(console, "lp user " + uuid + " meta removesuffix 80");
            }
        });
    }

    private void disableSupporterFlight(Player player, String message, boolean protectFall) {
        boolean airborne = !player.isOnGround() && player.getLocation().clone().subtract(0, 0.35, 0).getBlock().getType().isAir();
        if (!isCreativeOrSpectator(player)) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
        if (protectFall) {
            player.setFallDistance(0f);
            fallProtectedUntil.put(player.getUniqueId(),
                    Instant.now().plusSeconds(settings.supporter().fallProtectionSeconds()));
            if (airborne) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, false, true));
            }
        }
        if (message != null && !message.isBlank()) {
            player.sendMessage(message);
        }
    }

    private boolean isFlightCurrentlyAllowed(Player player, Instant now) {
        return isLocationFlightAllowed(player, player.getLocation(), now);
    }

    private boolean isLocationFlightAllowed(Player player, Location location, Instant now) {
        boolean active = state.activeSupporter(player.getUniqueId(), now).isPresent();
        boolean inHub = claims.isHub(location);
        boolean inOwnSanctuary = state.sanctuaryOwnerAt(location).filter(owner -> owner.equals(player.getUniqueId())).isPresent();
        boolean inCombat = teleports.isInCombat(player.getUniqueId());
        boolean inSiegeOrRaid = isSiegeOrRaidAt(location);
        return SupporterRules.canFly(active, inHub, inOwnSanctuary, inCombat, inSiegeOrRaid);
    }

    private String flightDeniedReason(Player player, Instant now) {
        if (state.activeSupporter(player.getUniqueId(), now).isEmpty()) {
            return "§cRecurso exclusivo de Apoiador (/apoiador).";
        }
        if (teleports.isInCombat(player.getUniqueId())) {
            return "§c✈ Voo bloqueado enquanto você estiver em combate.";
        }
        if (isSiegeOrRaidAt(player.getLocation())) {
            return "§c✈ Voo bloqueado em área de Cerco ou Raid ativo.";
        }
        return "§e✈ O /fly do Apoiador funciona apenas na Clareira (Hub) e no seu próprio Santuário.";
    }

    private boolean isSiegeOrRaidAt(Location location) {
        return state.openSiegeAt(location).isPresent() || state.activeRaidAt(location).isPresent();
    }

    private boolean isCreativeOrSpectator(Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR;
    }

    private boolean isBlockedCustomHat(ItemStack item) {
        if (plus.isSiegeCharge(item)) return true;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(backpackTokenKey, PersistentDataType.STRING)
                || meta.getPersistentDataContainer().has(wandKey, PersistentDataType.STRING);
    }

    private void spawnSubtleParticle(Player player, SupporterCosmetics.ParticleStyle style) {
        Location loc = player.getLocation().add(0, 0.35, 0);
        Particle particle = switch (style) {
            case EMERALD_SPARK -> Particle.HAPPY_VILLAGER;
            case AMETHYST_GLOW -> Particle.END_ROD;
            case CHERRY_PETALS -> Particle.CHERRY_LEAVES;
            case SOUL_EMBER -> Particle.SOUL_FIRE_FLAME;
            case ARCANE_RUNES -> Particle.ENCHANT;
            case GOLDEN_NOTES -> Particle.NOTE;
            case NONE -> null;
        };
        if (particle == null) return;
        player.getWorld().spawnParticle(particle, loc, 2, 0.28, 0.16, 0.28, 0.01);
    }

    private void playJoinEffect(Player player, SupporterCosmetics.JoinEffect effect) {
        if (effect == SupporterCosmetics.JoinEffect.NONE || !player.isOnline()) return;
        if (isSiegeOrRaidAt(player.getLocation()) || player.isInvisible() || player.getGameMode() == GameMode.SPECTATOR) return;
        Location loc = player.getLocation().add(0, 1.0, 0);
        switch (effect) {
            case CHIME -> {
                player.getWorld().playSound(loc, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.65f, 1.2f);
                player.getWorld().spawnParticle(Particle.END_ROD, loc, 8, 0.45, 0.45, 0.45, 0.02);
            }
            case BLOSSOM -> {
                player.getWorld().playSound(loc, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.65f, 1.25f);
                player.getWorld().spawnParticle(Particle.CHERRY_LEAVES, loc, 10, 0.55, 0.45, 0.55, 0.02);
            }
            case AURORA -> {
                player.getWorld().playSound(loc, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.35f);
                player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, loc, 10, 0.5, 0.5, 0.5, 0.02);
            }
            case STARLIGHT -> {
                player.getWorld().playSound(loc, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.55f, 1.25f);
                player.getWorld().spawnParticle(Particle.FIREWORK, loc, 8, 0.4, 0.45, 0.4, 0.03);
            }
            case NONE -> { }
        }
    }

    private Supporter requireActiveSupporter(Player player) {
        return activeSupporter(player.getUniqueId()).orElseThrow(() ->
                new IllegalArgumentException("Recurso cosmético de Apoiador (0% P2W). Use /apoiador para conhecer."));
    }

    private OfflinePlayer resolvePlayer(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online;
        return Bukkit.getOfflinePlayer(name);
    }

    private void fillPickerFrame(Inventory inv) {
        ItemStack pane = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, pane);
    }

    private ItemStack uiItem(Material material, String title, String... loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(title));
        if (loreLines.length > 0) {
            List<Component> lore = new ArrayList<>(loreLines.length);
            for (String line : loreLines) lore.add(Component.text(line));
            meta.lore(lore);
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

    private void runOnMainThread(Runnable task) {
        if (Bukkit.isPrimaryThread()) task.run();
        else Bukkit.getScheduler().runTask(plugin, task);
    }

    private String stripColor(String value) {
        return value == null ? "" : value.replaceAll("§.", "");
    }

    private enum PortableBench { CRAFT, LOOM, STONECUTTER }
    private enum View { MAIN, INFO, NICK_COLOR, TITLE, PARTICLES, JOIN_EFFECT, CLAN_COLOR, BORDER_COLOR }

    private record SupporterHolder(View view) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
}
