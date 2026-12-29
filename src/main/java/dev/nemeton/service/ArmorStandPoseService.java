package dev.nemeton.service;

import dev.nemeton.domain.ChunkPos;
import dev.nemeton.domain.SupporterRules;
import dev.nemeton.integration.BedrockForms;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.EulerAngle;

import java.util.*;

public final class ArmorStandPoseService implements Listener, TabExecutor {
    public static final String TITLE_POSES = "Poses • Suporte";

    private final JavaPlugin plugin;
    private final ServerState state;
    private final ClaimService claims;
    private final SupporterService supporters;
    private final NamespacedKey lobbyKey;
    private final NamespacedKey monumentKey;
    private final NamespacedKey muralKey;
    private final NamespacedKey trophyHoloKey;

    public ArmorStandPoseService(JavaPlugin plugin, ServerState state, ClaimService claims, SupporterService supporters) {
        this.plugin = plugin;
        this.state = state;
        this.claims = claims;
        this.supporters = supporters;
        this.lobbyKey = new NamespacedKey(plugin, "lobby_entity");
        this.monumentKey = new NamespacedKey(plugin, "crown_monument");
        this.muralKey = supporters.muralKey();
        this.trophyHoloKey = new NamespacedKey(plugin, "trophy_holo");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Comando disponível apenas em jogo.");
            return true;
        }
        if (supporters.activeSupporter(player.getUniqueId()).isEmpty()) {
            player.sendMessage("§cRecurso cosmético de Apoiador (0% P2W). Use §f/apoiador §cpara conhecer.");
            return true;
        }
        Optional<ArmorStand> stand = findTargetArmorStand(player);
        if (stand.isEmpty()) {
            player.sendMessage("§eOlhe para um Suporte de Armaduras próximo (até 5 blocos) ou use Shift + Clique Direito nele.");
            return true;
        }
        tryOpenEditor(player, stand.get());
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShiftRightClick(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof ArmorStand stand)) return;
        Player player = event.getPlayer();
        if (!player.isSneaking()) return;
        if (supporters.activeSupporter(player.getUniqueId()).isEmpty()) return;
        if (isProtectedSystemStand(stand)) return;
        if (!canEditStand(player, stand)) return;
        event.setCancelled(true);
        openEditor(player, stand);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof PoseHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof PoseHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) return;
        if (slot == 26) {
            player.closeInventory();
            return;
        }
        Entity entity = Bukkit.getEntity(holder.standId());
        if (!(entity instanceof ArmorStand stand) || !stand.isValid()) {
            player.closeInventory();
            player.sendMessage("§cO Suporte de Armaduras não existe mais.");
            return;
        }
        if (!canEditStand(player, stand)) {
            player.closeInventory();
            player.sendMessage("§cVocê não pode mais editar este Suporte de Armaduras.");
            return;
        }
        applyAction(player, stand, slot);
        openJavaMenu(player, stand);
    }

    private void tryOpenEditor(Player player, ArmorStand stand) {
        if (isProtectedSystemStand(stand)) {
            player.sendMessage("§cEste Suporte de Armaduras é protegido pelo servidor.");
            return;
        }
        if (!canEditStand(player, stand)) {
            player.sendMessage("§cPoses só podem ser editadas dentro do seu Santuário ou em Clã onde você tem acesso (proibido no Hub e em Cerco/Raid).");
            return;
        }
        openEditor(player, stand);
    }

    private void openEditor(Player player, ArmorStand stand) {
        if (BedrockForms.isBedrock(player)) {
            openBedrockMenu(player, stand);
            return;
        }
        openJavaMenu(player, stand);
    }

    private void openJavaMenu(Player player, ArmorStand stand) {
        Inventory inv = Bukkit.createInventory(new PoseHolder(stand.getUniqueId()), 27, Component.text(TITLE_POSES));
        ItemStack pane = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);

        inv.setItem(10, uiItem(Material.STICK, stand.hasArms() ? "§aBraços: VISÍVEIS" : "§eBraços: OCULTOS",
                "§7Clique para alternar os braços."));
        inv.setItem(11, uiItem(Material.SMOOTH_STONE_SLAB, stand.hasBasePlate() ? "§aBase: VISÍVEL" : "§eBase: OCULTA",
                "§7Clique para alternar a base de pedra."));
        inv.setItem(12, uiItem(Material.COMPASS, "§bGirar +45°",
                "§7Gira o suporte suavemente."));

        inv.setItem(14, uiItem(Material.ARMOR_STAND, "§fPose: Padrão", "§7Postura neutra original."));
        inv.setItem(15, uiItem(Material.FEATHER, "§aPose: Saudação", "§7Braço erguido acenando."));
        inv.setItem(16, uiItem(Material.SHIELD, "§ePose: Guarda", "§7Postura defensiva firme."));
        inv.setItem(20, uiItem(Material.IRON_SWORD, "§cPose: Espada Erguida", "§7Braço direito em destaque heroico."));
        inv.setItem(21, uiItem(Material.AMETHYST_SHARD, "§dPose: Meditação", "§7Postura calma e simétrica."));
        inv.setItem(22, uiItem(Material.GOLDEN_APPLE, "§6Pose: Vitória", "§7Ambos os braços erguidos."));
        inv.setItem(26, uiItem(Material.BARRIER, "§cFechar"));
        player.openInventory(inv);
    }

    private void openBedrockMenu(Player player, ArmorStand stand) {
        String info = "Braços: " + (stand.hasArms() ? "Visíveis" : "Ocultos")
                + " | Base: " + (stand.hasBasePlate() ? "Visível" : "Oculta");
        BedrockForms.sendSimple(plugin, player, TITLE_POSES, info, index -> {
            if (!stand.isValid() || !canEditStand(player, stand)) return;
            int mapped = switch (index) {
                case 0 -> 10;
                case 1 -> 11;
                case 2 -> 12;
                case 3 -> 14;
                case 4 -> 15;
                case 5 -> 16;
                case 6 -> 20;
                case 7 -> 21;
                case 8 -> 22;
                default -> -1;
            };
            if (mapped >= 0) applyAction(player, stand, mapped);
        }, "Alternar Braços", "Alternar Base", "Girar +45°",
                "Pose: Padrão", "Pose: Saudação", "Pose: Guarda",
                "Pose: Espada Erguida", "Pose: Meditação", "Pose: Vitória", "Fechar");
    }

    private void applyAction(Player player, ArmorStand stand, int slot) {
        switch (slot) {
            case 10 -> stand.setArms(!stand.hasArms());
            case 11 -> stand.setBasePlate(!stand.hasBasePlate());
            case 12 -> stand.setRotation(stand.getLocation().getYaw() + 45f, 0f);
            case 14 -> applyPose(stand, Pose.DEFAULT);
            case 15 -> applyPose(stand, Pose.WAVE);
            case 16 -> applyPose(stand, Pose.GUARD);
            case 20 -> applyPose(stand, Pose.HEROIC);
            case 21 -> applyPose(stand, Pose.MEDITATE);
            case 22 -> applyPose(stand, Pose.VICTORY);
            default -> { return; }
        }
        player.playSound(stand.getLocation(), Sound.ENTITY_ARMOR_STAND_PLACE, 0.65f, 1.15f);
    }

    private void applyPose(ArmorStand stand, Pose pose) {
        stand.setArms(true);
        switch (pose) {
            case DEFAULT -> {
                stand.setHeadPose(EulerAngle.ZERO);
                stand.setBodyPose(EulerAngle.ZERO);
                stand.setLeftArmPose(new EulerAngle(Math.toRadians(-10), 0, Math.toRadians(-10)));
                stand.setRightArmPose(new EulerAngle(Math.toRadians(-15), 0, Math.toRadians(10)));
                stand.setLeftLegPose(new EulerAngle(Math.toRadians(-1), 0, Math.toRadians(-1)));
                stand.setRightLegPose(new EulerAngle(Math.toRadians(1), 0, Math.toRadians(1)));
            }
            case WAVE -> {
                stand.setHeadPose(new EulerAngle(Math.toRadians(-6), Math.toRadians(12), Math.toRadians(8)));
                stand.setBodyPose(EulerAngle.ZERO);
                stand.setLeftArmPose(new EulerAngle(Math.toRadians(10), 0, Math.toRadians(-12)));
                stand.setRightArmPose(new EulerAngle(Math.toRadians(-135), Math.toRadians(-15), Math.toRadians(20)));
                stand.setLeftLegPose(EulerAngle.ZERO);
                stand.setRightLegPose(new EulerAngle(Math.toRadians(-8), 0, Math.toRadians(5)));
            }
            case GUARD -> {
                stand.setHeadPose(new EulerAngle(Math.toRadians(4), 0, 0));
                stand.setBodyPose(new EulerAngle(Math.toRadians(6), 0, 0));
                stand.setLeftArmPose(new EulerAngle(Math.toRadians(-55), Math.toRadians(28), Math.toRadians(-10)));
                stand.setRightArmPose(new EulerAngle(Math.toRadians(-70), Math.toRadians(-18), Math.toRadians(8)));
                stand.setLeftLegPose(new EulerAngle(Math.toRadians(-14), 0, Math.toRadians(-6)));
                stand.setRightLegPose(new EulerAngle(Math.toRadians(16), 0, Math.toRadians(6)));
            }
            case HEROIC -> {
                stand.setHeadPose(new EulerAngle(Math.toRadians(-12), Math.toRadians(-10), 0));
                stand.setBodyPose(new EulerAngle(Math.toRadians(-4), 0, 0));
                stand.setLeftArmPose(new EulerAngle(Math.toRadians(18), 0, Math.toRadians(-18)));
                stand.setRightArmPose(new EulerAngle(Math.toRadians(-155), Math.toRadians(10), Math.toRadians(14)));
                stand.setLeftLegPose(new EulerAngle(Math.toRadians(12), 0, Math.toRadians(-8)));
                stand.setRightLegPose(new EulerAngle(Math.toRadians(-12), 0, Math.toRadians(8)));
            }
            case MEDITATE -> {
                stand.setHeadPose(new EulerAngle(Math.toRadians(10), 0, 0));
                stand.setBodyPose(EulerAngle.ZERO);
                stand.setLeftArmPose(new EulerAngle(Math.toRadians(-38), Math.toRadians(24), Math.toRadians(-18)));
                stand.setRightArmPose(new EulerAngle(Math.toRadians(-38), Math.toRadians(-24), Math.toRadians(18)));
                stand.setLeftLegPose(new EulerAngle(Math.toRadians(-45), Math.toRadians(-25), Math.toRadians(-20)));
                stand.setRightLegPose(new EulerAngle(Math.toRadians(-45), Math.toRadians(25), Math.toRadians(20)));
            }
            case VICTORY -> {
                stand.setHeadPose(new EulerAngle(Math.toRadians(-14), 0, 0));
                stand.setBodyPose(EulerAngle.ZERO);
                stand.setLeftArmPose(new EulerAngle(Math.toRadians(-145), 0, Math.toRadians(-24)));
                stand.setRightArmPose(new EulerAngle(Math.toRadians(-145), 0, Math.toRadians(24)));
                stand.setLeftLegPose(new EulerAngle(Math.toRadians(-8), 0, Math.toRadians(-8)));
                stand.setRightLegPose(new EulerAngle(Math.toRadians(8), 0, Math.toRadians(8)));
            }
        }
    }

    private boolean canEditStand(Player player, ArmorStand stand) {
        boolean active = supporters.activeSupporter(player.getUniqueId()).isPresent();
        Location loc = stand.getLocation();
        boolean inHub = claims.isHub(loc);
        ChunkPos chunk = ChunkPos.of(loc.getChunk());
        boolean inOwnSanctuary = state.sanctuaryOwner(chunk).filter(owner -> owner.equals(player.getUniqueId())).isPresent();
        boolean inAccessibleClan = state.clanAt(chunk).isPresent() && claims.canAccess(player.getUniqueId(), chunk);
        boolean inSiegeOrRaid = state.openSiegeAt(chunk).isPresent() || state.activeRaidAt(chunk).isPresent();
        return SupporterRules.canEditArmorStand(active, inHub, inOwnSanctuary, inAccessibleClan, inSiegeOrRaid);
    }

    private boolean isProtectedSystemStand(ArmorStand stand) {
        if (stand.hasMetadata("NPC") || stand.isMarker() || !stand.isVisible()) return true;
        PersistentDataContainer pdc = stand.getPersistentDataContainer();
        return pdc.has(lobbyKey, PersistentDataType.STRING)
                || pdc.has(monumentKey, PersistentDataType.STRING)
                || pdc.has(muralKey, PersistentDataType.STRING)
                || pdc.has(trophyHoloKey, PersistentDataType.STRING);
    }

    private Optional<ArmorStand> findTargetArmorStand(Player player) {
        Location eye = player.getEyeLocation();
        return player.getWorld().getNearbyEntities(eye, 5.0, 4.0, 5.0).stream()
                .filter(e -> e instanceof ArmorStand)
                .map(e -> (ArmorStand) e)
                .filter(stand -> !isProtectedSystemStand(stand))
                .min(Comparator.comparingDouble(stand -> stand.getLocation().distanceSquared(player.getLocation())));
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

    private enum Pose { DEFAULT, WAVE, GUARD, HEROIC, MEDITATE, VICTORY }

    private record PoseHolder(UUID standId) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
}
