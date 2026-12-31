package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.DiscordBridge;
import dev.nemeton.integration.RegionGateway;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

public final class SiegeService {
    private final ServerState state;
    private final NemetonRepository repository;
    private final RegionGateway regions;
    private final ClaimService claims;
    private final DiscordBridge discord;
    private final Settings settings;
    private AllianceService alliances;
    private CrownService crown;
    private java.util.function.Consumer<Clan> clanVisualRefreshHook = ignored -> {};
    private final SiegeBlastTracker blastTracker = new SiegeBlastTracker();
    private final Map<UUID, Set<Long>> announcedMarks = new HashMap<>();

    public SiegeService(ServerState state, NemetonRepository repository, RegionGateway regions,
                        ClaimService claims, DiscordBridge discord, Settings settings) {
        this.state = state;
        this.repository = repository;
        this.regions = regions;
        this.claims = claims;
        this.discord = discord;
        this.settings = settings;
    }

    public void setAllianceService(AllianceService alliances) {
        this.alliances = alliances;
    }

    public void setCrownService(CrownService crown) {
        this.crown = crown;
    }

    public void setClanVisualRefreshHook(java.util.function.Consumer<Clan> hook) {
        this.clanVisualRefreshHook = Objects.requireNonNull(hook);
    }

    public Siege declare(Player attacker, Location origin) {
        Settings.SiegeConfig cfg = settings.siege();
        if (!cfg.enabled()) {
            throw new IllegalArgumentException("O sistema de cercos está temporariamente desativado.");
        }
        Clan defender = claims.findNearestClanWithin(origin, cfg.activationRadiusBlocks())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Aproxime-se a até " + cfg.activationRadiusBlocks() + " blocos de um território de Clã para ativar a Carga de Cerco."));
        if (defender.contains(attacker.getUniqueId())) {
            throw new IllegalArgumentException("Você não pode cercar o seu próprio clã.");
        }
        Optional<Clan> attackerClan = state.clanOf(attacker.getUniqueId());
        if (attackerClan.isPresent() && alliances != null && alliances.blocksRaid(attackerClan.get().id(), defender.id())) {
            throw new IllegalArgumentException("Clãs aliados ou em trégua não podem se cercar.");
        }
        if (state.openSiegeForClan(defender.id()).isPresent()) {
            throw new IllegalArgumentException("O clã [" + defender.tag() + "] já está sob cerco.");
        }
        if (state.activeRaidForClan(defender.id()).filter(r -> r.state() == RaidState.ACTIVE).isPresent()) {
            throw new IllegalArgumentException("O clã [" + defender.tag() + "] já está em raid ativa.");
        }
        Instant now = Instant.now();
        if (state.hasSiegeShield(defender.id(), now)) {
            Instant until = state.siegeShieldUntil(defender.id()).orElse(now);
            long mins = Math.max(1L, Duration.between(now, until).toMinutes());
            long hours = mins / 60;
            long remMins = mins % 60;
            throw new IllegalArgumentException("O clã [" + defender.tag() + "] está sob escudo pós-cerco por mais "
                    + (hours > 0 ? hours + "h " + remMins + "min" : remMins + "min") + ".");
        }

        Instant activeAt = now.plus(cfg.prepDuration());
        Instant endsAt = activeAt.plus(cfg.activeDuration());
        Instant shieldUntil = endsAt.plus(cfg.shieldDuration());
        Siege siege = new Siege(
                UUID.randomUUID(),
                defender.id(),
                attacker.getUniqueId(),
                attacker.getName(),
                attackerClan.map(Clan::id).orElse(null),
                SiegeState.PREPARING,
                origin.getWorld().getName(),
                origin.getBlockX(),
                origin.getBlockY(),
                origin.getBlockZ(),
                now,
                activeAt,
                endsAt,
                shieldUntil,
                0,
                0);

        repository.insertSiege(siege);
        state.addSiege(siege);

        String attackerLabel = attackerClan
                .map(c -> attacker.getName() + " [" + c.tag() + "]")
                .orElse(attacker.getName() + " (Solo)");

        discord.alertSiegeDeclared(defender, attackerLabel, siege.originX(), siege.originZ(),
                cfg.prepDuration().getSeconds(), cfg.activeDuration().toMinutes());

        notifyClanOnline(defender,
                "§c§lCERCO DECLARADO!",
                "§e" + attackerLabel + " atacou perto de " + siege.originX() + ", " + siege.originZ() + " (" + (cfg.prepDuration().getSeconds() / 60) + " min de preparo)",
                Sound.ENTITY_WITHER_SPAWN);

        Bukkit.broadcast(Component.text("⚔ ", NamedTextColor.RED)
                .append(Component.text(attackerLabel, NamedTextColor.GOLD))
                .append(Component.text(" ativou uma Carga de Cerco contra ", NamedTextColor.GRAY))
                .append(Component.text("[" + defender.tag() + "] " + defender.name(), NamedTextColor.RED))
                .append(Component.text("! Invasão libera em " + (cfg.prepDuration().getSeconds() / 60) + " minutos.", NamedTextColor.GRAY)));

        origin.getWorld().playSound(origin, Sound.ENTITY_WITHER_SPAWN, 1.4f, 0.85f);
        origin.getWorld().spawnParticle(Particle.FLAME, origin.clone().add(0, 1.0, 0), 40, 0.8, 0.8, 0.8, 0.05);
        return siege;
    }

    public void tick() {
        Instant now = Instant.now();
        for (Siege siege : new ArrayList<>(state.sieges())) {
            if (siege.state().terminal()) continue;
            Clan defender = state.clan(siege.defenderClanId()).orElse(null);
            if (defender == null) {
                siege.cancel();
                repository.saveSiege(siege);
                blastTracker.clear(siege.id());
                announcedMarks.remove(siege.id());
                continue;
            }
            if (siege.state() == SiegeState.PREPARING) {
                long left = siege.secondsUntilActive(now);
                if (left <= 0) {
                    beginActiveSiege(siege, defender);
                } else {
                    announceCountdown(siege, defender, left);
                }
            } else if (siege.state() == SiegeState.ACTIVE) {
                if (siege.secondsUntilEnd(now) <= 0) {
                    completeSiege(siege, defender);
                }
            }
        }
    }

    public void recoverOnStartup() {
        Instant now = Instant.now();
        for (Siege siege : new ArrayList<>(state.sieges())) {
            if (siege.state().terminal()) continue;
            Clan defender = state.clan(siege.defenderClanId()).orElse(null);
            if (defender == null) {
                siege.cancel();
                repository.saveSiege(siege);
                continue;
            }
            if (siege.endsAt().isBefore(now) || siege.endsAt().equals(now)) {
                completeSiege(siege, defender);
            } else if (siege.state() == SiegeState.ACTIVE || !siege.activeAt().isAfter(now)) {
                if (siege.state() == SiegeState.PREPARING) {
                    siege.activate();
                    repository.saveSiege(siege);
                }
                regions.createSiegeOverlay(siege.id(), defender.claimAreas());
            }
        }
    }

    public void handleReinforcedBlast(Siege siege, Location center, int radius) {
        if (siege.state() != SiegeState.ACTIVE || center.getWorld() == null) return;
        Clan defender = state.clan(siege.defenderClanId()).orElse(null);
        if (defender == null) return;
        Settings.SiegeConfig cfg = settings.siege();
        World world = center.getWorld();
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();
        double radiusSq = (radius + 0.5) * (radius + 0.5);

        boolean breachedAny = false;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > radiusSq) continue;
                    Block block = world.getBlockAt(cx + dx, cy + dy, cz + dz);
                    int threshold = reinforcedThreshold(block.getType(), cfg);
                    if (threshold <= 0) continue;
                    if (!defender.containsBlock(world.getName(), block.getX(), block.getZ())) continue;
                    if (state.sanctuaryOwnerAt(block.getLocation()).isPresent() || claims.isHub(block.getLocation())) continue;

                    SiegeBlastTracker.BlockKey key = new SiegeBlastTracker.BlockKey(world.getName(), block.getX(), block.getY(), block.getZ());
                    SiegeBlastTracker.HitResult result = blastTracker.recordHit(siege.id(), key, threshold);
                    Location fxLoc = block.getLocation().add(0.5, 0.5, 0.5);
                    if (result.broken()) {
                        block.setType(Material.AIR, true);
                        world.spawnParticle(Particle.EXPLOSION, fxLoc, 2, 0.2, 0.2, 0.2, 0);
                        world.playSound(fxLoc, Sound.BLOCK_ANVIL_BREAK, 0.9f, 0.8f);
                        siege.recordBreach();
                        breachedAny = true;
                    } else {
                        world.spawnParticle(Particle.SMOKE, fxLoc, 10, 0.35, 0.35, 0.35, 0.02);
                        world.playSound(fxLoc, Sound.BLOCK_STONE_HIT, 0.8f, 0.7f);
                        notifyNearbyActionBar(fxLoc, "§eBloco reforçado danificado: §c" + result.hits() + "/" + result.threshold() + " TNTs");
                    }
                }
            }
        }
        if (breachedAny) {
            repository.saveSiege(siege);
        }
    }

    public void lootCoffer(Siege siege, Player attacker) {
        if (siege.state() != SiegeState.ACTIVE) {
            throw new IllegalArgumentException("O cerco ainda está em preparo. Aguarde a liberação.");
        }
        Clan defender = state.clan(siege.defenderClanId())
                .orElseThrow(() -> new IllegalArgumentException("Clã defensor não encontrado."));
        if (defender.contains(attacker.getUniqueId())) {
            throw new IllegalArgumentException("Defensores não saqueiam o próprio cofre.");
        }
        if (siege.cofferLooted() > 0) {
            throw new IllegalArgumentException("O cofre deste clã já foi saqueado neste cerco.");
        }
        int available = defender.cofferDiamonds();
        if (available <= 0) {
            throw new IllegalArgumentException("O cofre do clã [" + defender.tag() + "] está vazio.");
        }
        int percent = Math.max(1, Math.min(100, settings.siege().cofferLootPercent()));
        int toLoot = Math.max(1, (int) Math.ceil(available * (percent / 100.0)));
        int withdrawn = repository.withdrawCofferForSiege(defender.id(), toLoot);
        if (withdrawn <= 0) {
            throw new IllegalArgumentException("Não foi possível sacar o cofre neste momento.");
        }
        defender.withdraw(withdrawn);
        siege.recordCofferLoot(withdrawn);
        repository.saveSiege(siege);
        clanVisualRefreshHook.accept(defender);

        ItemStack stack = new ItemStack(Material.DIAMOND, withdrawn);
        attacker.getInventory().addItem(stack).values()
                .forEach(left -> attacker.getWorld().dropItemNaturally(attacker.getLocation(), left));
        attacker.playSound(attacker.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.1f);
        attacker.sendMessage("§aVocê saqueou §b" + withdrawn + " diamantes §ado cofre de [" + defender.tag() + "]!");

        discord.alertSiegeUpdate(defender,
                "💎 **COFRE SAQUEADO!** **" + attacker.getName() + "** levou **" + withdrawn + " diamantes** do cofre do clã!",
                "💎 **" + attacker.getName() + "** saqueou **" + withdrawn + " diamantes** do cofre de **[" + defender.tag() + "]** durante o cerco!",
                true);
        notifyClanOnline(defender, "§cCOFRE SAQUEADO!", "§e" + attacker.getName() + " roubou " + withdrawn + " diamantes!", Sound.ENTITY_ENDER_DRAGON_GROWL);
    }

    public List<String> statusLines(Player player) {
        Instant now = Instant.now();
        List<String> lines = new ArrayList<>();
        List<Siege> open = state.sieges().stream().filter(s -> !s.state().terminal()).toList();
        if (open.isEmpty()) {
            lines.add("§7Nenhum cerco ativo no momento.");
        } else {
            lines.add("§6§lCercos em andamento:");
            for (Siege siege : open) {
                String tag = state.clan(siege.defenderClanId()).map(Clan::tag).orElse("?");
                if (siege.state() == SiegeState.PREPARING) {
                    lines.add("§e• [" + tag + "] §7em preparo — libera em §c" + formatDuration(siege.secondsUntilActive(now)) + " §7(por " + siege.attackerName() + ")");
                } else {
                    lines.add("§c• [" + tag + "] §fCERCO ATIVO §7— resta §e" + formatDuration(siege.secondsUntilEnd(now)) + " §7(brechas reforçadas: " + siege.breaches() + ")");
                }
            }
        }
        state.clanOf(player.getUniqueId()).ifPresent(clan -> {
            if (state.hasSiegeShield(clan.id(), now)) {
                long left = Duration.between(now, state.siegeShieldUntil(clan.id()).orElse(now)).getSeconds();
                lines.add("§aEscudo do seu clã [" + clan.tag() + "]: §fativo por mais " + formatDuration(left) + ".");
            } else {
                lines.add("§7Seu clã [" + clan.tag() + "] está sem escudo pós-cerco (vulnerável a Carga de Cerco).");
            }
        });
        return lines;
    }

    private void beginActiveSiege(Siege siege, Clan defender) {
        siege.activate();
        repository.saveSiege(siege);
        regions.createSiegeOverlay(siege.id(), defender.claimAreas());
        announcedMarks.remove(siege.id());

        discord.alertSiegeUpdate(defender,
                "🔥 **O CERCO COMEÇOU!** Explosões TNT (Obsidiana = " + settings.siege().obsidianHits() + " TNTs) e saque de baús/cofre estão LIBERADOS por **"
                        + settings.siege().activeDuration().toMinutes() + " minutos**!",
                "🔥 **CERCO ATIVO** contra **[" + defender.tag() + "] " + defender.name() + "**! Explosões e saque liberados por "
                        + settings.siege().activeDuration().toMinutes() + " minutos.",
                true);

        notifyClanOnline(defender,
                "§4§lCERCO INICIADO!",
                "§eTNT e saque liberados por " + settings.siege().activeDuration().toMinutes() + " minutos!",
                Sound.EVENT_RAID_HORN);
        Bukkit.broadcast(Component.text("🔥 Cerco ATIVO contra [" + defender.tag() + "] " + defender.name() + "!", NamedTextColor.RED));
    }

    private void completeSiege(Siege siege, Clan defender) {
        siege.complete();
        repository.saveSiege(siege);
        regions.removeSiegeOverlay(siege.id(), defender.claimAreas());
        blastTracker.clear(siege.id());
        announcedMarks.remove(siege.id());

        Instant shieldUntil = Instant.now().plus(settings.siege().shieldDuration());
        repository.saveSiegeShield(defender.id(), shieldUntil);
        state.setSiegeShield(defender.id(), shieldUntil);

        String crownOutcome = "";
        if (crown != null) {
            if (siege.cofferLooted() > 0 || siege.breaches() > 0) {
                if (siege.attackerClanId() != null) {
                    crown.awardSiegeWin(siege.attackerClanId());
                    crownOutcome = " | 👑 +" + settings.events().crown().siegeWinPoints() + " pts de cerco para os invasores";
                }
            } else {
                crown.awardSiegeDefense(defender.id());
                crownOutcome = " | 👑 +" + settings.events().crown().siegeDefensePoints() + " pts de defesa para [" + defender.tag() + "]";
            }
        }

        discord.alertSiegeUpdate(defender,
                "🛡️ **Cerco encerrado!** O clã **[" + defender.tag() + "]** agora possui escudo de **"
                        + settings.siege().shieldDuration().toHours() + "h** contra novos cercos. (Brechas reforçadas: "
                        + siege.breaches() + " | Cofre saqueado: " + siege.cofferLooted() + "♦" + crownOutcome + ")",
                "🛡️ Cerco contra **[" + defender.tag() + "]** encerrado — escudo de "
                        + settings.siege().shieldDuration().toHours() + "h ativado." + crownOutcome,
                false);
        notifyClanOnline(defender,
                "§aCERCO ENCERRADO",
                "§7Escudo pós-cerco ativo por " + settings.siege().shieldDuration().toHours() + " horas.",
                Sound.UI_TOAST_CHALLENGE_COMPLETE);
    }

    private void announceCountdown(Siege siege, Clan defender, long left) {
        long mark = left <= 10 ? 10 : left <= 30 ? 30 : left <= 60 ? 60 : -1;
        if (mark < 0) return;
        Set<Long> marks = announcedMarks.computeIfAbsent(siege.id(), ignored -> new HashSet<>());
        if (!marks.add(mark)) return;
        String msg = "§e⏳ Cerco contra §c[" + defender.tag() + "] §elibera em §c" + mark + "s§e!";
        for (UUID memberId : defender.members().keySet()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null) {
                member.sendMessage(msg);
                member.playSound(member.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.3f);
            }
        }
        Player attacker = Bukkit.getPlayer(siege.attackerId());
        if (attacker != null) {
            attacker.sendMessage(msg);
            attacker.playSound(attacker.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.3f);
        }
    }

    private int reinforcedThreshold(Material type, Settings.SiegeConfig cfg) {
        return switch (type) {
            case OBSIDIAN -> cfg.obsidianHits();
            case CRYING_OBSIDIAN, RESPAWN_ANCHOR -> cfg.cryingObsidianHits();
            default -> 0;
        };
    }

    private void notifyClanOnline(Clan clan, String title, String subtitle, Sound sound) {
        Title banner = Title.title(Component.text(title), Component.text(subtitle),
                Title.Times.times(Duration.ofMillis(250), Duration.ofSeconds(4), Duration.ofMillis(500)));
        for (UUID memberId : clan.members().keySet()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null) {
                member.showTitle(banner);
                member.sendMessage(title + " §7— " + subtitle);
                member.playSound(member.getLocation(), sound, 1.0f, 1.0f);
            }
        }
    }

    private void notifyNearbyActionBar(Location location, String message) {
        if (location.getWorld() == null) return;
        Component bar = Component.text(message);
        for (Player player : location.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(location) <= 2500) {
                player.sendActionBar(bar);
            }
        }
    }

    private static String formatDuration(long totalSeconds) {
        long safe = Math.max(0L, totalSeconds);
        long hours = safe / 3600;
        long minutes = (safe % 3600) / 60;
        long seconds = safe % 60;
        if (hours > 0) return hours + "h " + minutes + "min";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }
}
