package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.DiscordBridge;
import dev.nemeton.integration.RegionGateway;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.util.*;
import java.util.function.Consumer;

public final class AllianceService {
    private final ServerState state;
    private final NemetonRepository repository;
    private final ClanService clans;
    private final Settings settings;
    private final RegionGateway regions;
    private final DiscordBridge discord;
    private Consumer<Collection<UUID>> visualRefreshHook = ignored -> {};

    public AllianceService(ServerState state, NemetonRepository repository, ClanService clans, Settings settings, RegionGateway regions, DiscordBridge discord) {
        this.state = state;
        this.repository = repository;
        this.clans = clans;
        this.settings = settings;
        this.regions = regions;
        this.discord = discord;
    }

    public void setVisualRefreshHook(Consumer<Collection<UUID>> hook) {
        this.visualRefreshHook = Objects.requireNonNull(hook);
    }

    public Alliance requestOrAccept(Clan source, Clan target, UUID actor) {
        clans.requireManager(source, actor);
        if (source.id().equals(target.id())) throw new IllegalArgumentException("Aliança inválida.");
        ClanRules.ensureCanRequestAlliance(state.areEnemies(source.id(), target.id()));
        Alliance existing = state.alliance(source.id(), target.id()).orElse(null);
        if (existing != null && existing.status() == Alliance.Status.TRUCE
                && (existing.truceUntil() == null || !existing.truceUntil().isAfter(Instant.now()))) {
            state.removeAlliance(source.id(), target.id());
            repository.deleteAlliance(source.id(), target.id());
            existing = null;
        }
        if (existing == null) {
            Alliance pending = new Alliance(source.id(), target.id(), Alliance.Status.PENDING, false, null);
            state.putAlliance(pending);
            repository.saveAlliance(pending);
            discord.clanMessage(source, "🤝 Pedido de aliança enviado para **" + target.tag() + "**.");
            discord.clanMessage(target, "🤝 **" + source.tag() + "** quer uma aliança. Um líder ou vice-líder pode aceitar com `/clan aliar " + source.tag() + "`.");
            discord.leadersMessage("🤝 **" + source.tag() + "** propôs aliança com **" + target.tag() + "**.");
            notifyClanOnline(target, "§a🤝 O clã §f[" + source.tag() + "] " + source.name() + " §apropôs aliança! Use §f/clan aliar " + source.tag() + " §aou §f/clan§a.");
            return pending;
        }
        if (existing.status() == Alliance.Status.PENDING && existing.clanB().equals(source.id())) {
            Alliance active = new Alliance(existing.clanA(), existing.clanB(), Alliance.Status.ACTIVE, false, null);
            state.putAlliance(active);
            repository.saveAlliance(active);
            notifyPair(active, "🤝 Aliança firmada. Acesso a construções/baús continua separado e precisa ser liberado manualmente.");
            discord.alert("🤝 **" + tag(active.clanA()) + "** e **" + tag(active.clanB()) + "** firmaram uma aliança.");
            discord.leadersMessage("🤝 Aliança ativa entre **" + tag(active.clanA()) + "** e **" + tag(active.clanB()) + "**.");
            notifyClanOnline(source, "§a🤝 Aliança firmada com §f[" + target.tag() + "] " + target.name() + "§a!");
            notifyClanOnline(target, "§a🤝 Aliança firmada com §f[" + source.tag() + "] " + source.name() + "§a!");
            refreshPairVisuals(source, target);
            return active;
        }
        if (existing.status() == Alliance.Status.PENDING) {
            throw new IllegalArgumentException("Já existe um pedido de aliança aguardando resposta de [" + target.tag() + "].");
        }
        throw new IllegalArgumentException(existing.status() == Alliance.Status.ACTIVE
                ? "Os clãs já são aliados."
                : "Ainda existe uma trégua entre os clãs.");
    }

    public Alliance breakAlliance(Clan source, Clan target, UUID actor) {
        clans.requireManager(source, actor);
        Alliance existing = state.alliance(source.id(), target.id())
                .orElseThrow(() -> new IllegalArgumentException("Não existe aliança."));
        if (existing.status() == Alliance.Status.PENDING) {
            state.removeAlliance(source.id(), target.id());
            repository.deleteAlliance(source.id(), target.id());
            notifyClanOnline(source, "§ePedido de aliança com §f[" + target.tag() + "] §ecancelado.");
            notifyClanOnline(target, "§ePedido de aliança com §f[" + source.tag() + "] §ecancelado.");
            return existing;
        }
        if (existing.status() != Alliance.Status.ACTIVE) {
            throw new IllegalArgumentException("Não existe aliança ativa com [" + target.tag() + "].");
        }
        Alliance truce = new Alliance(existing.clanA(), existing.clanB(), Alliance.Status.TRUCE, false, Instant.now().plus(settings.war().truce()));
        state.putAlliance(truce);
        repository.saveAlliance(truce);
        regions.syncClanMembers(source.claimAreas(), clans.claimAccessors(source));
        regions.syncClanMembers(target.claimAreas(), clans.claimAccessors(target));
        notifyPair(truce, "🕊️ Aliança rompida. Uma trégua automática começou e impede raids por 72 horas.");
        discord.alert("🕊️ **" + source.tag() + "** rompeu aliança com **" + target.tag() + "**. Trégua de 72h iniciada.");
        discord.leadersMessage("🕊️ Aliança rompida entre **" + source.tag() + "** e **" + target.tag() + "**. Trégua de 72h iniciada.");
        notifyClanOnline(source, "§e🕊 Aliança com §f[" + target.tag() + "] §erompida (trégua iniciada).");
        notifyClanOnline(target, "§e🕊 §f[" + source.tag() + "] §erompeu a aliança (trégua iniciada).");
        refreshPairVisuals(source, target);
        return truce;
    }

    public Alliance setAccess(Clan source, Clan target, UUID actor, boolean allowed) {
        clans.requireManager(source, actor);
        Alliance existing = state.alliance(source.id(), target.id())
                .filter(a -> a.status() == Alliance.Status.ACTIVE)
                .orElseThrow(() -> new IllegalArgumentException("Os clãs não possuem aliança ativa."));
        Alliance updated = new Alliance(existing.clanA(), existing.clanB(), existing.status(), allowed, null);
        state.putAlliance(updated);
        repository.saveAlliance(updated);
        Set<UUID> combined = clans.claimAccessors(source);
        combined.addAll(clans.claimAccessors(target));
        regions.syncClanMembers(source.claimAreas(), allowed ? combined : clans.claimAccessors(source));
        regions.syncClanMembers(target.claimAreas(), allowed ? combined : clans.claimAccessors(target));
        notifyPair(updated, allowed ? "🔓 Acesso aliado liberado nos territórios dos dois clãs." : "🔒 Acesso aliado removido dos territórios.");
        discord.leadersMessage((allowed ? "🔓" : "🔒") + " Acesso de território entre **" + tag(updated.clanA()) + "** e **" + tag(updated.clanB()) + "** foi " + (allowed ? "liberado." : "removido."));
        return updated;
    }

    public ClanEnemy declareEnemy(Clan source, Clan target, UUID actor) {
        clans.requireManager(source, actor);
        Alliance existingAlliance = state.alliance(source.id(), target.id()).orElse(null);
        boolean activeAlliance = existingAlliance != null && existingAlliance.status() == Alliance.Status.ACTIVE;
        ClanRules.ensureCanDeclareEnemy(
                source.id().equals(target.id()),
                state.areEnemies(source.id(), target.id()),
                activeAlliance);
        if (existingAlliance != null && existingAlliance.status() == Alliance.Status.PENDING) {
            state.removeAlliance(source.id(), target.id());
            repository.deleteAlliance(source.id(), target.id());
        }
        ClanEnemy enemy = ClanEnemy.of(source.id(), target.id(), source.id(), Instant.now());
        repository.insertClanEnemy(enemy);
        state.putClanEnemy(enemy);
        discord.clanMessage(source, "⚔️ Rivalidade declarada contra **[" + target.tag() + "] " + target.name() + "**.");
        discord.clanMessage(target, "⚔️ **[" + source.tag() + "] " + source.name() + "** declarou rivalidade contra o seu clã!");
        discord.leadersMessage("⚔️ **[" + source.tag() + "]** declarou rivalidade contra **[" + target.tag() + "]**.");
        notifyClanOnline(source, "§c⚔ Rivalidade declarada contra §f[" + target.tag() + "] " + target.name() + "§c.");
        notifyClanOnline(target, "§c⚔ O clã §f[" + source.tag() + "] " + source.name() + " §cdeclarou rivalidade contra vocês!");
        refreshPairVisuals(source, target);
        return enemy;
    }

    public void removeEnemy(Clan source, Clan target, UUID actor) {
        clans.requireManager(source, actor);
        if (!state.areEnemies(source.id(), target.id())) {
            throw new IllegalArgumentException("Não há rivalidade ativa com [" + target.tag() + "].");
        }
        repository.deleteClanEnemy(source.id(), target.id());
        state.removeClanEnemy(source.id(), target.id());
        discord.clanMessage(source, "🏳️ Rivalidade encerrada com **[" + target.tag() + "] " + target.name() + "**.");
        discord.clanMessage(target, "🏳️ **[" + source.tag() + "] " + source.name() + "** encerrou a rivalidade com o seu clã.");
        discord.leadersMessage("🏳️ Rivalidade encerrada entre **[" + source.tag() + "]** e **[" + target.tag() + "]**.");
        notifyClanOnline(source, "§a🏳 Rivalidade encerrada com §f[" + target.tag() + "] " + target.name() + "§a.");
        notifyClanOnline(target, "§a🏳 §f[" + source.tag() + "] §aencerrou a rivalidade com o seu clã.");
        refreshPairVisuals(source, target);
    }

    public boolean grantsAccess(UUID ownerClan, UUID visitorClan) {
        return state.alliance(ownerClan, visitorClan)
                .filter(a -> a.status() == Alliance.Status.ACTIVE && a.accessGranted())
                .isPresent();
    }

    public void reconcileAll() {
        state.alliances().stream()
                .filter(a -> a.status() == Alliance.Status.ACTIVE && a.accessGranted())
                .forEach(a -> state.clan(a.clanA()).ifPresent(this::reconcileClan));
    }

    public void reconcileClan(Clan changed) {
        state.alliances().stream()
                .filter(a -> a.includes(changed.id()) && a.status() == Alliance.Status.ACTIVE && a.accessGranted())
                .forEach(alliance -> {
                    Clan first = state.clan(alliance.clanA()).orElse(null);
                    Clan second = state.clan(alliance.clanB()).orElse(null);
                    if (first == null || second == null) return;
                    Set<UUID> combined = clans.claimAccessors(first);
                    combined.addAll(clans.claimAccessors(second));
                    regions.syncClanMembers(first.claimAreas(), combined);
                    regions.syncClanMembers(second.claimAreas(), combined);
                });
    }

    public boolean blocksRaid(UUID first, UUID second) {
        return state.alliance(first, second)
                .filter(a -> a.status() == Alliance.Status.ACTIVE
                        || (a.status() == Alliance.Status.TRUCE && a.truceUntil() != null && a.truceUntil().isAfter(Instant.now())))
                .isPresent();
    }

    private void notifyPair(Alliance alliance, String message) {
        state.clan(alliance.clanA()).ifPresent(clan -> discord.clanMessage(clan, message));
        state.clan(alliance.clanB()).ifPresent(clan -> discord.clanMessage(clan, message));
    }

    private void notifyClanOnline(Clan clan, String message) {
        for (UUID memberId : clan.members().keySet()) {
            Player online = Bukkit.getPlayer(memberId);
            if (online != null && online.isOnline()) online.sendMessage(message);
        }
    }

    private void refreshPairVisuals(Clan first, Clan second) {
        Set<UUID> affected = new LinkedHashSet<>(first.members().keySet());
        affected.addAll(second.members().keySet());
        visualRefreshHook.accept(affected);
    }

    private String tag(UUID clanId) {
        return state.clan(clanId).map(Clan::tag).orElse(clanId.toString().substring(0, 8));
    }
}
