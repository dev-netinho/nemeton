package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.BedrockForms;
import dev.nemeton.integration.DiscordBridge;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.npc.NPC;
import net.citizensnpcs.api.npc.NPCRegistry;
import net.citizensnpcs.trait.LookClose;
import net.citizensnpcs.trait.SkinTrait;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Instant;
import java.time.ZoneId;
import java.util.*;

public final class CrownService implements Listener, TabExecutor {
    private static final ZoneId ZONE = ZoneId.of("America/Belem");
    private static final String CHAMPION_NPC_ROLE = "nemeton-champion-slot";
    private static final int[][] STATUE_OFFSETS = {
            {-9, 26}, {-11, 27}, {-7, 27}, {-11, 25}, {-7, 25}
    };

    private final JavaPlugin plugin;
    private final Settings settings;
    private final ServerState state;
    private final NemetonRepository repository;
    private final DiscordBridge discord;
    private final NamespacedKey monumentKey;
    private volatile SeasonChampion reigningChampion;
    private java.util.function.Consumer<Player> visualRefreshHook;

    public CrownService(JavaPlugin plugin, Settings settings, ServerState state,
                        NemetonRepository repository, DiscordBridge discord) {
        this.plugin = plugin;
        this.settings = settings;
        this.state = state;
        this.repository = repository;
        this.discord = discord;
        this.monumentKey = new NamespacedKey(plugin, "crown_monument");
        this.reigningChampion = repository.latestSeasonChampion().orElse(null);
    }

    public String currentSeasonKey() { return CrownRules.seasonKey(Instant.now(), ZONE); }
    public BossType weeklyHighlightBoss() { return CrownRules.weeklyHighlightBoss(Instant.now(), ZONE); }
    public Optional<SeasonChampion> reigningChampion() { return Optional.ofNullable(reigningChampion); }
    public void setVisualRefreshHook(java.util.function.Consumer<Player> hook) { this.visualRefreshHook = hook; }
    public boolean isReigningChampion(UUID playerId) {
        SeasonChampion champion = reigningChampion;
        if (champion == null || champion.clanId() == null) return false;
        return state.clanOf(playerId).map(c -> c.id().equals(champion.clanId())).orElse(false);
    }

    public void awardTrophyPoints(UUID clanId, int points) {
        if (clanId == null || points <= 0) return;
        repository.addSeasonPoints(currentSeasonKey(), clanId, points, 0, 0, 0);
    }

    public int awardBossPoints(UUID clanId, BossType bossType) {
        if (clanId == null) return 0;
        Settings.CrownConfig cfg = settings.events().crown();
        int total = cfg.bossKillPoints();
        if (bossType == weeklyHighlightBoss()) {
            total += cfg.weeklyBossBonusPoints();
        }
        repository.addSeasonPoints(currentSeasonKey(), clanId, 0, total, 0, 0);
        return total;
    }

    public void awardSiegeWin(UUID attackerClanId) {
        if (attackerClanId == null) return;
        int pts = settings.events().crown().siegeWinPoints();
        if (pts > 0) repository.addSeasonPoints(currentSeasonKey(), attackerClanId, 0, 0, pts, 0);
    }

    public void awardSiegeDefense(UUID defenderClanId) {
        if (defenderClanId == null) return;
        int pts = settings.events().crown().siegeDefensePoints();
        if (pts > 0) repository.addSeasonPoints(currentSeasonKey(), defenderClanId, 0, 0, 0, pts);
    }

    public void awardTrophySteal(UUID thiefClanId) {
        if (thiefClanId == null) return;
        int pts = settings.events().crown().trophyStealPoints();
        if (pts > 0) repository.addSeasonPoints(currentSeasonKey(), thiefClanId, 0, 0, pts, 0);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(formatDiscordSummary().replace("**", ""));
            return true;
        }
        showRanking(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> applyChampionVisual(event.getPlayer()), 30L);
    }

    public void showRanking(Player player) {
        String season = currentSeasonKey();
        List<SeasonScore> ranked = CrownRules.rank(repository.seasonScores(season));
        BossType weekly = weeklyHighlightBoss();
        SeasonChampion champion = reigningChampion;

        if (BedrockForms.isBedrock(player)) {
            StringBuilder body = new StringBuilder();
            body.append("Temporada: ").append(season).append("\n");
            body.append("Destaque da Semana: ").append(weekly.displayName())
                    .append(" (+").append(settings.events().crown().bossKillPoints() + settings.events().crown().weeklyBossBonusPoints()).append(" pts)\n");
            if (champion != null) {
                body.append("Campeão Atual (").append(champion.seasonKey()).append("): [")
                        .append(champion.clanTag()).append("] ").append(champion.clanName())
                        .append(" (").append(champion.totalPoints()).append(" pts)\n");
            }
            body.append("\nTop Clãs do Mês:\n");
            if (ranked.isEmpty()) {
                body.append("Nenhum clã pontuou ainda nesta temporada.\n");
            } else {
                int pos = 1;
                for (SeasonScore score : ranked.stream().limit(10).toList()) {
                    Clan clan = state.clan(score.clanId()).orElse(null);
                    String label = clan == null ? "Clã" : "[" + clan.tag() + "] " + clan.name();
                    body.append(pos++).append(". ").append(label).append(" — ").append(score.totalPoints()).append(" pts")
                            .append(" (T:").append(score.trophyPoints())
                            .append(" B:").append(score.bossPoints())
                            .append(" C:").append(score.siegePoints())
                            .append(" D:").append(score.defensePoints()).append(")\n");
                }
            }
            body.append("\nComo pontuar: Troféus físicos colocados no claim do Clã (+")
                    .append(settings.events().crown().trophyPointsPerHour())
                    .append(" pts/h), Bosses, Cercos e Defesas.");
            if (BedrockForms.sendSimple(plugin, player, "👑 Coroa da Clareira", body.toString(), ignored -> {}, "Fechar")) {
                return;
            }
        }

        player.sendMessage("§8§m                                                ");
        player.sendMessage("§6§l👑 COROA DA CLAREIRA §e(" + season + ")");
        player.sendMessage("§dDestaque da Semana: §f" + weekly.displayName() + " §7(+"
                + (settings.events().crown().bossKillPoints() + settings.events().crown().weeklyBossBonusPoints()) + " pts ao derrotar)");
        if (champion != null) {
            player.sendMessage("§6Campeão Atual (" + champion.seasonKey() + "): §e[" + champion.clanTag() + "] "
                    + champion.clanName() + " §7(" + champion.totalPoints() + " pts)");
        }
        if (ranked.isEmpty()) {
            player.sendMessage("§7Nenhum clã pontuou ainda neste mês. Derrote Bosses, posicione Troféus ou vença Cercos!");
        } else {
            int pos = 1;
            for (SeasonScore score : ranked.stream().limit(10).toList()) {
                Clan clan = state.clan(score.clanId()).orElse(null);
                String name = clan == null ? score.clanId().toString().substring(0, 8) : "[" + clan.tag() + "] " + clan.name();
                String medal = pos == 1 ? "§6#1" : pos == 2 ? "§f#2" : pos == 3 ? "§c#3" : "§7#" + pos;
                player.sendMessage(medal + " §e" + name + " §f— §a" + score.totalPoints() + " pts §8(Troféus "
                        + score.trophyPoints() + " | Boss " + score.bossPoints()
                        + " | Cerco " + score.siegePoints() + " | Defesa " + score.defensePoints() + ")");
                pos++;
            }
        }
        state.clanOf(player.getUniqueId()).ifPresent(clan -> {
            int trophies = state.trophiesOfClan(clan.id()).size();
            player.sendMessage("§7Seu clã §f[" + clan.tag() + "]§7 possui §e" + trophies
                    + " Troféu(s) §7ativos na base (+" + (trophies * settings.events().crown().trophyPointsPerHour()) + " pts/h).");
        });
        player.sendMessage("§8§m                                                ");
    }

    public String formatDiscordSummary() {
        String season = currentSeasonKey();
        List<SeasonScore> ranked = CrownRules.rank(repository.seasonScores(season));
        BossType weekly = weeklyHighlightBoss();
        StringBuilder sb = new StringBuilder();
        sb.append("👑 **Coroa da Clareira — Temporada `").append(season).append("`**\n");
        sb.append("⭐ **Boss em Destaque da Semana:** **").append(weekly.displayName()).append("** (+")
                .append(settings.events().crown().bossKillPoints() + settings.events().crown().weeklyBossBonusPoints())
                .append(" pts)\n");
        if (reigningChampion != null) {
            sb.append("🏆 **Campeão Atual (`").append(reigningChampion.seasonKey()).append("`):** **[")
                    .append(reigningChampion.clanTag()).append("] ").append(reigningChampion.clanName())
                    .append("** (").append(reigningChampion.totalPoints()).append(" pts)\n");
        }
        sb.append("\n");
        if (ranked.isEmpty()) {
            sb.append("_Nenhum clã pontuou ainda neste mês._");
        } else {
            int pos = 1;
            for (SeasonScore score : ranked.stream().limit(10).toList()) {
                Clan clan = state.clan(score.clanId()).orElse(null);
                String name = clan == null ? "Clã" : "**[" + clan.tag() + "] " + clan.name() + "**";
                sb.append(pos++).append(". ").append(name).append(" — **").append(score.totalPoints())
                        .append(" pts** _(Troféus ").append(score.trophyPoints())
                        .append(" · Boss ").append(score.bossPoints())
                        .append(" · Cerco ").append(score.siegePoints())
                        .append(" · Defesa ").append(score.defensePoints()).append(")_\n");
            }
        }
        return sb.toString().trim();
    }

    public void announceWeeklyHighlight(BossType override) {
        BossType boss = override == null ? weeklyHighlightBoss() : override;
        int totalPts = settings.events().crown().bossKillPoints() + settings.events().crown().weeklyBossBonusPoints();
        String tip = switch (boss) {
            case WITHER -> "Invocação Vanilla (Areia das Almas + 3 Crânios). Dropa Coração Abissal + Troféu Abissal.";
            case ENDER_DRAGON -> "Re-invocável no End (4 Cristais do End). Dropa Coração do Fim + Troféu do Fim.";
            case ELDER_GUARDIAN -> "Re-invocável com Oferenda das Marés em altar 3×3 de Prismarino + Lanterna do Mar. Dropa Olho das Marés + Troféu das Marés.";
            case WARDEN -> "Re-invocável com Oferenda do Eco em altar 3×3 de Sculk + Shrieker/Sensor. Dropa Eco Profundo + Troféu do Eco.";
        };
        Bukkit.broadcast(Component.text("⭐ EVENTO SEMANAL — ", NamedTextColor.GOLD)
                .append(Component.text(boss.displayName(), NamedTextColor.LIGHT_PURPLE))
                .append(Component.text(" em destaque! Vale +" + totalPts + " pts na Coroa da Clareira (/coroa).", NamedTextColor.YELLOW)));
        Bukkit.broadcast(Component.text("§7" + tip));
        discord.alert("⭐ **EVENTO SEMANAL — " + boss.displayName().toUpperCase(Locale.ROOT) + " EM DESTAQUE!**\n"
                + "Derrote o **" + boss.displayName() + "** nesta semana para ganhar **+" + totalPts + " pontos** na **Coroa da Clareira** (`/coroa`) + Troféu físico colocável!\n"
                + "💡 " + tip);
    }

    public void checkMonthlyRollover() {
        String current = currentSeasonKey();
        String previous = CrownRules.previousSeasonKey(current);
        if (repository.findSeasonChampion(previous).isPresent()) return;
        List<SeasonScore> previousScores = CrownRules.rank(repository.seasonScores(previous));
        if (previousScores.isEmpty()) return;
        Bukkit.getScheduler().runTask(plugin, () -> closeSeason(previous));
    }

    public Optional<SeasonChampion> closeSeason(String seasonKey) {
        List<SeasonScore> ranked = CrownRules.rank(repository.seasonScores(seasonKey));
        if (ranked.isEmpty()) return Optional.empty();
        SeasonScore winnerScore = ranked.getFirst();
        Clan winner = state.clan(winnerScore.clanId()).orElse(null);
        if (winner == null) return Optional.empty();

        SeasonChampion previousChampion = reigningChampion;
        List<String> memberNames = collectChampionMemberNames(winner);
        SeasonChampion champion = new SeasonChampion(
                seasonKey, winner.id(), winner.name(), winner.tag(),
                winnerScore.totalPoints(), memberNames, Instant.now());
        repository.saveSeasonChampion(champion);
        this.reigningChampion = champion;

        if (previousChampion != null && previousChampion.clanId() != null) {
            state.clan(previousChampion.clanId()).ifPresent(this::clearChampionSuffixes);
        }
        applyChampionSuffixes(winner);
        Bukkit.getOnlinePlayers().forEach(this::applyChampionVisual);
        spawnChampionMonument();

        String membersList = String.join(", ", memberNames);
        Bukkit.broadcast(Component.text("👑 COROA DA CLAREIRA (" + seasonKey + ") — ", NamedTextColor.GOLD)
                .append(Component.text("[" + winner.tag() + "] " + winner.name(), NamedTextColor.YELLOW))
                .append(Component.text(" é o Clã Campeão do Mês com " + winnerScore.totalPoints() + " pontos!", NamedTextColor.GREEN)));
        discord.alert("👑 **CLÃ CAMPEÃO DO MÊS (`" + seasonKey + "`) — [" + winner.tag() + "] " + winner.name() + "!**\n"
                + "🏆 Pontuação final: **" + winnerScore.totalPoints() + " pts** (Troféus " + winnerScore.trophyPoints()
                + " · Bosses " + winnerScore.bossPoints() + " · Cercos " + winnerScore.siegePoints()
                + " · Defesas " + winnerScore.defensePoints() + ")\n"
                + "🎖️ Heróis imortalizados na Clareira: " + membersList);
        return Optional.of(champion);
    }

    public void spawnChampionMonument() {
        World world = Bukkit.getWorld(settings.hub().world());
        if (world == null) return;
        int cx = (int) Math.floor(settings.hub().centerX());
        int cz = (int) Math.floor(settings.hub().centerZ());
        int baseY = (int) Math.floor(settings.hub().y()) - 1;

        Location anchor = new Location(world, cx - 9.0, baseY + 1.0, cz + 26.0);
        world.getChunkAt(anchor).load();
        world.getNearbyEntities(anchor, 12, 12, 12).stream()
                .filter(e -> e.getPersistentDataContainer().has(monumentKey, PersistentDataType.STRING))
                .forEach(Entity::remove);

        clearMonumentCitizens();

        SeasonChampion champion = reigningChampion;
        if (champion == null) {
            spawnMonumentBanner(world, cx - 9.0 + 0.5, baseY + 4.2, cz + 26.0 + 0.5,
                    Component.text("👑 COROA DA CLAREIRA 👑\n", NamedTextColor.GOLD)
                            .append(Component.text("Disputa mensal aberta · Use /coroa", NamedTextColor.YELLOW)));
            return;
        }

        spawnMonumentBanner(world, cx - 9.0 + 0.5, baseY + 4.8, cz + 26.0 + 0.5,
                Component.text("👑 CAMPEÃO DO MÊS (" + champion.seasonKey() + ") 👑\n", NamedTextColor.GOLD)
                        .append(Component.text("[" + champion.clanTag() + "] " + champion.clanName(), NamedTextColor.YELLOW))
                        .append(Component.text("\n" + champion.totalPoints() + " pontos · /coroa", NamedTextColor.GREEN)));

        List<String> names = champion.memberNames();
        int count = Math.min(STATUE_OFFSETS.length, names.size());
        NPCRegistry registry = CitizensAPI.hasImplementation() ? CitizensAPI.getNPCRegistry() : null;
        for (int i = 0; i < count; i++) {
            int[] offset = STATUE_OFFSETS[i];
            Location loc = new Location(world, cx + offset[0] + 0.5, baseY + 1.0, cz + offset[1] + 0.5, -135.0f, 0.0f);
            world.getChunkAt(loc).load();
            String memberName = names.get(i);
            if (registry != null) {
                spawnChampionNpc(registry, loc, i, memberName, champion.clanTag());
            } else {
                spawnFallbackStatue(world, loc, memberName, champion.clanTag());
            }
        }
        if (registry != null) registry.saveToStore();
    }

    private void spawnChampionNpc(NPCRegistry registry, Location loc, int slot, String memberName, String tag) {
        NPC npc = registry.createNPC(EntityType.PLAYER, "§6👑 " + memberName);
        npc.data().setPersistent(CHAMPION_NPC_ROLE, slot);
        npc.setAlwaysUseNameHologram(true);
        npc.setProtected(true);
        npc.setUseMinecraftAI(false);
        LookClose look = npc.getOrAddTrait(LookClose.class);
        look.lookClose(true);
        look.setRange(8.0);
        look.setPerPlayer(true);
        try {
            String skinLookup = memberName.startsWith(".") ? memberName.substring(1) : memberName;
            if (!skinLookup.isBlank()) npc.getOrAddTrait(SkinTrait.class).setSkinName(skinLookup, false);
        } catch (Exception ignored) { }
        if (npc.spawn(loc) && npc.getEntity() instanceof LivingEntity living) {
            equipChampion(living.getEquipment(), slot == 0);
        }
    }

    private void spawnFallbackStatue(World world, Location loc, String memberName, String tag) {
        world.spawn(loc, ArmorStand.class, stand -> {
            stand.getPersistentDataContainer().set(monumentKey, PersistentDataType.STRING, "statue:" + memberName);
            stand.customName(Component.text("§6👑 [" + tag + "] " + memberName));
            stand.setCustomNameVisible(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setArms(true);
            stand.setBasePlate(true);
            equipChampion(stand.getEquipment(), false);
        });
    }

    private void clearMonumentCitizens() {
        if (!CitizensAPI.hasImplementation()) return;
        NPCRegistry registry = CitizensAPI.getNPCRegistry();
        if (registry == null) return;
        List<NPC> toRemove = new ArrayList<>();
        for (NPC npc : registry) {
            if (npc.data().has(CHAMPION_NPC_ROLE)) toRemove.add(npc);
        }
        toRemove.forEach(NPC::destroy);
    }

    private void spawnMonumentBanner(World world, double x, double y, double z, Component text) {
        world.spawn(new Location(world, x, y, z), TextDisplay.class, display -> {
            display.getPersistentDataContainer().set(monumentKey, PersistentDataType.STRING, "banner");
            display.text(text);
            display.setBillboard(Display.Billboard.CENTER);
            display.setShadowed(true);
            display.setSeeThrough(false);
            display.setViewRange(3.5f);
            display.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0), new AxisAngle4f(),
                    new Vector3f(1.5f, 1.5f, 1.5f), new AxisAngle4f()));
            display.setPersistent(true);
        });
    }

    private void equipChampion(EntityEquipment equipment, boolean leader) {
        if (equipment == null) return;
        equipment.setHelmet(trimmed(Material.GOLDEN_HELMET, TrimMaterial.DIAMOND, TrimPattern.EYE));
        equipment.setChestplate(trimmed(Material.DIAMOND_CHESTPLATE, TrimMaterial.GOLD, TrimPattern.WARD));
        equipment.setLeggings(trimmed(Material.DIAMOND_LEGGINGS, TrimMaterial.GOLD, TrimPattern.SILENCE));
        equipment.setBoots(trimmed(Material.DIAMOND_BOOTS, TrimMaterial.GOLD, TrimPattern.DUNE));
        equipment.setItemInMainHand(new ItemStack(leader ? Material.NETHERITE_SWORD : Material.DIAMOND_SWORD));
    }

    private ItemStack trimmed(Material material, TrimMaterial trimMaterial, TrimPattern pattern) {
        ItemStack stack = new ItemStack(material);
        if (stack.getItemMeta() instanceof ArmorMeta meta) {
            meta.setTrim(new ArmorTrim(trimMaterial, pattern));
            meta.setEnchantmentGlintOverride(true);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private void applyChampionVisual(Player player) {
        if (visualRefreshHook != null) {
            visualRefreshHook.accept(player);
            return;
        }
        if (isReigningChampion(player.getUniqueId())) {
            player.playerListName(Component.text("👑 ", NamedTextColor.GOLD)
                    .append(Component.text(player.getName(), NamedTextColor.YELLOW))
                    .append(Component.text(" [Campeão]", NamedTextColor.GOLD)));
            return;
        }
        player.playerListName(null);
    }

    private void applyChampionSuffixes(Clan clan) {
        if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) return;
        for (UUID memberId : clan.members().keySet()) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    "lp user " + memberId + " meta setsuffix 90 \" &6[Campeão]\"");
        }
    }

    private void clearChampionSuffixes(Clan clan) {
        if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) return;
        for (UUID memberId : clan.members().keySet()) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    "lp user " + memberId + " meta removesuffix 90");
        }
    }

    private List<String> collectChampionMemberNames(Clan clan) {
        List<UUID> ordered = new ArrayList<>();
        ordered.add(clan.owner());
        clan.members().entrySet().stream()
                .filter(e -> !e.getKey().equals(clan.owner()))
                .sorted(Comparator.comparing(e -> e.getValue().ordinal()))
                .map(Map.Entry::getKey)
                .forEach(ordered::add);
        List<String> names = new ArrayList<>();
        for (UUID id : ordered) {
            String name = Bukkit.getOfflinePlayer(id).getName();
            if (name != null && !name.isBlank()) names.add(name);
            else names.add(id.toString().substring(0, 8));
            if (names.size() >= 5) break;
        }
        return names;
    }
}
