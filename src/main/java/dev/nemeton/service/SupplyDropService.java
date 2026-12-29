package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.ChunkPos;
import dev.nemeton.integration.DiscordBridge;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class SupplyDropService implements Listener {
    private static final ZoneId ZONE = ZoneId.of("America/Belem");
    private static final DateTimeFormatter MINUTE_KEY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter TIME_HM = DateTimeFormatter.ofPattern("HH:mm");

    private final JavaPlugin plugin;
    private final Settings settings;
    private final ServerState state;
    private final ClaimService claims;
    private final NemetonPlusService plus;
    private final DiscordBridge discord;
    private final NamespacedKey dropEntityKey;
    private final Random random = new Random();
    private final Set<String> firedScheduleKeys = new HashSet<>();

    private PendingDrop pending;
    private ActiveDrop active;

    public SupplyDropService(JavaPlugin plugin, Settings settings, ServerState state,
                             ClaimService claims, NemetonPlusService plus, DiscordBridge discord) {
        this.plugin = plugin;
        this.settings = settings;
        this.state = state;
        this.claims = claims;
        this.plus = plus;
        this.discord = discord;
        this.dropEntityKey = new NamespacedKey(plugin, "supply_drop_holo");
    }

    public void tick() {
        Instant now = Instant.now();
        Settings.SupplyDropConfig cfg = settings.events().supplyDrop();

        if (cfg.enabled() && pending == null && active == null) {
            ZonedDateTime local = now.atZone(ZONE);
            String hm = local.format(TIME_HM);
            if (cfg.times().contains(hm)) {
                String key = local.format(MINUTE_KEY);
                if (firedScheduleKeys.add(key)) {
                    scheduleDrop((int) cfg.countdown().getSeconds(), null);
                }
            }
        }

        if (pending != null) {
            long left = Duration.between(now, pending.dropAt).getSeconds();
            if (left <= 0) {
                spawnDropChest(pending.location);
                pending = null;
            } else if ((left == 60 || left == 10) && pending.announcedMark != left) {
                pending.announcedMark = left;
                Bukkit.broadcast(Component.text("📦 Supply Drop cai em ", NamedTextColor.GOLD)
                        .append(Component.text(left + "s", NamedTextColor.YELLOW))
                        .append(Component.text(" perto de X ~" + pending.approxX + ", Z ~" + pending.approxZ + "!", NamedTextColor.GRAY)));
            }
        }

        if (active != null) {
            if (now.isAfter(active.expiresAt)) {
                cleanupActive("§7O Supply Drop expirou e desapareceu.");
            } else if (active.location.getWorld() != null) {
                Block block = active.location.getBlock();
                if (block.getType() != Material.CHEST) {
                    cleanupActive(null);
                } else {
                    active.location.getWorld().spawnParticle(
                            Particle.FIREWORK, active.location.clone().add(0.5, 1.8, 0.5), 4, 0.25, 1.2, 0.25, 0.02);
                }
            }
        }
    }

    public boolean triggerManual(CommandSender sender, int countdownSeconds) {
        if (pending != null) {
            sender.sendMessage("§eJá existe um Supply Drop em contagem regressiva para X " + pending.location.getBlockX()
                    + ", Z " + pending.location.getBlockZ() + ".");
            return false;
        }
        return scheduleDrop(Math.max(3, countdownSeconds), sender);
    }

    private boolean scheduleDrop(int countdownSeconds, CommandSender initiator) {
        Optional<Location> safe = findSafeLocation();
        if (safe.isEmpty()) {
            if (initiator != null) initiator.sendMessage("§cNão foi possível encontrar ponto seguro no mundo aberto.");
            return false;
        }
        Location target = safe.get();
        int approxX = ((target.getBlockX() + random.nextInt(41) - 20) / 10) * 10;
        int approxZ = ((target.getBlockZ() + random.nextInt(41) - 20) / 10) * 10;
        this.pending = new PendingDrop(target, Instant.now().plusSeconds(countdownSeconds), approxX, approxZ);

        String waitText = countdownSeconds >= 60
                ? (countdownSeconds / 60) + " min"
                : countdownSeconds + "s";
        Bukkit.broadcast(Component.text("📦 SUPPLY DROP DETECTADO! ", NamedTextColor.GOLD)
                .append(Component.text("Cairá em " + waitText, NamedTextColor.YELLOW))
                .append(Component.text(" próximo a X ~" + approxX + ", Z ~" + approxZ + " (mundo aberto, PvP livre)!", NamedTextColor.GRAY)));
        discord.alert("📦 **SUPPLY DROP A CAMINHO!**\n"
                + "⏳ Queda em **" + waitText + "** perto de `X ~" + approxX + ", Z ~" + approxZ + "` (mundo aberto, PvP liberado)!\n"
                + "🎁 Loot Vanilla+ disputável: Essências do Nemeton, Esmeraldas, Diamantes, Pólvora/TNT, Maçãs Douradas e Livros Encantados.");
        if (initiator != null) {
            initiator.sendMessage("§aSupply Drop agendado em §f" + target.getBlockX() + ", "
                    + target.getBlockY() + ", " + target.getBlockZ() + " §a(queda em " + countdownSeconds + "s).");
        }
        return true;
    }

    private void spawnDropChest(Location loc) {
        World world = loc.getWorld();
        if (world == null) return;
        world.getChunkAt(loc).load();
        int y = world.getHighestBlockYAt(loc.getBlockX(), loc.getBlockZ(), HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
        Location chestLoc = new Location(world, loc.getBlockX(), y, loc.getBlockZ());
        Block block = chestLoc.getBlock();
        block.setType(Material.CHEST, true);

        if (block.getState() instanceof Chest chest) {
            fillLoot(chest.getBlockInventory());
        }

        world.strikeLightningEffect(chestLoc.clone().add(0.5, 0.5, 0.5));
        spawnFirework(chestLoc.clone().add(0.5, 1.5, 0.5));
        TextDisplay holo = spawnHologram(chestLoc);
        Instant expiresAt = Instant.now().plus(settings.events().supplyDrop().despawn());
        this.active = new ActiveDrop(chestLoc, holo == null ? null : holo.getUniqueId(), expiresAt);

        Bukkit.broadcast(Component.text("📦 SUPPLY DROP CAIU! ", NamedTextColor.GOLD)
                .append(Component.text("Coordenadas exatas: X " + chestLoc.getBlockX() + " · Y " + chestLoc.getBlockY() + " · Z " + chestLoc.getBlockZ(), NamedTextColor.AQUA))
                .append(Component.text(" — corra para saquear!", NamedTextColor.YELLOW)));
        discord.alert("📦 **SUPPLY DROP NO CHÃO!**\n"
                + "📍 Coordenadas exatas: `X " + chestLoc.getBlockX() + " · Y " + chestLoc.getBlockY() + " · Z " + chestLoc.getBlockZ() + "`\n"
                + "⚔️ Primeiro a chegar leva o loot (expira em " + settings.events().supplyDrop().despawn().toMinutes() + " min).");
    }

    @EventHandler
    public void onChestOpen(InventoryOpenEvent event) {
        if (active == null || !(event.getPlayer() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof Chest chest)) return;
        if (!sameBlock(chest.getLocation(), active.location)) return;
        if (!active.claimedAnnounced) {
            active.claimedAnnounced = true;
            String label = state.clanOf(player.getUniqueId())
                    .map(c -> player.getName() + " [" + c.tag() + "]")
                    .orElse(player.getName());
            Bukkit.broadcast(Component.text("📦 ", NamedTextColor.GOLD)
                    .append(Component.text(label, NamedTextColor.YELLOW))
                    .append(Component.text(" abriu o Supply Drop em X " + active.location.getBlockX() + ", Z " + active.location.getBlockZ() + "!", NamedTextColor.GREEN)));
            discord.alert("📦 **" + label + "** abriu o **Supply Drop** em `" + active.location.getBlockX() + ", " + active.location.getBlockZ() + "`!");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onChestBreak(BlockBreakEvent event) {
        if (active == null) return;
        if (sameBlock(event.getBlock().getLocation(), active.location)) {
            cleanupHologramOnly();
            active = null;
        }
    }

    public void shutdown() {
        cleanupActive(null);
        pending = null;
    }

    private void cleanupActive(String announcement) {
        if (active == null) return;
        cleanupHologramOnly();
        if (active.location.getWorld() != null && active.location.getBlock().getType() == Material.CHEST) {
            active.location.getBlock().setType(Material.AIR, false);
        }
        active = null;
        if (announcement != null) Bukkit.broadcast(Component.text(announcement));
    }

    private void cleanupHologramOnly() {
        if (active == null || active.location.getWorld() == null) return;
        active.location.getWorld().getNearbyEntities(active.location.clone().add(0.5, 1.5, 0.5), 3, 4, 3).stream()
                .filter(e -> e.getPersistentDataContainer().has(dropEntityKey, PersistentDataType.BYTE))
                .forEach(Entity::remove);
    }

    private Optional<Location> findSafeLocation() {
        World world = Bukkit.getWorld(settings.hub().world());
        if (world == null) return Optional.empty();
        Settings.SupplyDropConfig cfg = settings.events().supplyDrop();
        int minR = Math.max(150, cfg.minRadius());
        int maxR = Math.max(minR + 100, cfg.maxRadius());

        for (int attempt = 0; attempt < 40; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = minR + random.nextDouble() * (maxR - minR);
            int x = (int) Math.round(settings.hub().centerX() + Math.cos(angle) * radius);
            int z = (int) Math.round(settings.hub().centerZ() + Math.sin(angle) * radius);
            ChunkPos chunk = new ChunkPos(world.getName(), x >> 4, z >> 4);
            if (state.sanctuaryOwner(chunk).isPresent() || state.clanAt(chunk).isPresent()) continue;
            Location probe = new Location(world, x, 70, z);
            if (claims.isHub(probe)) continue;

            world.getChunkAt(chunk.x(), chunk.z()).load();
            Block surface = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            Material mat = surface.getType();
            if (!mat.isSolid() || mat == Material.WATER || mat == Material.LAVA || mat == Material.POWDER_SNOW || mat == Material.CACTUS) {
                continue;
            }
            return Optional.of(new Location(world, x, surface.getY() + 1, z));
        }
        return Optional.empty();
    }

    private void fillLoot(Inventory inv) {
        List<ItemStack> items = new ArrayList<>();
        items.add(plus.essence(2 + random.nextInt(3)));
        items.add(new ItemStack(Material.EMERALD, 12 + random.nextInt(17)));
        items.add(new ItemStack(Material.DIAMOND, 3 + random.nextInt(6)));
        items.add(new ItemStack(Material.TNT, 4 + random.nextInt(7)));
        items.add(new ItemStack(Material.GUNPOWDER, 12 + random.nextInt(17)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 3 + random.nextInt(4)));
        items.add(new ItemStack(Material.OBSIDIAN, 6 + random.nextInt(7)));
        items.add(new ItemStack(Material.ENDER_PEARL, 4 + random.nextInt(5)));
        items.add(new ItemStack(Material.EXPERIENCE_BOTTLE, 16 + random.nextInt(17)));
        items.add(randomEnchantedBook());
        if (random.nextDouble() < 0.35) {
            items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 1));
        }

        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) slots.add(i);
        Collections.shuffle(slots, random);
        for (int i = 0; i < Math.min(items.size(), slots.size()); i++) {
            inv.setItem(slots.get(i), items.get(i));
        }
    }

    @SuppressWarnings("deprecation")
    private ItemStack randomEnchantedBook() {
        String[][] pool = {
                {"protection", "4"}, {"sharpness", "4"}, {"unbreaking", "3"},
                {"mending", "1"}, {"efficiency", "4"}, {"fortune", "3"}, {"feather_falling", "4"}
        };
        String[] picked = pool[random.nextInt(pool.length)];
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        if (book.getItemMeta() instanceof EnchantmentStorageMeta meta) {
            Enchantment ench = Enchantment.getByKey(NamespacedKey.minecraft(picked[0]));
            if (ench != null) meta.addStoredEnchant(ench, Integer.parseInt(picked[1]), true);
            book.setItemMeta(meta);
        }
        return book;
    }

    private TextDisplay spawnHologram(Location chestLoc) {
        if (chestLoc.getWorld() == null) return null;
        return chestLoc.getWorld().spawn(chestLoc.clone().add(0.5, 1.5, 0.5), TextDisplay.class, display -> {
            display.getPersistentDataContainer().set(dropEntityKey, PersistentDataType.BYTE, (byte) 1);
            display.text(Component.text("📦 SUPPLY DROP DO NEMETON\n", NamedTextColor.GOLD)
                    .append(Component.text("Abra para saquear!", NamedTextColor.YELLOW)));
            display.setBillboard(Display.Billboard.CENTER);
            display.setShadowed(true);
            display.setViewRange(3.0f);
            display.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0), new AxisAngle4f(),
                    new Vector3f(1.2f, 1.2f, 1.2f), new AxisAngle4f()));
            display.setPersistent(true);
        });
    }

    private void spawnFirework(Location loc) {
        if (loc.getWorld() == null) return;
        loc.getWorld().spawn(loc, Firework.class, fw -> {
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.ORANGE, Color.YELLOW)
                    .withFade(Color.LIME)
                    .with(FireworkEffect.Type.BALL_LARGE)
                    .trail(true)
                    .build());
            meta.setPower(1);
            fw.setFireworkMeta(meta);
        });
    }

    private boolean sameBlock(Location a, Location b) {
        return a.getWorld() != null && b.getWorld() != null
                && a.getWorld().getName().equals(b.getWorld().getName())
                && a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }

    private static final class PendingDrop {
        final Location location;
        final Instant dropAt;
        final int approxX;
        final int approxZ;
        long announcedMark = -1;

        PendingDrop(Location location, Instant dropAt, int approxX, int approxZ) {
            this.location = location;
            this.dropAt = dropAt;
            this.approxX = approxX;
            this.approxZ = approxZ;
        }
    }

    private static final class ActiveDrop {
        final Location location;
        final UUID hologramId;
        final Instant expiresAt;
        boolean claimedAnnounced;

        ActiveDrop(Location location, UUID hologramId, Instant expiresAt) {
            this.location = location;
            this.hologramId = hologramId;
            this.expiresAt = expiresAt;
        }
    }
}
