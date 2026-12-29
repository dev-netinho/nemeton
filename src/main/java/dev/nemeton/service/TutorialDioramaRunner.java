package dev.nemeton.service;

import dev.nemeton.domain.TutorialChapter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class TutorialDioramaRunner {
    private static final double MAX_VIEW_DISTANCE_SQ = 14.0 * 14.0;
    private static final int[] BORDER_PREVIEW_COLORS = {
            0x4ADE80, 0x22D3EE, 0xF5B349, 0xC084FC, 0xF472B6, 0x38BDF8
    };

    private final JavaPlugin plugin;
    private final NemetonPlusService plus;
    private final TeleportService teleports;
    private final NamespacedKey dioramaKey;
    private final Map<UUID, DioramaSession> sessions = new ConcurrentHashMap<>();

    public TutorialDioramaRunner(JavaPlugin plugin, NemetonPlusService plus, TeleportService teleports) {
        this.plugin = plugin;
        this.plus = plus;
        this.teleports = teleports;
        this.dioramaKey = new NamespacedKey(plugin, "tutorial_callout");
    }

    public boolean isActive(UUID playerId) {
        return sessions.containsKey(playerId);
    }

    public boolean hasActiveWork() {
        return !sessions.isEmpty();
    }

    public void stop(UUID playerId) {
        DioramaSession session = sessions.remove(playerId);
        if (session != null) {
            session.cleanup();
        }
    }

    public void start(Player player, TutorialChapter chapter) {
        if (teleports.isInCombat(player.getUniqueId())) {
            player.sendMessage("§cAguarde sair de combate para exibir o Diorama 3D.");
            return;
        }
        stop(player.getUniqueId());

        Location eye = player.getLocation();
        double yawRad = Math.toRadians(eye.getYaw());
        double fx = -Math.sin(yawRad);
        double fz = Math.cos(yawRad);
        double rx = -fz;
        double rz = fx;
        Location anchor = new Location(eye.getWorld(), eye.getX() + fx * 3.4, eye.getY() + 0.25, eye.getZ() + fz * 3.4);

        int duration = switch (chapter) {
            case CLANS_SIEGE -> 180;
            case BOSSES_PLUS -> 140;
            default -> 120;
        };

        DioramaSession session = new DioramaSession(chapter, anchor, fx, fz, rx, rz, duration);
        sessions.put(player.getUniqueId(), session);

        switch (chapter) {
            case SANCTUARY -> initSanctuary(player, session);
            case MARKET -> initMarket(player, session);
            case CLANS_SIEGE -> initClansSiege(player, session);
            case BOSSES_PLUS -> initBossesPlus(player, session);
            case CROWN_SUPPORTER -> initCrownSupporter(player, session);
            default -> stop(player.getUniqueId());
        }
    }

    public void tick() {
        if (sessions.isEmpty()) return;
        for (Map.Entry<UUID, DioramaSession> entry : new ArrayList<>(sessions.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            DioramaSession session = entry.getValue();
            if (player == null || !player.isOnline()
                    || player.getWorld() != session.anchor.getWorld()
                    || teleports.isInCombat(player.getUniqueId())
                    || player.getLocation().distanceSquared(session.anchor) > MAX_VIEW_DISTANCE_SQ) {
                session.cleanup();
                sessions.remove(entry.getKey());
                continue;
            }
            if (session.tick >= session.duration) {
                session.cleanup();
                sessions.remove(entry.getKey());
                continue;
            }

            switch (session.chapter) {
                case SANCTUARY -> tickSanctuary(player, session);
                case MARKET -> tickMarket(player, session);
                case CLANS_SIEGE -> tickClansSiege(player, session);
                case BOSSES_PLUS -> tickBossesPlus(player, session);
                case CROWN_SUPPORTER -> tickCrownSupporter(player, session);
                default -> { }
            }
            session.tick++;
        }
    }

    public void shutdown() {
        for (DioramaSession session : sessions.values()) {
            session.cleanup();
        }
        sessions.clear();
    }

    private void initSanctuary(Player player, DioramaSession s) {
        spawnBlock(player, s, "chest", s.offset(-0.28, 0.15, 0.0), Material.CHEST.createBlockData(), 0.45f);
        spawnBlock(player, s, "bed", s.offset(0.28, 0.15, 0.0), Material.RED_WOOL.createBlockData(), 0.42f);
        ItemStack hoe = glowingItem(Material.NETHERITE_HOE);
        spawnItem(player, s, "hoe", s.offset(-0.95, 1.35, -0.85), hoe, 0.9f);
        spawnText(player, s, "label", s.offset(0.0, 2.25, 0.0),
                Component.text("✦ SANTUÁRIO & ENXADA\n", TextColor.color(0x4ADE80))
                        .append(Component.text("Marcando Pos1 e Pos2...", NamedTextColor.GRAY)));
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.75f, 1.2f);
    }

    private void tickSanctuary(Player player, DioramaSession s) {
        int t = s.tick;
        ItemDisplay hoe = s.item("hoe");
        if (t < 35 && hoe != null) {
            double progress = t / 34.0;
            Location target = s.offset(-0.95, 1.35 - progress * 0.95, -0.85);
            hoe.teleport(target);
            rotateItem(hoe, t * 0.12f, 0.9f);
        } else if (t == 35) {
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_PLACE, 0.85f, 1.1f);
            Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(0xF5B349), 1.3f);
            player.spawnParticle(Particle.DUST, s.offset(-0.95, 0.45, -0.85), 16, 0.15, 0.25, 0.15, 0, gold);
            updateText(s, "label", Component.text("✦ POS1 MARCADO • Clique Esquerdo\n", TextColor.color(0xF5B349))
                    .append(Component.text("Indo para o 2º canto...", NamedTextColor.GRAY)));
        } else if (t < 70 && hoe != null) {
            double p = (t - 35) / 34.0;
            double arcY = 0.45 + Math.sin(p * Math.PI) * 0.85;
            Location target = s.offset(-0.95 + p * 1.9, arcY, -0.85 + p * 1.7);
            hoe.teleport(target);
            rotateItem(hoe, t * 0.18f, 0.9f);
        } else if (t == 70) {
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.25f);
            Particle.DustOptions green = new Particle.DustOptions(Color.fromRGB(0x22C55E), 1.3f);
            player.spawnParticle(Particle.DUST, s.offset(0.95, 0.45, 0.85), 18, 0.15, 0.25, 0.15, 0, green);
            if (hoe != null) hoe.remove();
            spawnItem(player, s, "shield", s.offset(0.0, 1.35, 0.0), glowingItem(Material.SHIELD), 0.95f);
            updateText(s, "label", Component.text("✓ SANTUÁRIO SELADO (1.024 blocos²)\n", TextColor.color(0x4ADE80))
                    .append(Component.text("ENTRY=DENY · Sem PvP · Sem TNT · /santuario borda", NamedTextColor.GRAY)));
        } else if (t > 70) {
            ItemDisplay shield = s.item("shield");
            if (shield != null) {
                shield.teleport(s.offset(0.0, 1.3 + Math.sin(t * 0.15) * 0.12, 0.0));
                rotateItem(shield, t * 0.09f, 0.95f);
            }
            if (t % 3 == 0) {
                drawMiniBoxBorder(player, s, 0.95, 0.85, Color.fromRGB(0x4ADE80));
            }
        }
    }

    private void initMarket(Player player, DioramaSession s) {
        spawnBlock(player, s, "barrel", s.offset(-0.35, 0.12, 0.0), Material.BARREL.createBlockData(), 0.55f);
        spawnBlock(player, s, "table", s.offset(0.35, 0.12, 0.0), Material.CRAFTING_TABLE.createBlockData(), 0.5f);
        spawnItem(player, s, "offer", s.offset(0.0, 1.15, 0.0), glowingItem(Material.DIAMOND_PICKAXE), 0.95f);
        spawnItem(player, s, "emerald", s.offset(-0.9, 0.9, 0.0), new ItemStack(Material.EMERALD), 0.7f);
        spawnItem(player, s, "diamond", s.offset(0.9, 0.9, 0.0), new ItemStack(Material.DIAMOND), 0.7f);
        spawnText(player, s, "label", s.offset(0.0, 2.25, 0.0),
                Component.text("✦ MERCADO OFFLINE DA MARA\n", TextColor.color(0xF5B349))
                        .append(Component.text("Anuncie em Esmeraldas ou Diamantes reais", NamedTextColor.GRAY)));
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_AMBIENT, 0.75f, 1.1f);
    }

    private void tickMarket(Player player, DioramaSession s) {
        int t = s.tick;
        double angle = t * 0.14;
        ItemDisplay offer = s.item("offer");
        ItemDisplay emerald = s.item("emerald");
        ItemDisplay diamond = s.item("diamond");

        if (t < 60) {
            if (offer != null) {
                offer.teleport(s.offset(0.0, 1.15 + Math.sin(t * 0.16) * 0.12, 0.0));
                rotateItem(offer, t * 0.08f, 0.95f);
            }
            if (emerald != null) {
                emerald.teleport(s.offset(Math.cos(angle) * 0.95, 0.95 + Math.sin(angle * 2) * 0.15, Math.sin(angle) * 0.95));
                rotateItem(emerald, -t * 0.14f, 0.7f);
            }
            if (diamond != null) {
                diamond.teleport(s.offset(Math.cos(angle + Math.PI) * 0.95, 0.95 - Math.sin(angle * 2) * 0.15, Math.sin(angle + Math.PI) * 0.95));
                rotateItem(diamond, -t * 0.14f, 0.7f);
            }
        } else if (t == 60) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.85f, 1.15f);
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.75f, 1.35f);
            player.spawnParticle(Particle.HAPPY_VILLAGER, s.offset(0.0, 1.2, 0.0), 18, 0.55, 0.45, 0.55, 0.03);
            if (offer != null) offer.setItemStack(glowingItem(Material.EMERALD_BLOCK));
            updateText(s, "label", Component.text("✓ VENDEU MESMO OFFLINE!\n", TextColor.color(0x4ADE80))
                    .append(Component.text("100% moeda física · Colete com /mercado coletar", NamedTextColor.GRAY)));
        } else {
            if (offer != null) {
                offer.teleport(s.offset(0.0, 1.25 + Math.sin(t * 0.18) * 0.14, 0.0));
                rotateItem(offer, t * 0.12f, 0.85f);
            }
            if (emerald != null) {
                emerald.teleport(s.offset(Math.cos(angle) * 0.65, 1.15, Math.sin(angle) * 0.65));
                rotateItem(emerald, t * 0.16f, 0.72f);
            }
            if (diamond != null) {
                diamond.teleport(s.offset(Math.cos(angle + Math.PI) * 0.65, 1.15, Math.sin(angle + Math.PI) * 0.65));
                rotateItem(diamond, t * 0.16f, 0.72f);
            }
        }
    }

    private void initClansSiege(Player player, DioramaSession s) {
        BlockData obsidian = Material.OBSIDIAN.createBlockData();
        spawnBlock(player, s, "wall_l", s.offset(-0.55, 0.1, -0.35), obsidian, 0.48f);
        spawnBlock(player, s, "wall_c", s.offset(0.0, 0.1, -0.35), obsidian, 0.48f);
        spawnBlock(player, s, "wall_r", s.offset(0.55, 0.1, -0.35), obsidian, 0.48f);
        spawnBlock(player, s, "wall_top", s.offset(0.0, 0.58, -0.35), obsidian, 0.48f);

        spawnBlock(player, s, "coffer", s.offset(-0.35, 0.1, 0.55), Material.CHEST.createBlockData(), 0.42f);
        spawnItem(player, s, "trophy", s.offset(0.35, 0.62, 0.55), glowingItem(Material.DRAGON_HEAD), 0.65f);
        spawnItem(player, s, "charge", s.offset(0.0, 0.85, -1.25), glowingItem(Material.TNT), 0.78f);

        spawnText(player, s, "label", s.offset(0.0, 2.35, 0.0),
                Component.text("⚔ CARGA DE CERCO ATIVADA\n", TextColor.color(0xEF4444))
                        .append(Component.text("DM urgente Discord · 3 min preparo p/ canhões", TextColor.color(0xF5B349))));
        player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.85f, 0.95f);
    }

    private void tickClansSiege(Player player, DioramaSession s) {
        int t = s.tick;
        ItemDisplay charge = s.item("charge");
        ItemDisplay trophy = s.item("trophy");

        if (trophy != null && t < 130) {
            rotateItem(trophy, t * 0.08f, 0.65f);
        }

        if (t < 35) {
            if (charge != null) {
                float pulse = 0.76f + (float) Math.sin(t * 0.55) * 0.1f;
                rotateItem(charge, t * 0.15f, pulse);
            }
            if (t % 5 == 0) {
                Particle.DustOptions red = new Particle.DustOptions(Color.fromRGB(0xEF4444), 1.25f);
                player.spawnParticle(Particle.DUST, s.offset(0.0, 0.85, -1.25), 8, 0.25, 0.25, 0.25, 0, red);
            }
            return;
        }

        if (t == 35) {
            if (charge != null) charge.remove();
            spawnItem(player, s, "projectile", s.offset(0.0, 1.35, -1.65), new ItemStack(Material.TNT), 0.55f);
        }

        if (t >= 35 && t <= 130) {
            int local = (t - 35) % 19;
            int hitNumber = (t - 35) / 19 + 1;
            ItemDisplay proj = s.item("projectile");
            if (proj != null && hitNumber <= 5) {
                double p = local / 18.0;
                double arcY = 0.55 + Math.sin(p * Math.PI) * 1.05;
                double pz = -1.65 + p * 1.25;
                proj.teleport(s.offset(0.0, arcY, pz));
                rotateItem(proj, t * 0.25f, 0.52f);
            }
            if (local == 18 && hitNumber <= 5) {
                Location impact = s.offset(0.0, 0.55, -0.35);
                player.spawnParticle(Particle.EXPLOSION, impact, 1, 0, 0, 0, 0);
                player.spawnParticle(Particle.LAVA, impact, 8, 0.3, 0.25, 0.3, 0.02);
                player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.42f, 1.15f + hitNumber * 0.05f);

                if (hitNumber < 5) {
                    updateText(s, "label", Component.text("💥 CERCO ATIVO (30 min)\n", TextColor.color(0xEF4444))
                            .append(Component.text("Obsidiana resistindo: " + hitNumber + "/5 TNTs", TextColor.color(0xF5B349))));
                } else {
                    if (proj != null) proj.remove();
                    removeEntities(s, "wall_l", "wall_c", "wall_r", "wall_top");
                    player.spawnParticle(Particle.BLOCK, impact, 36, 0.55, 0.4, 0.3, Material.OBSIDIAN.createBlockData());
                    player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_DESTROY, 0.45f, 1.0f);
                    player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.65f, 1.15f);
                    updateText(s, "label", Component.text("🏆 BRECHA ABERTA (5/5 TNTs)!\n", TextColor.color(0x4ADE80))
                            .append(Component.text("Saque real · Roubo de Troféus · 12h Escudo", NamedTextColor.GRAY)));
                }
            }
            return;
        }

        if (trophy != null) {
            double lift = Math.min(1.0, (t - 130) / 30.0);
            trophy.teleport(s.offset(0.35 * (1.0 - lift), 0.62 + lift * 0.95 + Math.sin(t * 0.2) * 0.08, 0.55 * (1.0 - lift)));
            rotateItem(trophy, t * 0.16f, 0.82f);
            if (t % 4 == 0) {
                player.spawnParticle(Particle.TOTEM_OF_UNDYING, trophy.getLocation(), 5, 0.25, 0.25, 0.25, 0.04);
            }
        }
    }

    private void initBossesPlus(Player player, DioramaSession s) {
        List<ItemStack> relics = plus.showcaseRelics();
        spawnItem(player, s, "essence", s.offset(0.0, 1.15, 0.0), plus.essence(1), 1.05f);
        for (int i = 0; i < relics.size(); i++) {
            double angle = (i * Math.PI * 0.5);
            spawnItem(player, s, "relic_" + i,
                    s.offset(Math.cos(angle) * 1.3, 1.05, Math.sin(angle) * 1.3),
                    relics.get(i), 0.95f);
        }
        spawnText(player, s, "label", s.offset(0.0, 2.35, 0.0),
                Component.text("✦ 4 GRANDES BOSSES & RELÍQUIAS\n", TextColor.color(0xC084FC))
                        .append(Component.text("Wither · Machado do Guardião + Troféu", NamedTextColor.GRAY)));
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.85f, 1.15f);
    }

    private void tickBossesPlus(Player player, DioramaSession s) {
        int t = s.tick;
        ItemDisplay essence = s.item("essence");
        if (essence != null) {
            essence.teleport(s.offset(0.0, 1.15 + Math.sin(t * 0.16) * 0.14, 0.0));
            rotateItem(essence, -t * 0.14f, 1.05f);
        }
        for (int i = 0; i < 4; i++) {
            ItemDisplay relic = s.item("relic_" + i);
            if (relic == null) continue;
            double angle = t * 0.065 + (i * Math.PI * 0.5);
            relic.teleport(s.offset(Math.cos(angle) * 1.3, 1.05 + Math.sin(t * 0.12 + i) * 0.16, Math.sin(angle) * 1.3));
            rotateItem(relic, (float) angle + t * 0.04f, 0.95f);
        }

        if (t == 35) {
            updateText(s, "label", Component.text("✦ 4 GRANDES BOSSES & RELÍQUIAS\n", TextColor.color(0xC084FC))
                    .append(Component.text("Ender Dragon · Peitoral Sentinela + Troféu", NamedTextColor.GRAY)));
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.65f, 1.25f);
        } else if (t == 70) {
            updateText(s, "label", Component.text("✦ 4 GRANDES BOSSES & RELÍQUIAS\n", TextColor.color(0x38BDF8))
                    .append(Component.text("Elder Guardian · Tridente das Marés (Ritual)", NamedTextColor.GRAY)));
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.65f, 1.35f);
        } else if (t == 105) {
            updateText(s, "label", Component.text("✦ 4 GRANDES BOSSES & RELÍQUIAS\n", TextColor.color(0x2DD4BF))
                    .append(Component.text("Warden · Botas do Eco Silencioso · /mods itens", NamedTextColor.GRAY)));
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.65f, 1.45f);
        }

        if (t % 5 == 0) {
            Particle theme = switch (t / 35) {
                case 0 -> Particle.SOUL_FIRE_FLAME;
                case 1 -> Particle.PORTAL;
                case 2 -> Particle.NAUTILUS;
                default -> Particle.SCULK_SOUL;
            };
            player.spawnParticle(theme, s.offset(0.0, 1.1, 0.0), 4, 0.9, 0.4, 0.9, 0.02);
        }
    }

    private void initCrownSupporter(Player player, DioramaSession s) {
        spawnItem(player, s, "crown", s.offset(-0.65, 1.25, 0.0), glowingItem(Material.GOLDEN_HELMET), 0.95f);
        spawnItem(player, s, "star", s.offset(0.65, 1.25, 0.0), glowingItem(Material.NETHER_STAR), 0.9f);
        spawnText(player, s, "label", s.offset(0.0, 2.25, 0.0),
                Component.text("👑 COROA & ✨ APOIADOR (0% P2W)\n", TextColor.color(0xFACC15))
                        .append(Component.text("Preview vivo de bordas coloridas + /fly seguro", NamedTextColor.GRAY)));
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.75f, 1.3f);
    }

    private void tickCrownSupporter(Player player, DioramaSession s) {
        int t = s.tick;
        ItemDisplay crown = s.item("crown");
        ItemDisplay star = s.item("star");
        if (crown != null) {
            crown.teleport(s.offset(-0.65, 1.25 + Math.sin(t * 0.14) * 0.14, 0.0));
            rotateItem(crown, t * 0.1f, 0.95f);
        }
        if (star != null) {
            star.teleport(s.offset(0.65, 1.25 - Math.sin(t * 0.14) * 0.14, 0.0));
            rotateItem(star, -t * 0.12f, 0.9f);
        }
        if (t % 2 == 0) {
            int rgb = BORDER_PREVIEW_COLORS[(t / 20) % BORDER_PREVIEW_COLORS.length];
            Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(rgb), 1.05f);
            Location center = player.getLocation();
            for (int i = 0; i < 8; i++) {
                double a = t * 0.12 + (i * Math.PI * 0.25);
                player.spawnParticle(Particle.DUST,
                        center.getX() + Math.cos(a) * 1.75,
                        center.getY() + 0.22,
                        center.getZ() + Math.sin(a) * 1.75,
                        1, 0, 0, 0, 0, dust);
            }
        }
    }

    private void drawMiniBoxBorder(Player player, DioramaSession s, double halfW, double halfD, Color color) {
        Particle.DustOptions dust = new Particle.DustOptions(color, 0.9f);
        for (int i = -4; i <= 4; i++) {
            double f = i / 4.0;
            for (double y : new double[]{0.2, 0.95}) {
                player.spawnParticle(Particle.DUST, s.offset(f * halfW, y, -halfD), 1, 0, 0, 0, 0, dust);
                player.spawnParticle(Particle.DUST, s.offset(f * halfW, y, halfD), 1, 0, 0, 0, 0, dust);
                player.spawnParticle(Particle.DUST, s.offset(-halfW, y, f * halfD), 1, 0, 0, 0, 0, dust);
                player.spawnParticle(Particle.DUST, s.offset(halfW, y, f * halfD), 1, 0, 0, 0, 0, dust);
            }
        }
    }

    private void spawnBlock(Player player, DioramaSession s, String name, Location loc, BlockData data, float scale) {
        BlockDisplay spawned = loc.getWorld().spawn(loc, BlockDisplay.class, display -> {
            display.setVisibleByDefault(false);
            display.setPersistent(false);
            display.getPersistentDataContainer().set(dioramaKey, PersistentDataType.STRING, player.getUniqueId().toString());
            display.setBlock(data);
            display.setViewRange(2.5f);
            display.setTransformation(new Transformation(
                    new Vector3f(-scale * 0.5f, 0f, -scale * 0.5f), new AxisAngle4f(),
                    new Vector3f(scale, scale, scale), new AxisAngle4f()));
        });
        player.showEntity(plugin, spawned);
        s.entities.put(name, spawned);
    }

    private void spawnItem(Player player, DioramaSession s, String name, Location loc, ItemStack stack, float scale) {
        ItemDisplay spawned = loc.getWorld().spawn(loc, ItemDisplay.class, display -> {
            display.setVisibleByDefault(false);
            display.setPersistent(false);
            display.getPersistentDataContainer().set(dioramaKey, PersistentDataType.STRING, player.getUniqueId().toString());
            display.setItemStack(stack);
            display.setViewRange(2.5f);
            display.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f), new AxisAngle4f(),
                    new Vector3f(scale, scale, scale), new AxisAngle4f()));
        });
        player.showEntity(plugin, spawned);
        s.entities.put(name, spawned);
    }

    private void spawnText(Player player, DioramaSession s, String name, Location loc, Component text) {
        TextDisplay spawned = loc.getWorld().spawn(loc, TextDisplay.class, display -> {
            display.setVisibleByDefault(false);
            display.setPersistent(false);
            display.getPersistentDataContainer().set(dioramaKey, PersistentDataType.STRING, player.getUniqueId().toString());
            display.text(text);
            display.setBillboard(Display.Billboard.CENTER);
            display.setShadowed(true);
            display.setSeeThrough(true);
            display.setLineWidth(250);
            display.setViewRange(2.5f);
            display.setBackgroundColor(Color.fromARGB(210, 11, 18, 15));
            display.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f), new AxisAngle4f(),
                    new Vector3f(1.05f, 1.05f, 1.05f), new AxisAngle4f()));
        });
        player.showEntity(plugin, spawned);
        s.entities.put(name, spawned);
    }

    private void updateText(DioramaSession s, String name, Component text) {
        Entity entity = s.entities.get(name);
        if (entity instanceof TextDisplay display && display.isValid()) {
            display.text(text);
        }
    }

    private void rotateItem(ItemDisplay display, float angleY, float scale) {
        if (!display.isValid()) return;
        display.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f),
                new AxisAngle4f(angleY, 0f, 1f, 0f),
                new Vector3f(scale, scale, scale),
                new AxisAngle4f()));
    }

    private void removeEntities(DioramaSession s, String... names) {
        for (String name : names) {
            Entity entity = s.entities.remove(name);
            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }
    }

    private ItemStack glowingItem(Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setEnchantmentGlintOverride(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static final class DioramaSession {
        private final TutorialChapter chapter;
        private final Location anchor;
        private final double fx, fz, rx, rz;
        private final int duration;
        private final Map<String, Entity> entities = new HashMap<>();
        private int tick;

        private DioramaSession(TutorialChapter chapter, Location anchor,
                               double fx, double fz, double rx, double rz, int duration) {
            this.chapter = chapter;
            this.anchor = anchor;
            this.fx = fx;
            this.fz = fz;
            this.rx = rx;
            this.rz = rz;
            this.duration = duration;
        }

        private Location offset(double right, double up, double forward) {
            return new Location(
                    anchor.getWorld(),
                    anchor.getX() + rx * right + fx * forward,
                    anchor.getY() + up,
                    anchor.getZ() + rz * right + fz * forward
            );
        }

        private ItemDisplay item(String name) {
            Entity entity = entities.get(name);
            return (entity instanceof ItemDisplay display && display.isValid()) ? display : null;
        }

        private void cleanup() {
            for (Entity entity : entities.values()) {
                if (entity != null && entity.isValid()) {
                    entity.remove();
                }
            }
            entities.clear();
        }
    }
}
