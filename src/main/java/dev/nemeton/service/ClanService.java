package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.*;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

public final class ClanService {
    private final ServerState state;
    private final NemetonRepository repository;
    private final RegionGateway regions;
    private final DiscordBridge discord;
    private final Settings settings;
    private final Map<UUID, Invite> invites = new ConcurrentHashMap<>();
    private JavaPlugin plugin;
    private Consumer<Clan> memberChangeHook = ignored -> {};
    private Consumer<Collection<UUID>> visualRefreshHook = ignored -> {};
    private Function<Clan, String> tagColorProvider = ignored -> "§b";

    public ClanService(ServerState state, NemetonRepository repository, RegionGateway regions, DiscordBridge discord, Settings settings) {
        this.state = state;
        this.repository = repository;
        this.regions = regions;
        this.discord = discord;
        this.settings = settings;
    }

    public void setPlugin(JavaPlugin plugin) { this.plugin = plugin; }
    public void setMemberChangeHook(Consumer<Clan> hook) { this.memberChangeHook = Objects.requireNonNull(hook); }
    public void setVisualRefreshHook(Consumer<Collection<UUID>> hook) { this.visualRefreshHook = Objects.requireNonNull(hook); }
    public void setTagColorProvider(Function<Clan, String> provider) { this.tagColorProvider = Objects.requireNonNull(provider); }

    public Clan create(UUID owner, String rawName, String rawTag) {
        if (state.clanOf(owner).isPresent()) throw new IllegalArgumentException("Você já pertence a um clã.");
        String name = ClanRules.validateName(rawName);
        String tag = ClanRules.validateTag(rawTag);
        if (state.clanByTag(tag).isPresent()) throw new IllegalArgumentException("Essa tag já existe.");
        Clan clan = new Clan(UUID.randomUUID(), name, tag, owner);
        repository.insertClan(clan);
        state.addClan(clan);
        visualRefreshHook.accept(List.of(owner));
        String ownerName = playerName(owner);
        discord.createClanResources(clan).whenComplete((resources, error) -> {
            if (error != null) {
                discord.alert("⚠️ Falha ao criar recursos do Discord para o clã **" + clan.tag() + "**. A administração precisa conferir permissões do bot.");
                return;
            }
            if (resources.roleId() != null) {
                clan.setDiscord(resources.roleId(), resources.textId(), resources.voiceId());
                repository.saveClanRuntime(clan);
                discord.syncClanIdentity(owner, resources.roleId(), ClanRole.LEADER);
                discord.clanMessage(clan, "🌳 **Quartel do clã " + clan.name() + " [" + clan.tag() + "] criado.**\n"
                        + "👑 Líder: **" + ownerName + "**\n"
                        + "💬 Mensagens daqui chegam ao `/clan chat` no Minecraft.\n"
                        + "🛡️ Lembrete: todo clã aceita guerra; bases pacíficas devem usar **santuário pessoal**.");
                discord.recruitmentMessage("🏰 **Novo clã no Nemeton:** **" + clan.name() + "** [`" + clan.tag() + "`], liderado por **" + ownerName + "**.\n"
                        + "Quem quiser jogar em grupo pode pedir convite no Discord ou no Minecraft.");
                discord.leadersMessage("👑 **" + ownerName + "** entrou no conselho como líder do clã **" + clan.tag() + "**.");
            }
        });
        return clan;
    }

    public void rename(Clan clan, UUID actor, String rawName) {
        requireLeader(clan, actor);
        String newName = ClanRules.validateName(rawName);
        if (newName.equals(clan.name())) {
            throw new IllegalArgumentException("O clã já possui este nome.");
        }
        String oldName = clan.name();
        clan.rename(newName);
        repository.updateClanIdentity(clan.id(), clan.name(), clan.tag());
        discord.updateClanResources(clan);
        discord.clanMessage(clan, "✏️ **" + playerName(actor) + "** renomeou o clã de **" + oldName + "** para **" + newName + "**.");
        discord.leadersMessage("✏️ O clã **[" + clan.tag() + "]** foi renomeado para **" + newName + "**.");
        broadcastToClan(clan, "§a✦ Clã renomeado para §f" + newName + " §7[" + clan.tag() + "]§a.");
        refreshClanAndRelations(clan);
    }

    public void retag(Clan clan, UUID actor, String rawTag) {
        requireLeader(clan, actor);
        String newTag = ClanRules.validateTag(rawTag);
        if (newTag.equalsIgnoreCase(clan.tag())) {
            throw new IllegalArgumentException("O clã já usa essa tag.");
        }
        Optional<Clan> existing = state.clanByTag(newTag);
        if (existing.isPresent() && !existing.get().id().equals(clan.id())) {
            throw new IllegalArgumentException("A tag [" + newTag + "] já está em uso por outro clã.");
        }
        String oldTag = clan.tag();
        clan.retag(newTag);
        repository.updateClanIdentity(clan.id(), clan.name(), clan.tag());
        discord.updateClanResources(clan);
        discord.clanMessage(clan, "🏷️ **" + playerName(actor) + "** alterou a tag do clã de **[" + oldTag + "]** para **[" + newTag + "]**.");
        discord.leadersMessage("🏷️ O clã **" + clan.name() + "** alterou sua tag de **[" + oldTag + "]** para **[" + newTag + "]**.");
        broadcastToClan(clan, "§a✦ Tag do clã atualizada para §f[" + newTag + "]§a.");
        refreshClanAndRelations(clan);
    }

    public void transferLeadership(Clan clan, UUID actor, UUID newLeader) {
        requireLeader(clan, actor);
        if (actor.equals(newLeader)) {
            throw new IllegalArgumentException("Você já é o líder do clã.");
        }
        if (!clan.contains(newLeader)) {
            throw new IllegalArgumentException("O novo líder precisa ser membro do clã.");
        }
        repository.transferClanOwner(clan.id(), actor, newLeader);
        clan.transferOwner(newLeader);
        discord.syncClanIdentity(actor, clan.discordRoleId(), ClanRole.OFFICER);
        discord.syncClanIdentity(newLeader, clan.discordRoleId(), ClanRole.LEADER);
        String oldName = playerName(actor);
        String nextName = playerName(newLeader);
        discord.clanMessage(clan, "👑 **" + oldName + "** transferiu a liderança do clã para **" + nextName + "** (antigo líder agora é vice-líder).");
        discord.leadersMessage("👑 **" + nextName + "** assumiu a liderança do clã **[" + clan.tag() + "]**.");
        broadcastToClan(clan, "§6👑 Liderança transferida: §e" + nextName + " §7agora é o líder de §f[" + clan.tag() + "]§7.");
        refreshClanAndRelations(clan);
    }

    public int dissolve(Clan clan, UUID actor) {
        requireLeader(clan, actor);
        ClanRules.ensureCanDissolve(
                state.openSiegeForClan(clan.id()).isPresent(),
                state.activeRaidForClan(clan.id()).isPresent(),
                state.trophiesOfClan(clan.id()).size());

        int cofferDiamonds = clan.cofferDiamonds();
        Set<UUID> formerMembers = Set.copyOf(clan.members().keySet());
        List<TerritoryBox> areas = List.copyOf(clan.claimAreas());
        List<Clan> formerAllies = state.activeAllyIds(clan.id()).stream()
                .map(state::clan)
                .flatMap(Optional::stream)
                .toList();
        List<Clan> formerEnemies = state.enemyIds(clan.id()).stream()
                .map(state::clan)
                .flatMap(Optional::stream)
                .toList();
        Set<UUID> affectedVisuals = new LinkedHashSet<>(formerMembers);
        formerAllies.forEach(ally -> affectedVisuals.addAll(ally.members().keySet()));
        formerEnemies.forEach(enemy -> affectedVisuals.addAll(enemy.members().keySet()));

        repository.deleteClan(clan.id());
        areas.forEach(regions::removeClanArea);
        state.removeClan(clan.id());
        invites.entrySet().removeIf(entry -> entry.getValue().clan().equals(clan.id()));
        for (Clan ally : formerAllies) {
            regions.syncClanMembers(ally.claimAreas(), claimAccessors(ally));
        }

        if (cofferDiamonds > 0) {
            refundCofferToLeader(actor, clan.tag(), cofferDiamonds);
        }

        String actorName = playerName(actor);
        for (UUID memberId : formerMembers) {
            discord.removeClanIdentity(memberId, clan.discordRoleId());
            Player online = Bukkit.getPlayer(memberId);
            if (online != null && online.isOnline()) {
                online.sendMessage("§c🏚 O clã §f" + clan.name() + " [" + clan.tag() + "] §cfoi dissolvido por §f" + actorName + "§c.");
            }
        }
        discord.clanMessage(clan, "🏚️ **Clã encerrado.** **" + actorName + "** dissolveu o clã **"
                + clan.name() + " [" + clan.tag() + "]**. Os cargos foram removidos e o histórico deste canal permanece preservado.");
        discord.leadersMessage("🏚️ O clã **" + clan.name() + " [" + clan.tag() + "]** foi dissolvido por **" + actorName + "**.");
        visualRefreshHook.accept(affectedVisuals);
        return cofferDiamonds;
    }

    public void invite(Clan clan, UUID actor, UUID player) {
        requireManager(clan, actor);
        if (state.clanOf(player).isPresent()) throw new IllegalArgumentException("Esse jogador já possui clã.");
        invites.put(player, new Invite(clan.id(), Instant.now().plusSeconds(300)));
        String actorName = playerName(actor);
        discord.clanMessage(clan, "📨 **" + actorName + "** convidou **" + playerName(player) + "** para o clã. O convite expira em 5 minutos.");
        Player onlineTarget = Bukkit.getPlayer(player);
        if (onlineTarget != null && onlineTarget.isOnline()) {
            notifyInvitedPlayer(clan, actorName, onlineTarget);
        }
    }

    public Optional<Clan> pendingInvite(UUID player) {
        Invite invite = invites.get(player);
        if (invite == null) return Optional.empty();
        if (invite.expiresAt().isBefore(Instant.now())) {
            invites.remove(player, invite);
            return Optional.empty();
        }
        Optional<Clan> clan = state.clan(invite.clan());
        if (clan.isEmpty()) invites.remove(player, invite);
        return clan;
    }

    public Clan accept(UUID player) {
        Invite invite = invites.remove(player);
        if (invite == null || invite.expiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("Convite inexistente ou expirado.");
        }
        if (state.clanOf(player).isPresent()) {
            throw new IllegalArgumentException("Você já pertence a um clã.");
        }
        Clan clan = state.clan(invite.clan()).orElseThrow(() -> new IllegalArgumentException("Este clã não existe mais."));
        clan.addMember(player, ClanRole.MEMBER);
        state.indexMember(player, clan.id());
        repository.addMember(clan.id(), player, ClanRole.MEMBER);
        regions.syncClanMembers(clan.claimAreas(), claimAccessors(clan));
        memberChangeHook.accept(clan);
        discord.syncClanIdentity(player, clan.discordRoleId(), ClanRole.MEMBER);
        discord.clanMessage(clan, "✅ **" + playerName(player) + "** entrou no clã como **membro**.");
        discord.leadersMessage("🛡️ **" + playerName(player) + "** agora faz parte do clã **" + clan.tag() + "**.");
        refreshClanAndRelations(clan);
        return clan;
    }

    public void leave(UUID player) {
        Clan clan = state.clanOf(player).orElseThrow(() -> new IllegalArgumentException("Você não possui clã."));
        if (clan.owner().equals(player)) throw new IllegalArgumentException("O líder deve dissolver ou transferir o clã.");
        String name = playerName(player);
        clan.removeMember(player);
        state.unindexMember(player);
        repository.removeMember(player);
        regions.syncClanMembers(clan.claimAreas(), claimAccessors(clan));
        memberChangeHook.accept(clan);
        discord.removeClanIdentity(player, clan.discordRoleId());
        discord.clanMessage(clan, "🚪 **" + name + "** saiu do clã.");
        discord.leadersMessage("🚪 **" + name + "** saiu do clã **" + clan.tag() + "**.");
        Set<UUID> refresh = new LinkedHashSet<>(clan.members().keySet());
        refresh.add(player);
        visualRefreshHook.accept(refresh);
    }

    public ClanRole promote(Clan clan, UUID actor, UUID player) {
        requireLeader(clan, actor);
        ClanRole current = clan.roleOf(player);
        if (current == null || current == ClanRole.LEADER) throw new IllegalArgumentException("Membro inválido.");
        ClanRole next = current == ClanRole.MEMBER ? ClanRole.OFFICER : ClanRole.MEMBER;
        clan.setRole(player, next);
        repository.setRole(player, next);
        discord.syncClanIdentity(player, clan.discordRoleId(), next);
        discord.clanMessage(clan, "⭐ **" + playerName(actor) + "** definiu **" + playerName(player) + "** como **" + roleName(next) + "**.");
        discord.leadersMessage("⭐ **" + playerName(player) + "** agora é **" + roleName(next) + "** no clã **" + clan.tag() + "**.");
        refreshClanAndRelations(clan);
        return next;
    }

    public void demote(Clan clan, UUID actor, UUID player) {
        requireLeader(clan, actor);
        ClanRole current = clan.roleOf(player);
        if (current != ClanRole.OFFICER) {
            throw new IllegalArgumentException("Apenas vice-líderes podem ser rebaixados a membro.");
        }
        clan.setRole(player, ClanRole.MEMBER);
        repository.setRole(player, ClanRole.MEMBER);
        discord.syncClanIdentity(player, clan.discordRoleId(), ClanRole.MEMBER);
        discord.clanMessage(clan, "⬇️ **" + playerName(actor) + "** rebaixou **" + playerName(player) + "** para **membro**.");
        discord.leadersMessage("⬇️ **" + playerName(player) + "** agora é **membro** no clã **" + clan.tag() + "**.");
        refreshClanAndRelations(clan);
    }

    public void kick(Clan clan, UUID actor, UUID player) {
        requireManager(clan, actor);
        if (!clan.contains(player) || clan.owner().equals(player)) throw new IllegalArgumentException("Membro inválido.");
        if (clan.roleOf(actor) == ClanRole.OFFICER && clan.roleOf(player) == ClanRole.OFFICER) {
            throw new IllegalArgumentException("Apenas o líder pode expulsar um vice-líder.");
        }
        String name = playerName(player);
        clan.removeMember(player);
        state.unindexMember(player);
        repository.removeMember(player);
        regions.syncClanMembers(clan.claimAreas(), claimAccessors(clan));
        memberChangeHook.accept(clan);
        discord.removeClanIdentity(player, clan.discordRoleId());
        discord.clanMessage(clan, "⛔ **" + name + "** foi removido do clã por **" + playerName(actor) + "**.");
        discord.leadersMessage("⛔ **" + name + "** foi removido do clã **" + clan.tag() + "**.");
        Player onlineTarget = Bukkit.getPlayer(player);
        if (onlineTarget != null && onlineTarget.isOnline()) {
            onlineTarget.sendMessage("§cVocê foi removido do clã §f[" + clan.tag() + "] " + clan.name() + "§c.");
        }
        Set<UUID> refresh = new LinkedHashSet<>(clan.members().keySet());
        refresh.add(player);
        visualRefreshHook.accept(refresh);
    }

    public void setWar(Clan clan, UUID actor, boolean enabled) {
        throw new IllegalArgumentException("Todo clã é combatente por definição. Para ficar totalmente protegido, jogue sem clã e use seu santuário.");
    }

    public void tickWarStates() {
        Instant now = Instant.now();
        for (Clan clan : state.clans()) {
            if (clan.warState() == WarState.ACTIVE && clan.warLockedUntil() == null) continue;
            clan.setWar(WarState.ACTIVE, now, null);
            repository.saveClanRuntime(clan);
        }
    }

    public int claimLimit(Clan clan) {
        return NemetonRules.clanClaimLimit(clan.members().size(), settings.claims().clanBase(), settings.claims().clanPerMember(), settings.claims().clanMaximum(), settings.claims().warBonusPercent(), true);
    }

    public void chat(Clan clan, String playerName, String message) {
        String tagColor = tagColorProvider.apply(clan);
        clan.members().keySet().stream().map(Bukkit::getPlayer).filter(Objects::nonNull)
                .forEach(p -> p.sendMessage("§7[" + tagColor + clan.tag() + "§7] §f" + playerName + ": " + message));
        discord.clanMessage(clan, "**" + playerName + "**: " + message);
    }

    public void chatFromDiscord(Clan clan, String playerName, String message) {
        String tagColor = tagColorProvider.apply(clan);
        clan.members().keySet().stream().map(Bukkit::getPlayer).filter(Objects::nonNull)
                .forEach(p -> p.sendMessage("§7[§9Discord§7][" + tagColor + clan.tag() + "§7] §f" + playerName + ": " + message));
    }

    public void requireLeader(Clan clan, UUID player) {
        if (clan.roleOf(player) != ClanRole.LEADER) {
            throw new IllegalArgumentException("Apenas o líder do clã pode fazer isso.");
        }
    }

    public void requireManager(Clan clan, UUID player) {
        ClanRole role = clan.roleOf(player);
        if (role == null || !role.canManage()) {
            throw new IllegalArgumentException("Apenas líder ou vice-líder pode fazer isso.");
        }
    }

    public Set<UUID> claimAccessors(Clan clan) {
        Set<UUID> access = new HashSet<>(clan.members().keySet());
        access.addAll(state.clanTrustedPlayers(clan.id()));
        return access;
    }

    public void syncDiscordRoles() {
        for (Clan clan : state.clans()) {
            clan.members().forEach((player, role) -> discord.syncClanIdentity(player, clan.discordRoleId(), role));
        }
    }

    public String roleLabel(ClanRole role) {
        return switch (role) {
            case LEADER -> "Líder";
            case OFFICER -> "Vice-Líder";
            case MEMBER -> "Membro";
        };
    }

    private void notifyInvitedPlayer(Clan clan, String actorName, Player target) {
        Component header = Component.text("✦ ", TextColor.color(0x4ADE80))
                .append(Component.text(actorName, NamedTextColor.YELLOW))
                .append(Component.text(" convidou você para o clã ", NamedTextColor.GRAY))
                .append(Component.text("[" + clan.tag() + "] " + clan.name(), NamedTextColor.AQUA, TextDecoration.BOLD))
                .append(Component.text(" (expira em 5 min).", NamedTextColor.DARK_GRAY));

        Component acceptBtn = Component.text("[ACEITAR]", NamedTextColor.GREEN, TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/clan aceitar"))
                .hoverEvent(HoverEvent.showText(Component.text("Clique para entrar em [" + clan.tag() + "] " + clan.name(), NamedTextColor.GREEN)));
        Component infoBtn = Component.text("[VER CLÃ]", NamedTextColor.AQUA, TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/clan info " + clan.tag()))
                .hoverEvent(HoverEvent.showText(Component.text("Ver informações de [" + clan.tag() + "]", NamedTextColor.AQUA)));

        target.sendMessage(header);
        target.sendMessage(Component.text("  ").append(acceptBtn).append(Component.text("  ")).append(infoBtn)
                .append(Component.text("  ou digite /clan aceitar", NamedTextColor.GRAY)));
        target.playSound(target.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.25f);

        if (plugin != null && BedrockForms.isBedrock(target)) {
            BedrockForms.sendSimple(plugin, target,
                    "Convite de Clã",
                    actorName + " convidou você para [" + clan.tag() + "] " + clan.name() + ".\n\n"
                            + "Lembrete: clãs participam de PvP 24/7 e Cerco.\n"
                            + "O convite expira em 5 minutos.",
                    index -> {
                        if (index == 0) {
                            try {
                                Clan joined = accept(target.getUniqueId());
                                target.sendMessage("§aVocê entrou no clã §f[" + joined.tag() + "] " + joined.name() + "§a.");
                            } catch (IllegalArgumentException exception) {
                                target.sendMessage("§c" + exception.getMessage());
                            }
                        }
                    },
                    "✅ Aceitar convite", "Agora não");
        }
    }

    private void refundCofferToLeader(UUID leaderId, String tag, int diamonds) {
        Player leader = Bukkit.getPlayer(leaderId);
        if (leader != null && leader.isOnline()) {
            int remaining = diamonds;
            while (remaining > 0) {
                int stackSize = Math.min(64, remaining);
                leader.getInventory().addItem(new ItemStack(Material.DIAMOND, stackSize)).values()
                        .forEach(left -> leader.getWorld().dropItemNaturally(leader.getLocation(), left));
                remaining -= stackSize;
            }
            leader.sendMessage("§b💎 Os " + diamonds + " diamantes do cofre de [" + tag + "] foram devolvidos a você.");
            return;
        }
        repository.reward(leaderId, diamonds, "Devolução do cofre ao dissolver [" + tag + "]");
    }

    private void broadcastToClan(Clan clan, String message) {
        for (UUID memberId : clan.members().keySet()) {
            Player online = Bukkit.getPlayer(memberId);
            if (online != null && online.isOnline()) online.sendMessage(message);
        }
    }

    private void refreshClanAndRelations(Clan clan) {
        Set<UUID> affected = new LinkedHashSet<>(clan.members().keySet());
        state.activeAllyIds(clan.id()).stream()
                .map(state::clan)
                .flatMap(Optional::stream)
                .forEach(ally -> affected.addAll(ally.members().keySet()));
        state.enemyIds(clan.id()).stream()
                .map(state::clan)
                .flatMap(Optional::stream)
                .forEach(enemy -> affected.addAll(enemy.members().keySet()));
        visualRefreshHook.accept(affected);
    }

    private String playerName(UUID player) {
        String name = Bukkit.getOfflinePlayer(player).getName();
        return name == null || name.isBlank() ? player.toString().substring(0, 8) : name;
    }

    private String roleName(ClanRole role) {
        return switch (role) {
            case LEADER -> "líder";
            case OFFICER -> "vice-líder";
            case MEMBER -> "membro";
        };
    }

    private record Invite(UUID clan, Instant expiresAt) {}
}
