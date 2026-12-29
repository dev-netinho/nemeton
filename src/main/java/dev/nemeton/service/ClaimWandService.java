package dev.nemeton.service;

import dev.nemeton.domain.*;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class ClaimWandService implements Listener {
    public enum Mode { SANCTUARY, CLAN }

    private static final int BORDER_VIEW_RADIUS = 44;
    private static final Color PREVIEW_VALID_COLOR = Color.fromRGB(0x22C55E);
    private static final Color PREVIEW_INVALID_COLOR = Color.fromRGB(0xEF4444);
    private static final Color POS1_MARKER_COLOR = Color.fromRGB(0xF5B349);

    private final JavaPlugin plugin;
    private final ServerState state;
    private final ClaimService claims;
    private final ClanService clans;
    private final TeleportService teleports;
    private final SupporterService supporters;
    private final NamespacedKey wandKey;
    private java.util.function.Consumer<Player> sanctuaryClaimedHook;

    private final Map<UUID, SelectionSession> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, Long> clickCooldown = new ConcurrentHashMap<>();
    private final Set<UUID> sanctuaryBorderEnabled = ConcurrentHashMap.newKeySet();
    private final Set<UUID> clanBorderEnabled = ConcurrentHashMap.newKeySet();

    public ClaimWandService(JavaPlugin plugin, ServerState state, ClaimService claims, ClanService clans,
                            TeleportService teleports, SupporterService supporters) {
        this.plugin = plugin;
        this.state = state;
        this.claims = claims;
        this.clans = clans;
        this.teleports = teleports;
        this.supporters = supporters;
        this.wandKey = new NamespacedKey(plugin, "claim_wand_mode");
    }

    public void setSanctuaryClaimedHook(java.util.function.Consumer<Player> hook) {
        this.sanctuaryClaimedHook = hook;
    }

    public boolean isWand(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(wandKey, PersistentDataType.STRING);
    }

    public void giveWand(Player player, Mode mode) {
        if (mode == Mode.CLAN) {
            Clan clan = state.clanOf(player.getUniqueId())
                    .orElseThrow(() -> new IllegalArgumentException("Você não pertence a um clã."));
            clans.requireManager(clan, player.getUniqueId());
            long remaining = Math.max(0L, claims.clanMaxBlocks(clan) - clan.claimedBlocks());
            if (remaining < (long) TerritoryRules.MIN_SIDE_LENGTH * TerritoryRules.MIN_SIDE_LENGTH) {
                throw new IllegalArgumentException("O clã já atingiu o limite de área (" + clan.claimedBlocks()
                        + "/" + claims.clanMaxBlocks(clan) + " blocos²).");
            }
        } else {
            long used = claims.sanctuaryUsedBlocks(player.getUniqueId());
            long max = claims.sanctuaryMaxBlocks();
            long remaining = Math.max(0L, max - used);
            if (remaining < (long) TerritoryRules.MIN_SIDE_LENGTH * TerritoryRules.MIN_SIDE_LENGTH) {
                throw new IllegalArgumentException("Seu santuário já atingiu o limite (" + used + "/" + max + " blocos²).");
            }
        }

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (isWand(mainHand)) {
            removeAllWands(player);
        } else if (!mainHand.getType().isAir()) {
            throw new IllegalArgumentException("Deixe a mão principal vazia para receber a Enxada de Demarcação.");
        } else {
            removeAllWands(player);
        }

        ItemStack wand = createWandItem(mode);
        player.getInventory().setItemInMainHand(wand);
        sessions.put(player.getUniqueId(), new SelectionSession(mode, null, null));

        long used = mode == Mode.SANCTUARY
                ? claims.sanctuaryUsedBlocks(player.getUniqueId())
                : state.clanOf(player.getUniqueId()).map(Clan::claimedBlocks).orElse(0L);
        long max = mode == Mode.SANCTUARY
                ? claims.sanctuaryMaxBlocks()
                : state.clanOf(player.getUniqueId()).map(claims::clanMaxBlocks).orElse(0L);
        String label = mode == Mode.SANCTUARY ? "Santuário" : "Clã";
        String confirmCmd = mode == Mode.SANCTUARY ? "/santuario confirmar" : "/clan confirmar";
        String cancelCmd = mode == Mode.SANCTUARY ? "/santuario cancelar" : "/clan cancelar";

        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.25f);
        player.sendMessage("§8§m                                                ");
        player.sendMessage("§a§l✦ Enxada de Demarcação (" + label + ") entregue!");
        player.sendMessage("§7Orçamento disponível: §e" + Math.max(0L, max - used) + " §7de §f" + max + " blocos² §7(mín. 5×5).");
        player.sendMessage("§e• Clique Esquerdo §7no chão: marca o §f1º canto (Pos1)");
        player.sendMessage("§e• Clique Direito §7no chão: marca o §f2º canto (Pos2)");
        player.sendMessage("§a• Shift + Direito §7(ou §f" + confirmCmd + "§7): confirma e protege");
        player.sendMessage("§c• Shift + Esquerdo §7(ou §f" + cancelCmd + "§7 / dropar): cancela");
        player.sendMessage("§8A enxada é temporária e some ao concluir; bordas em poeira visíveis enquanto segura.");
        player.sendMessage("§8§m                                                ");
    }

    public void confirmSelection(Player player) {
        SelectionSession session = sessions.get(player.getUniqueId());
        if (session == null) {
            throw new IllegalArgumentException("Você não está demarcando nenhuma área. Use /santuario marcar ou /clan claim com a mão vazia.");
        }
        if (session.pos1() == null || session.pos2() == null) {
            throw new IllegalArgumentException("Marque os dois cantos primeiro (Clique Esquerdo = Pos1, Clique Direito = Pos2).");
        }
        if (!session.pos1().world().equals(session.pos2().world())) {
            throw new IllegalArgumentException("Os dois cantos precisam estar no mesmo mundo.");
        }
        TerritoryBox candidate = TerritoryBox.ofCorners(
                UUID.randomUUID(), session.pos1().world(),
                session.pos1().x(), session.pos1().z(),
                session.pos2().x(), session.pos2().z());

        if (session.mode() == Mode.SANCTUARY) {
            TerritoryBox created = claims.claimSanctuaryArea(player.getUniqueId(), candidate);
            clearSessionAndWand(player);
            sanctuaryBorderEnabled.add(player.getUniqueId());
            long used = claims.sanctuaryUsedBlocks(player.getUniqueId());
            long max = claims.sanctuaryMaxBlocks();
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.75f, 1.15f);
            player.sendMessage("§a✦ Santuário demarcado com sucesso: §f" + created.width() + "×" + created.depth()
                    + " (" + created.area() + " blocos²). §7Total: §e" + used + "/" + max + " blocos²§7.");
            player.sendMessage("§7Borda em poeira ativada automaticamente! Use §f/santuario borda §7para ligar/desligar quando quiser.");
            if (sanctuaryClaimedHook != null) sanctuaryClaimedHook.accept(player);
        } else {
            Clan clan = state.clanOf(player.getUniqueId())
                    .orElseThrow(() -> new IllegalArgumentException("Você não pertence a um clã."));
            TerritoryBox created = claims.claimClanArea(clan, player.getUniqueId(), candidate);
            clearSessionAndWand(player);
            clanBorderEnabled.add(player.getUniqueId());
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.75f, 1.15f);
            player.sendMessage("§a✦ Território do clã [" + clan.tag() + "] demarcado: §f" + created.width() + "×" + created.depth()
                    + " (" + created.area() + " blocos²). §7Total: §e" + clan.claimedBlocks() + "/" + claims.clanMaxBlocks(clan) + " blocos²§7.");
            player.sendMessage("§7Borda em poeira ativada automaticamente! Use §f/clan borda §7para ligar/desligar quando quiser.");
        }
    }

    public void cancelSelection(Player player, boolean notify) {
        boolean hadSession = sessions.remove(player.getUniqueId()) != null;
        boolean hadWand = removeAllWands(player);
        if (notify) {
            if (hadSession || hadWand) {
                player.sendMessage("§eDemarcação cancelada e Enxada de Demarcação recolhida.");
            } else {
                player.sendMessage("§7Você não tem nenhuma demarcação em andamento.");
            }
        }
    }

    public boolean toggleBorder(Player player, Mode mode) {
        Set<UUID> target = mode == Mode.SANCTUARY ? sanctuaryBorderEnabled : clanBorderEnabled;
        boolean enabled;
        if (target.contains(player.getUniqueId())) {
            target.remove(player.getUniqueId());
            enabled = false;
        } else {
            target.add(player.getUniqueId());
            enabled = true;
        }
        String label = mode == Mode.SANCTUARY ? "do Santuário" : "do Clã";
        if (enabled) {
            player.sendMessage("§a✦ Borda em poeira " + label + " §aATIVADA §7(visível apenas para você).");
            if (supporters.activeSupporter(player.getUniqueId()).isPresent()) {
                player.sendMessage("§7Personalize a cor da poeira em §f/apoiador§7.");
            }
        } else {
            player.sendMessage("§eBorda em poeira " + label + " §edesativada.");
        }
        return enabled;
    }

    public void tickBorders() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getGameMode() == GameMode.SPECTATOR) continue;
            Location loc = player.getLocation();
            if (loc.getWorld() == null) continue;
            if (teleports.isInCombat(player.getUniqueId())) continue;
            if (state.openSiegeAt(loc).isPresent() || state.activeRaidAt(loc).isPresent()) continue;

            Mode holdingMode = heldWandMode(player);
            boolean showSanctuary = holdingMode == Mode.SANCTUARY || sanctuaryBorderEnabled.contains(player.getUniqueId());
            boolean showClan = holdingMode == Mode.CLAN || clanBorderEnabled.contains(player.getUniqueId());
            SelectionSession session = holdingMode != null ? sessions.get(player.getUniqueId()) : null;
            if (!showSanctuary && !showClan && session == null) continue;

            SupporterCosmetics.BorderColor colorPref = supporters.borderColorFor(player.getUniqueId());
            String worldName = loc.getWorld().getName();

            if (showSanctuary) {
                List<TerritoryBox> areas = new ArrayList<>(state.sanctuaryAreasOf(player.getUniqueId()));
                state.sanctuaryOwnerAt(loc).ifPresent(owner -> {
                    if (!owner.equals(player.getUniqueId()) && state.sanctuaryTrusted(owner, player.getUniqueId())) {
                        areas.addAll(state.sanctuaryAreasOf(owner));
                    }
                });
                if (!areas.isEmpty()) {
                    Color color = Color.fromRGB(colorPref.effectiveRgb(true));
                    renderPerimeter(player, areas, worldName, color, 0.56f);
                }
            }

            if (showClan) {
                state.clanOf(player.getUniqueId()).ifPresent(clan -> {
                    if (!clan.claimAreas().isEmpty()) {
                        Color color = Color.fromRGB(colorPref.effectiveRgb(false));
                        renderPerimeter(player, clan.claimAreas(), worldName, color, 0.56f);
                    }
                });
            }

            if (session != null) {
                renderPreview(player, session, worldName);
            }
        }
    }

    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            removeAllWands(player);
        }
        sessions.clear();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        boolean wandInHand = isWand(event.getItem()) || isWand(player.getInventory().getItemInMainHand());
        if (!wandInHand) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;

        long now = System.currentTimeMillis();
        if (clickCooldown.getOrDefault(player.getUniqueId(), 0L) > now) return;
        clickCooldown.put(player.getUniqueId(), now + 160L);

        Action action = event.getAction();
        Mode wandMode = heldWandMode(player);
        if (wandMode == null) return;
        SelectionSession session = sessions.computeIfAbsent(player.getUniqueId(),
                ignored -> new SelectionSession(wandMode, null, null));

        if (player.isSneaking()) {
            if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
                try {
                    confirmSelection(player);
                } catch (IllegalArgumentException exception) {
                    player.sendMessage("§c" + exception.getMessage());
                }
                return;
            }
            if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
                cancelSelection(player, true);
                return;
            }
        }

        Block clicked = event.getClickedBlock();
        if (clicked == null) return;
        Corner corner = new Corner(clicked.getWorld().getName(), clicked.getX(), clicked.getZ());

        if (action == Action.LEFT_CLICK_BLOCK) {
            SelectionSession updated = new SelectionSession(session.mode(), corner, session.pos2());
            sessions.put(player.getUniqueId(), updated);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.15f);
            reportSelection(player, updated, "Pos1");
        } else if (action == Action.RIGHT_CLICK_BLOCK) {
            SelectionSession updated = new SelectionSession(session.mode(), session.pos1(), corner);
            sessions.put(player.getUniqueId(), updated);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.4f);
            reportSelection(player, updated, "Pos2");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBreak(BlockBreakEvent event) {
        if (isWand(event.getPlayer().getInventory().getItemInMainHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && isWand(player.getInventory().getItemInMainHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent event) {
        if (!isWand(event.getItemDrop().getItemStack())) return;
        event.getItemDrop().remove();
        cancelSelection(event.getPlayer(), true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (isWand(event.getMainHandItem()) || isWand(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        boolean involvesWand = isWand(event.getCurrentItem()) || isWand(event.getCursor());
        if (!involvesWand && event.getHotbarButton() >= 0) {
            involvesWand = isWand(event.getWhoClicked().getInventory().getItem(event.getHotbarButton()));
        }
        if (!involvesWand) return;
        if (event.getView().getTopInventory().getType() != InventoryType.CRAFTING) {
            event.setCancelled(true);
            return;
        }
        if (event.getSlotType() == InventoryType.SlotType.CRAFTING
                || event.getSlotType() == InventoryType.SlotType.ARMOR
                || event.getSlot() == 40) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (isWand(event.getOldCursor()) || isWand(event.getCursor())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(this::isWand);
        cancelSelection(event.getPlayer(), false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cancelSelection(event.getPlayer(), false);
        clickCooldown.remove(event.getPlayer().getUniqueId());
    }

    private void reportSelection(Player player, SelectionSession session, String updatedLabel) {
        Corner active = updatedLabel.equals("Pos1") ? session.pos1() : session.pos2();
        if (session.pos1() == null || session.pos2() == null) {
            player.sendActionBar(Component.text("✦ " + updatedLabel + " marcada em " + active.x() + ", " + active.z()
                    + " · Agora marque o outro canto!", NamedTextColor.GOLD));
            return;
        }
        if (!session.pos1().world().equals(session.pos2().world())) {
            player.sendActionBar(Component.text("⚠ Pos1 e Pos2 estão em mundos diferentes.", NamedTextColor.RED));
            return;
        }
        TerritoryBox candidate = TerritoryBox.ofCorners(
                UUID.randomUUID(), session.pos1().world(),
                session.pos1().x(), session.pos1().z(),
                session.pos2().x(), session.pos2().z());
        String error = validatePreview(player, session.mode(), candidate);
        if (error == null) {
            long usedAfter = candidate.area() + (session.mode() == Mode.SANCTUARY
                    ? claims.sanctuaryUsedBlocks(player.getUniqueId())
                    : state.clanOf(player.getUniqueId()).map(Clan::claimedBlocks).orElse(0L));
            long max = session.mode() == Mode.SANCTUARY
                    ? claims.sanctuaryMaxBlocks()
                    : state.clanOf(player.getUniqueId()).map(claims::clanMaxBlocks).orElse(0L);
            player.sendActionBar(Component.text("✓ Seleção: " + candidate.width() + "×" + candidate.depth()
                    + " (" + candidate.area() + " blocos² · " + usedAfter + "/" + max + ") — Shift + Direito para confirmar!", NamedTextColor.GREEN));
        } else {
            player.sendActionBar(Component.text("✖ " + candidate.width() + "×" + candidate.depth() + " (" + candidate.area() + " blocos²): " + error, NamedTextColor.RED));
        }
    }

    private String validatePreview(Player player, Mode mode, TerritoryBox candidate) {
        try {
            if (mode == Mode.SANCTUARY) {
                claims.validateSanctuarySelection(player.getUniqueId(), candidate);
            } else {
                Clan clan = state.clanOf(player.getUniqueId())
                        .orElseThrow(() -> new IllegalArgumentException("Você não pertence a um clã."));
                claims.validateClanSelection(clan, player.getUniqueId(), candidate);
            }
            return null;
        } catch (IllegalArgumentException exception) {
            return exception.getMessage();
        }
    }

    private void renderPreview(Player player, SelectionSession session, String worldName) {
        if (session.pos1() != null && session.pos2() != null
                && session.pos1().world().equals(worldName)
                && session.pos2().world().equals(worldName)) {
            TerritoryBox candidate = TerritoryBox.ofCorners(
                    UUID.randomUUID(), worldName,
                    session.pos1().x(), session.pos1().z(),
                    session.pos2().x(), session.pos2().z());
            boolean valid = validatePreview(player, session.mode(), candidate) == null;
            renderPerimeter(player, List.of(candidate), worldName,
                    valid ? PREVIEW_VALID_COLOR : PREVIEW_INVALID_COLOR, 0.68f);
            return;
        }
        Corner single = session.pos1() != null ? session.pos1() : session.pos2();
        if (single != null && single.world().equals(worldName)) {
            double baseY = surfaceYNear(player.getWorld(), single.x(), single.z(), player.getLocation().getY());
            Particle.DustOptions dust = new Particle.DustOptions(POS1_MARKER_COLOR, 0.72f);
            for (double dy = 0.25; dy <= 2.55; dy += 0.55) {
                player.spawnParticle(Particle.DUST, single.x() + 0.5, baseY + dy, single.z() + 0.5, 1, 0, 0, 0, 0, dust);
            }
        }
    }

    private void renderPerimeter(Player player, Collection<TerritoryBox> areas, String worldName, Color color, float size) {
        Location loc = player.getLocation();
        World world = loc.getWorld();
        if (world == null) return;
        List<TerritoryRules.BorderPoint> points = TerritoryRules.externalPerimeterNear(
                areas, worldName, loc.getX(), loc.getZ(), BORDER_VIEW_RADIUS);
        if (points.isEmpty()) return;

        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        Particle.DustOptions cornerDust = new Particle.DustOptions(color, Math.min(1.0f, size + 0.16f));
        double playerY = loc.getY();

        int idx = 0;
        for (TerritoryRules.BorderPoint point : points) {
            double dx = point.x() - loc.getX();
            double dz = point.z() - loc.getZ();
            double distSq = dx * dx + dz * dz;
            if (!point.corner() && distSq > 400.0 && (idx++ & 1) == 1) continue;

            double groundY = surfaceYNear(world, (int) Math.floor(point.x()), (int) Math.floor(point.z()), playerY);
            if (point.corner()) {
                player.spawnParticle(Particle.DUST, point.x(), groundY + 0.25, point.z(), 1, 0, 0, 0, 0, cornerDust);
                player.spawnParticle(Particle.DUST, point.x(), groundY + 1.15, point.z(), 1, 0, 0, 0, 0, cornerDust);
                player.spawnParticle(Particle.DUST, point.x(), groundY + 2.05, point.z(), 1, 0, 0, 0, 0, cornerDust);
            } else {
                player.spawnParticle(Particle.DUST, point.x(), groundY + 0.28, point.z(), 1, 0, 0, 0, 0, dust);
                player.spawnParticle(Particle.DUST, point.x(), groundY + 1.28, point.z(), 1, 0, 0, 0, 0, dust);
            }
        }
    }

    private double surfaceYNear(World world, int x, int z, double referenceY) {
        int ref = (int) Math.floor(referenceY);
        int top = Math.min(world.getMaxHeight() - 2, ref + 5);
        int bottom = Math.max(world.getMinHeight() + 1, ref - 5);
        for (int y = top; y >= bottom; y--) {
            Material current = world.getBlockAt(x, y, z).getType();
            Material above = world.getBlockAt(x, y + 1, z).getType();
            if (current.isSolid() && !above.isSolid()) {
                return y + 1.0;
            }
        }
        return referenceY;
    }

    private Mode heldWandMode(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!isWand(hand)) return null;
        String raw = hand.getItemMeta().getPersistentDataContainer().get(wandKey, PersistentDataType.STRING);
        if (raw == null) return null;
        try {
            return Mode.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private ItemStack createWandItem(Mode mode) {
        ItemStack wand = new ItemStack(Material.NETHERITE_HOE);
        ItemMeta meta = wand.getItemMeta();
        String label = mode == Mode.SANCTUARY ? "Santuário" : "Clã";
        meta.displayName(Component.text((mode == Mode.SANCTUARY ? "§a" : "§c") + "✦ Enxada de Demarcação §7(" + label + ")"));
        meta.lore(List.of(
                Component.text("§eClique Esquerdo: §7marca 1º canto (Pos1)"),
                Component.text("§eClique Direito: §7marca 2º canto (Pos2)"),
                Component.text("§aShift + Direito: §7confirma e protege a área"),
                Component.text("§cShift + Esquerdo / Dropar: §7cancela"),
                Component.text("§8Ferramenta temporária · não quebra nem ara")
        ));
        meta.setEnchantmentGlintOverride(true);
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
        meta.getPersistentDataContainer().set(wandKey, PersistentDataType.STRING, mode.name());
        wand.setItemMeta(meta);
        return wand;
    }

    private void clearSessionAndWand(Player player) {
        sessions.remove(player.getUniqueId());
        removeAllWands(player);
    }

    private boolean removeAllWands(Player player) {
        boolean removed = false;
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isWand(inv.getItem(i))) {
                inv.setItem(i, null);
                removed = true;
            }
        }
        if (isWand(inv.getItemInOffHand())) {
            inv.setItemInOffHand(null);
            removed = true;
        }
        if (isWand(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
            removed = true;
        }
        return removed;
    }

    private record Corner(String world, int x, int z) {}
    private record SelectionSession(Mode mode, Corner pos1, Corner pos2) {}
}
