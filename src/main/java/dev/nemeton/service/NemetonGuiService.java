package dev.nemeton.service;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.BedrockForms;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.state.ServerState;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class NemetonGuiService implements Listener {
    public static final String TITLE_MENU = "✦ Painel do Nemeton";
    public static final String TITLE_CLAN_NONE = "Clãs • Sem Clã";
    public static final String TITLE_CLAN_MAIN = "Clã • Painel";
    public static final String TITLE_CLAN_EDIT = "Clã • Editar";
    public static final String TITLE_CLAN_MEMBERS = "Clã • Membros";
    public static final String TITLE_CLAN_MEMBER_ACT = "Clã • Gerenciar Membro";
    public static final String TITLE_CLAN_INVITE = "Clã • Convidar";
    public static final String TITLE_CLAN_TRANSFER = "Clã • Transferir Líder";
    public static final String TITLE_CLAN_TERRITORY = "Clã • Território";
    public static final String TITLE_CLAN_TRUST = "Clã • Confiáveis";
    public static final String TITLE_CLAN_DIPLOMACY = "Clã • Diplomacia";
    public static final String TITLE_CLAN_RELATION = "Clã • Relação";
    public static final String TITLE_CLAN_COFFER = "Clã • Cofre & Guerra";
    public static final String TITLE_CLAN_EXPLORE = "Clãs do Servidor";
    public static final String TITLE_SANCTUARY_MAIN = "Santuário • Painel";
    public static final String TITLE_SANCTUARY_TRUST = "Santuário • Confiáveis";
    public static final String TITLE_CONFIRM = "Confirmar Ação";

    private static final int PAGE_SIZE = 45;
    private static final int BEDROCK_PAGE_SIZE = 8;
    private static final Duration PROMPT_TIMEOUT = Duration.ofSeconds(60);

    private final JavaPlugin plugin;
    private final Settings settings;
    private final ServerState state;
    private final ClanService clans;
    private final ClaimService claims;
    private final AllianceService alliances;
    private final SupporterService supporters;
    private final ClaimWandService claimWand;
    private final NemetonRepository repository;
    private final Map<UUID, ChatPrompt> activePrompts = new ConcurrentHashMap<>();

    public NemetonGuiService(JavaPlugin plugin, Settings settings, ServerState state, ClanService clans,
                             ClaimService claims, AllianceService alliances, SupporterService supporters,
                             ClaimWandService claimWand, NemetonRepository repository) {
        this.plugin = plugin;
        this.settings = settings;
        this.state = state;
        this.clans = clans;
        this.claims = claims;
        this.alliances = alliances;
        this.supporters = supporters;
        this.claimWand = claimWand;
        this.repository = repository;
    }

    public static String clanMainTitle(String tag) {
        String clean = tag == null ? "" : tag.trim().toUpperCase(Locale.ROOT);
        if (clean.isEmpty()) return TITLE_CLAN_MAIN;
        String candidate = "Clã • [" + clean + "]";
        return candidate.length() <= ClanRules.MAX_GUI_TITLE_LENGTH ? candidate : TITLE_CLAN_MAIN;
    }

    public static String pagedTitle(String base, int page, int totalPages) {
        if (totalPages <= 1) return base;
        String suffix = " (" + (page + 1) + "/" + totalPages + ")";
        if (base.length() + suffix.length() <= ClanRules.MAX_GUI_TITLE_LENGTH) {
            return base + suffix;
        }
        int maxBase = Math.max(1, ClanRules.MAX_GUI_TITLE_LENGTH - suffix.length());
        return base.substring(0, maxBase).trim() + suffix;
    }

    public static List<String> allStaticTitles() {
        return List.of(
                TITLE_MENU, TITLE_CLAN_NONE, TITLE_CLAN_MAIN, TITLE_CLAN_EDIT,
                TITLE_CLAN_MEMBERS, TITLE_CLAN_MEMBER_ACT, TITLE_CLAN_INVITE, TITLE_CLAN_TRANSFER,
                TITLE_CLAN_TERRITORY, TITLE_CLAN_TRUST, TITLE_CLAN_DIPLOMACY, TITLE_CLAN_RELATION,
                TITLE_CLAN_COFFER, TITLE_CLAN_EXPLORE, TITLE_SANCTUARY_MAIN, TITLE_SANCTUARY_TRUST,
                TITLE_CONFIRM
        );
    }

    public void openMenu(Player player) {
        if (BedrockForms.isBedrock(player)) {
            openBedrockMenu(player);
            return;
        }
        Inventory inv = Bukkit.createInventory(new MenuHolder(), 45, Component.text(TITLE_MENU));
        fillFrame(inv);

        inv.setItem(4, uiItem(Material.OAK_SAPLING, "§a§l✦ Nemeton SMP",
                "§7Tudo acessível por clique ou comando.",
                "§7Santuário = paz impenetrável (ENTRY=DENY).",
                "§7Clã = PvP 24/7, Cerco TNT e Coroa."));

        inv.setItem(10, uiItem(Material.BOOK, "§a✦ Jornada (/tutorial)",
                "§7Voo cinematográfico, Dioramas 3D",
                "§7e 6 capítulos interativos."));
        inv.setItem(11, uiItem(Material.COMPASS, "§b📍 Checkpoints (/ponto)",
                "§7Até " + settings.teleports().maxCheckpoints() + " pontos iguais para todos (0% P2W).",
                "§7Overworld, Nether e The End."));
        inv.setItem(12, uiItem(Material.ENDER_PEARL, "§b🧭 Teleporte (/tpa)",
                "§7Pedir teleporte até jogadores online.",
                "§8Warmup " + settings.teleports().warmup().toSeconds() + "s parado."));
        inv.setItem(13, uiItem(Material.NETHER_STAR, "§e🌳 Voltar à Clareira",
                "§7Retorna ao Hub seguro (/nemeton)."));
        inv.setItem(14, uiItem(Material.FILLED_MAP, "§a🗺 Mapa ao Vivo (/mapa)",
                "§7Entrega mapa e mostra link do squaremap."));
        inv.setItem(15, uiItem(Material.SOUL_LANTERN, "§d🪦 Última Lápide (/lapide)",
                "§7Aponta a bússola para sua última morte."));
        inv.setItem(16, uiItem(Material.WRITTEN_BOOK, "§6📖 Guia & Kits",
                "§eClique esq.: §7receber livro /guia",
                "§eClique dir.: §7pegar /kit inicial"));

        long sancUsed = claims.sanctuaryUsedBlocks(player.getUniqueId());
        long sancMax = claims.sanctuaryMaxBlocks();
        inv.setItem(19, uiItem(Material.SHIELD, "§a🛡 Meu Santuário (/santuario)",
                "§7Proteção pessoal inviolável (ENTRY=DENY).",
                "§7Área usada: §f" + sancUsed + "/" + sancMax + " blocos²"));

        Optional<Clan> maybeClan = state.clanOf(player.getUniqueId());
        if (maybeClan.isPresent()) {
            Clan clan = maybeClan.get();
            inv.setItem(20, uiItem(Material.IRON_SWORD, "§b⚔ Clã [" + clan.tag() + "] (/clan)",
                    "§7Nome: §f" + clan.name(),
                    "§7Membros: §f" + clan.members().size() + " §7· Área: §f" + clan.claimedBlocks() + " blocos²",
                    "§eClique para abrir painel do Clã"));
        } else {
            inv.setItem(20, uiItem(Material.WHITE_BANNER, "§e⚔ Clãs (/clan)",
                    "§7Você ainda não está em um clã.",
                    "§7Crie, aceite convite ou explore clãs."));
        }

        inv.setItem(21, uiItem(Material.TNT, "§c💣 Cerco 24/7 (/cerco)",
                "§eClique esq.: §7ver cercos e escudo",
                "§eClique dir.: §7guia clicável (/cerco help)"));
        inv.setItem(22, uiItem(Material.GOLDEN_HELMET, "§6👑 Coroa da Clareira",
                "§7Placar mensal de Clãs e Boss da Semana."));
        inv.setItem(23, uiItem(Material.AMETHYST_SHARD, "§d⚒ Receitas 3×3 (/mods)",
                "§7Catálogo visual das relíquias e rituais."));
        inv.setItem(24, uiItem(Material.BUNDLE, "§e🎒 Mochila (/mochila)",
                "§7Abre sua mochila pessoal de 27 slots."));
        inv.setItem(25, uiItem(Material.GLOWSTONE_DUST, "§6✨ Apoiador (0% P2W)",
                "§7Cosméticos, /fly na Clareira/Santuário,",
                "§7bordas coloridas e bancadas portáteis."));

        inv.setItem(30, uiItem(Material.EMERALD, "§a🏪 Mercado da Mara",
                "§7Loja offline 100% em Esmeraldas",
                "§7e Diamantes físicos (/mercado)."));
        inv.setItem(31, uiItem(Material.GOLD_INGOT, "§e🤝 Troca Presencial",
                "§7Troca segura entre jogadores (/troca)."));
        inv.setItem(32, uiItem(Material.PAPER, "§f❓ Lista de Comandos",
                "§7Exibe atalhos clicáveis no chat."));

        inv.setItem(40, uiItem(Material.BARRIER, "§cFechar"));
        player.openInventory(inv);
    }

    public void openClan(Player player) {
        Optional<Clan> maybeClan = state.clanOf(player.getUniqueId());
        if (BedrockForms.isBedrock(player)) {
            if (maybeClan.isEmpty()) openBedrockClanNone(player);
            else openBedrockClanMain(player, maybeClan.get());
            return;
        }
        if (maybeClan.isEmpty()) openJavaClanNone(player);
        else openJavaClanMain(player, maybeClan.get());
    }

    public void openClanExplore(Player player, int page) {
        if (BedrockForms.isBedrock(player)) {
            openBedrockClanExplore(player, page);
            return;
        }
        openJavaClanExplore(player, page);
    }

    public void openClanDiplomacy(Player player) {
        Optional<Clan> maybeClan = state.clanOf(player.getUniqueId());
        if (maybeClan.isEmpty()) {
            player.sendMessage("§cVocê não pertence a um clã.");
            return;
        }
        if (BedrockForms.isBedrock(player)) {
            openBedrockClanDiplomacy(player, maybeClan.get(), 0);
            return;
        }
        openJavaClanDiplomacy(player, maybeClan.get(), DiplomacyFilter.ALL, 0);
    }

    public void openClanDissolveConfirm(Player player) {
        Optional<Clan> maybeClan = state.clanOf(player.getUniqueId());
        if (maybeClan.isEmpty()) {
            player.sendMessage("§cVocê não pertence a um clã.");
            return;
        }
        Clan clan = maybeClan.get();
        if (!clan.owner().equals(player.getUniqueId())) {
            player.sendMessage("§cApenas o líder pode dissolver o clã.");
            return;
        }
        if (BedrockForms.isBedrock(player)) {
            openBedrockDissolveConfirm(player, clan);
            return;
        }
        openJavaDissolveConfirm(player, clan);
    }

    public void openSanctuary(Player player) {
        if (BedrockForms.isBedrock(player)) {
            openBedrockSanctuary(player);
            return;
        }
        openJavaSanctuaryMain(player);
    }

    public void openSanctuaryTrust(Player player) {
        if (BedrockForms.isBedrock(player)) {
            openBedrockSanctuaryTrust(player, 0);
            return;
        }
        openJavaSanctuaryTrust(player, 0);
    }

    public void openClanTrust(Player player) {
        Optional<Clan> maybeClan = state.clanOf(player.getUniqueId());
        if (maybeClan.isEmpty()) {
            player.sendMessage("§cVocê não pertence a um clã.");
            return;
        }
        if (BedrockForms.isBedrock(player)) {
            openBedrockClanTrust(player, maybeClan.get(), 0);
            return;
        }
        openJavaClanTrust(player, maybeClan.get(), 0);
    }

    private void openJavaClanNone(Player player) {
        Inventory inv = Bukkit.createInventory(new ClanNoneHolder(), 27, Component.text(TITLE_CLAN_NONE));
        fillFrame(inv);

        inv.setItem(4, uiItem(Material.WHITE_BANNER, "§6⚔ Clãs do Nemeton",
                "§7Clãs possuem PvP 24/7, Cerco TNT,",
                "§7Troféus e disputa na Coroa da Clareira.",
                "§7Para paz total, use /santuario."));

        inv.setItem(11, uiItem(Material.ANVIL, "§a➕ Criar Clã",
                "§7Define nome e tag em 2 passos no chat.",
                "§7Ou digite: §f/clan criar <nome> <tag>"));

        Optional<Clan> invite = clans.pendingInvite(player.getUniqueId());
        if (invite.isPresent()) {
            Clan invitedClan = invite.get();
            inv.setItem(13, uiItem(Material.LIME_DYE, "§a📨 Aceitar Convite [" + invitedClan.tag() + "]",
                    "§7Clã: §f" + invitedClan.name(),
                    "§aClique para entrar agora!"));
        } else {
            inv.setItem(13, uiItem(Material.GRAY_DYE, "§7📨 Aceitar Convite",
                    "§8Nenhum convite pendente no momento.",
                    "§7Ou use §f/clan aceitar§7."));
        }

        inv.setItem(15, uiItem(Material.COMPASS, "§b🌍 Explorar Clãs (" + state.clans().size() + ")",
                "§7Veja todos os clãs ativos do servidor."));

        inv.setItem(20, uiItem(Material.BOOK, "§e❓ Ajuda (/clan help)",
                "§7Lista todos os comandos clicáveis no chat."));
        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar ao /menu"));
        inv.setItem(24, uiItem(Material.BARRIER, "§cFechar"));
        player.openInventory(inv);
    }

    private void openJavaClanMain(Player player, Clan clan) {
        Inventory inv = Bukkit.createInventory(new ClanMainHolder(clan.id()), 45, Component.text(clanMainTitle(clan.tag())));
        fillFrame(inv);

        ClanRole role = clan.roleOf(player.getUniqueId());
        boolean manager = role != null && role.canManage();
        boolean leader = role == ClanRole.LEADER;
        SupporterCosmetics.ClanTagColor tagColor = supporters.resolveClanTagColor(clan);
        int onlineCount = countOnlineMembers(clan);
        int alliesCount = state.activeAllyIds(clan.id()).size();
        int enemiesCount = state.enemyIds(clan.id()).size();
        String shieldText = state.hasSiegeShield(clan.id(), Instant.now()) ? "§aAtivo" : "§cSem escudo";

        inv.setItem(4, uiItem(Material.WHITE_BANNER,
                tagColor.legacyCode() + "[" + clan.tag() + "] §f" + clan.name(),
                "§7Seu cargo: §e" + (role == null ? "-" : clans.roleLabel(role)),
                "§7Líder: §f" + resolveName(clan.owner()),
                "§7Membros: §a" + onlineCount + "§7/§f" + clan.members().size() + " online",
                "§7Área: §b" + clan.claimedBlocks() + "/" + claims.clanMaxBlocks(clan) + " blocos² §8(" + clan.claimAreas().size() + " zonas)",
                "§7Aliados: §a" + alliesCount + " §7· Inimigos: §c" + enemiesCount,
                "§7Cofre: §b" + clan.cofferDiamonds() + "♦ §7· Escudo: " + shieldText));

        inv.setItem(10, playerHead(clan.owner(), "§e👥 Membros (" + clan.members().size() + ")",
                "§7Ver todos os membros e gerenciar cargos.",
                "§eClique para abrir"));
        inv.setItem(11, uiItem(Material.WRITABLE_BOOK,
                manager ? "§a📨 Convidar Jogador" : "§7📨 Convidar Jogador",
                manager ? "§7Escolha jogadores online por clique." : "§8Apenas líder ou vice-líder.",
                "§7Comando: §f/clan convidar <nick>"));
        inv.setItem(13, uiItem(Material.NETHERITE_HOE, "§b🗺 Território do Clã",
                "§7Área: §f" + clan.claimedBlocks() + "/" + claims.clanMaxBlocks(clan) + " blocos²",
                "§7Enxada, borda, unclaim e confiáveis."));
        inv.setItem(15, uiItem(Material.GOLDEN_SWORD, "§6🤝 Diplomacia",
                "§7Aliados: §a" + alliesCount + " §7· Inimigos: §c" + enemiesCount,
                "§7Gerencie alianças e rivais por clique."));
        inv.setItem(16, uiItem(Material.LODESTONE, "§b💎 Cofre & Guerra",
                "§7Cofre: §b" + clan.cofferDiamonds() + "♦",
                "§7Definir magnetita, depositar e cercos."));

        inv.setItem(20, uiItem(Material.NAME_TAG,
                manager ? "§d⚙ Editar Clã" : "§7⚙ Editar Clã",
                "§7Renomear, alterar tag, cor da tag,",
                "§7transferir liderança e dissolver.",
                manager ? "§eClique para abrir" : "§8Apenas líder ou vice-líder."));
        inv.setItem(22, uiItem(Material.COMPASS, "§b🌍 Explorar Clãs (" + state.clans().size() + ")",
                "§7Veja todos os clãs ativos no servidor."));
        inv.setItem(24, uiItem(Material.OAK_SIGN, "§a💬 Chat do Clã",
                "§7Sugere §f/clan chat §7no seu chat.",
                "§7Sincronizado com o canal do Discord."));

        inv.setItem(30, uiItem(Material.BOOK, "§e❓ Ajuda (/clan help)",
                "§7Lista todos os comandos clicáveis no chat."));
        inv.setItem(31, uiItem(Material.ARROW, "§e⬅ Voltar ao /menu"));
        inv.setItem(32, uiItem(Material.DARK_OAK_DOOR,
                leader ? "§7🚪 Sair do Clã (Líder)" : "§c🚪 Sair do Clã",
                leader ? "§7Transfira a liderança ou dissolva em Editar Clã." : "§cAbre confirmação para deixar o clã."));
        inv.setItem(40, uiItem(Material.BARRIER, "§cFechar"));

        player.openInventory(inv);
    }

    private void openJavaClanEdit(Player player, Clan clan) {
        Inventory inv = Bukkit.createInventory(new ClanEditHolder(clan.id()), 27, Component.text(TITLE_CLAN_EDIT));
        fillFrame(inv);

        boolean leader = clan.owner().equals(player.getUniqueId());
        boolean manager = clan.roleOf(player.getUniqueId()) != null && clan.roleOf(player.getUniqueId()).canManage();
        SupporterCosmetics.ClanTagColor tagColor = supporters.resolveClanTagColor(clan);

        inv.setItem(4, uiItem(Material.WHITE_BANNER,
                tagColor.legacyCode() + "[" + clan.tag() + "] §f" + clan.name(),
                "§7Cor da tag: " + tagColor.legacyCode() + tagColor.displayName(),
                "§7Líder: §f" + resolveName(clan.owner())));

        inv.setItem(10, uiItem(Material.NAME_TAG,
                leader ? "§e✏ Renomear Clã" : "§7✏ Renomear Clã",
                leader ? "§7Digite o novo nome no chat (3–32 chars)." : "§8Apenas o líder pode renomear.",
                "§7Comando: §f/clan renomear <nome>"));
        inv.setItem(11, uiItem(Material.OAK_SIGN,
                leader ? "§b🏷 Alterar Tag" : "§7🏷 Alterar Tag",
                leader ? "§7Digite a nova tag (2–8 chars); atualiza Discord." : "§8Apenas o líder pode alterar a tag.",
                "§7Comando: §f/clan tag <tag>"));
        inv.setItem(13, uiItem(Material.CYAN_DYE,
                manager ? "§d🎨 Cor da Tag (Apoiador)" : "§7🎨 Cor da Tag",
                "§7Atual: " + tagColor.legacyCode() + tagColor.displayName(),
                "§7Cosmético 0% P2W para Líder/Vice Apoiador.",
                "§7Comando: §f/clan cor"));
        inv.setItem(15, uiItem(Material.GOLDEN_HELMET,
                leader ? "§6👑 Transferir Liderança" : "§7👑 Transferir Liderança",
                leader ? "§7Escolhe outro membro como novo líder." : "§8Apenas o líder pode transferir.",
                "§7Comando: §f/clan transferir <nick>"));
        inv.setItem(16, uiItem(Material.TNT,
                leader ? "§c💥 Dissolver Clã" : "§7💥 Dissolver Clã",
                leader ? "§cEncerra o clã e devolve o cofre ao líder." : "§8Apenas o líder pode dissolver.",
                "§8Bloqueado em Cerco/Raid ou com Troféus."));

        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar ao Clã"));
        player.openInventory(inv);
    }

    private void openJavaClanMembers(Player player, Clan clan, int page) {
        List<UUID> ordered = orderedMembers(clan);
        int totalPages = Math.max(1, (ordered.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(ordered.size(), start + PAGE_SIZE);

        Map<Integer, UUID> slotMap = new HashMap<>();
        Inventory inv = Bukkit.createInventory(
                new ClanMembersHolder(clan.id(), safePage, slotMap),
                54,
                Component.text(pagedTitle(TITLE_CLAN_MEMBERS, safePage, totalPages)));

        ClanRole viewerRole = clan.roleOf(player.getUniqueId());
        for (int i = start; i < end; i++) {
            UUID memberId = ordered.get(i);
            int slot = i - start;
            slotMap.put(slot, memberId);
            ClanRole memberRole = clan.roleOf(memberId);
            boolean online = isOnline(memberId);
            String badge = switch (memberRole) {
                case LEADER -> "§6👑 ";
                case OFFICER -> "§b⭐ ";
                case MEMBER -> "§7🛡 ";
            };
            boolean canAct = canManageTarget(viewerRole, memberRole, player.getUniqueId(), memberId);
            inv.setItem(slot, playerHead(memberId, badge + "§f" + resolveName(memberId),
                    "§7Cargo: §e" + clans.roleLabel(memberRole),
                    "§7Status: " + (online ? "§a● Online" : "§8○ Offline"),
                    canAct ? "§eClique para gerenciar membro" : "§8Apenas visualização"));
        }

        fillBottomBar(inv);
        if (safePage > 0) inv.setItem(45, uiItem(Material.ARROW, "§e⬅ Página anterior"));
        inv.setItem(49, uiItem(Material.ARROW, "§e⬅ Voltar ao Clã"));
        if (safePage + 1 < totalPages) inv.setItem(53, uiItem(Material.ARROW, "§ePróxima página ➡"));
        player.openInventory(inv);
    }

    private void openJavaMemberAction(Player player, Clan clan, UUID targetId) {
        ClanRole viewerRole = clan.roleOf(player.getUniqueId());
        ClanRole targetRole = clan.roleOf(targetId);
        if (targetRole == null) {
            openJavaClanMembers(player, clan, 0);
            return;
        }
        String targetName = resolveName(targetId);
        Inventory inv = Bukkit.createInventory(
                new ClanMemberActionHolder(clan.id(), targetId),
                27,
                Component.text(TITLE_CLAN_MEMBER_ACT));
        fillFrame(inv);

        inv.setItem(4, playerHead(targetId, "§f" + targetName,
                "§7Cargo atual: §e" + clans.roleLabel(targetRole),
                "§7Status: " + (isOnline(targetId) ? "§a● Online" : "§8○ Offline")));

        if (viewerRole == ClanRole.LEADER && targetRole == ClanRole.MEMBER) {
            inv.setItem(11, uiItem(Material.EMERALD, "§a⬆ Promover a Vice-Líder",
                    "§7Permite convidar, reivindicar e gerenciar",
                    "§7diplomacia e cofre."));
        } else if (viewerRole == ClanRole.LEADER && targetRole == ClanRole.OFFICER) {
            inv.setItem(11, uiItem(Material.GOLD_INGOT, "§e⬇ Rebaixar a Membro",
                    "§7Remove permissões de vice-líder."));
        }

        if (viewerRole == ClanRole.LEADER && !player.getUniqueId().equals(targetId)) {
            inv.setItem(13, uiItem(Material.GOLDEN_HELMET, "§6👑 Transferir Liderança",
                    "§7Torna §f" + targetName + " §7o novo líder",
                    "§7(você passará a vice-líder)."));
        }

        if (canKickTarget(viewerRole, targetRole, player.getUniqueId(), targetId)) {
            inv.setItem(15, uiItem(Material.RED_CONCRETE, "§c⛔ Expulsar do Clã",
                    "§7Remove §f" + targetName + " §7do clã.",
                    "§eAbre confirmação."));
        }

        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar aos Membros"));
        player.openInventory(inv);
    }

    private void openJavaClanInvite(Player player, Clan clan, int page) {
        List<Player> candidates = Bukkit.getOnlinePlayers().stream()
                .filter(p -> state.clanOf(p.getUniqueId()).isEmpty())
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .map(Player.class::cast)
                .toList();
        int totalPages = Math.max(1, (candidates.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(candidates.size(), start + PAGE_SIZE);

        Map<Integer, UUID> slotMap = new HashMap<>();
        Inventory inv = Bukkit.createInventory(
                new ClanInviteHolder(clan.id(), safePage, slotMap),
                54,
                Component.text(pagedTitle(TITLE_CLAN_INVITE, safePage, totalPages)));

        if (candidates.isEmpty()) {
            inv.setItem(22, uiItem(Material.PAPER, "§eNenhum jogador sem clã online",
                    "§7Você também pode convidar pelo comando:",
                    "§f/clan convidar <jogador>"));
        } else {
            for (int i = start; i < end; i++) {
                Player target = candidates.get(i);
                int slot = i - start;
                slotMap.put(slot, target.getUniqueId());
                inv.setItem(slot, playerHead(target.getUniqueId(), "§a" + target.getName(),
                        "§7Sem clã · Online agora",
                        "§eClique para enviar convite clicável!"));
            }
        }

        fillBottomBar(inv);
        if (safePage > 0) inv.setItem(45, uiItem(Material.ARROW, "§e⬅ Página anterior"));
        inv.setItem(49, uiItem(Material.ARROW, "§e⬅ Voltar ao Clã"));
        if (safePage + 1 < totalPages) inv.setItem(53, uiItem(Material.ARROW, "§ePróxima página ➡"));
        player.openInventory(inv);
    }

    private void openJavaClanTransfer(Player player, Clan clan, int page) {
        List<UUID> targets = orderedMembers(clan).stream()
                .filter(id -> !id.equals(clan.owner()))
                .toList();
        int totalPages = Math.max(1, (targets.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(targets.size(), start + PAGE_SIZE);

        Map<Integer, UUID> slotMap = new HashMap<>();
        Inventory inv = Bukkit.createInventory(
                new ClanTransferHolder(clan.id(), safePage, slotMap),
                54,
                Component.text(pagedTitle(TITLE_CLAN_TRANSFER, safePage, totalPages)));

        if (targets.isEmpty()) {
            inv.setItem(22, uiItem(Material.PAPER, "§eNenhum outro membro no clã",
                    "§7Convide alguém antes de transferir a liderança."));
        } else {
            for (int i = start; i < end; i++) {
                UUID targetId = targets.get(i);
                int slot = i - start;
                slotMap.put(slot, targetId);
                ClanRole role = clan.roleOf(targetId);
                inv.setItem(slot, playerHead(targetId, "§6👑 " + resolveName(targetId),
                        "§7Cargo atual: §e" + clans.roleLabel(role),
                        "§eClique para transferir liderança"));
            }
        }

        fillBottomBar(inv);
        if (safePage > 0) inv.setItem(45, uiItem(Material.ARROW, "§e⬅ Página anterior"));
        inv.setItem(49, uiItem(Material.ARROW, "§e⬅ Voltar a Editar Clã"));
        if (safePage + 1 < totalPages) inv.setItem(53, uiItem(Material.ARROW, "§ePróxima página ➡"));
        player.openInventory(inv);
    }

    private void openJavaClanTerritory(Player player, Clan clan) {
        Inventory inv = Bukkit.createInventory(new ClanTerritoryHolder(clan.id()), 27, Component.text(TITLE_CLAN_TERRITORY));
        fillFrame(inv);

        long used = clan.claimedBlocks();
        long max = claims.clanMaxBlocks(clan);
        int trusted = state.clanTrustedPlayers(clan.id()).size();

        inv.setItem(4, uiItem(Material.GRASS_BLOCK, "§b🗺 Território [" + clan.tag() + "]",
                "§7Área: §f" + used + "/" + max + " blocos² §8(" + clan.claimAreas().size() + " zonas)",
                "§7Confiáveis extras: §f" + trusted,
                "§7Posição atual: §eX " + player.getLocation().getBlockX() + ", Z " + player.getLocation().getBlockZ()));

        inv.setItem(10, uiItem(Material.NETHERITE_HOE, "§a🪓 Pegar Enxada",
                "§7Exige mão principal vazia.",
                "§7Marque Pos1 (Esq) e Pos2 (Dir)."));
        inv.setItem(11, uiItem(Material.LIME_DYE, "§a✅ Confirmar Seleção",
                "§7Protege a área marcada com a Enxada."));
        inv.setItem(12, uiItem(Material.RED_DYE, "§c❌ Cancelar Seleção",
                "§7Descarta a seleção e recolhe a Enxada."));
        inv.setItem(13, uiItem(Material.GLOWSTONE_DUST, "§e✨ Alternar Borda",
                "§7Liga/desliga poeira nas fronteiras.",
                "§7Visível somente para você."));
        inv.setItem(15, uiItem(Material.TNT, "§c🗑 Remover Área Atual",
                "§7Remove a zona onde você está pisando.",
                "§eAbre confirmação."));
        inv.setItem(16, uiItem(Material.PLAYER_HEAD, "§b🤝 Confiáveis (" + trusted + ")",
                "§7Autorizar ou remover acesso por clique."));

        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar ao Clã"));
        player.openInventory(inv);
    }

    private void openJavaClanTrust(Player player, Clan clan, int page) {
        List<TrustEntry> entries = buildClanTrustEntries(clan);
        int totalPages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(entries.size(), start + PAGE_SIZE);

        Map<Integer, TrustEntry> slotMap = new HashMap<>();
        Inventory inv = Bukkit.createInventory(
                new ClanTrustHolder(clan.id(), safePage, slotMap),
                54,
                Component.text(pagedTitle(TITLE_CLAN_TRUST, safePage, totalPages)));

        if (entries.isEmpty()) {
            inv.setItem(22, uiItem(Material.PAPER, "§eNenhum jogador disponível",
                    "§7Use §f/clan confiar <nick> §7para autorizar offline."));
        } else {
            for (int i = start; i < end; i++) {
                TrustEntry entry = entries.get(i);
                int slot = i - start;
                slotMap.put(slot, entry);
                inv.setItem(slot, playerHead(entry.playerId(),
                        (entry.trusted() ? "§a✓ " : "§e+ ") + entry.name(),
                        entry.trusted() ? "§aAutorizado no território do clã" : "§7Online fora do clã",
                        entry.trusted() ? "§cClique para remover acesso" : "§aClique para autorizar"));
            }
        }

        fillBottomBar(inv);
        if (safePage > 0) inv.setItem(45, uiItem(Material.ARROW, "§e⬅ Página anterior"));
        inv.setItem(49, uiItem(Material.ARROW, "§e⬅ Voltar a Território"));
        if (safePage + 1 < totalPages) inv.setItem(53, uiItem(Material.ARROW, "§ePróxima página ➡"));
        player.openInventory(inv);
    }

    private void openJavaClanDiplomacy(Player player, Clan clan, DiplomacyFilter filter, int page) {
        List<Clan> others = state.clans().stream()
                .filter(other -> !other.id().equals(clan.id()))
                .filter(other -> matchesFilter(clan, other, filter))
                .sorted(Comparator
                        .comparingInt((Clan other) -> relationSortRank(clan, other))
                        .thenComparing(Clan::tag, String.CASE_INSENSITIVE_ORDER))
                .toList();

        int totalPages = Math.max(1, (others.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(others.size(), start + PAGE_SIZE);

        Map<Integer, UUID> slotMap = new HashMap<>();
        Inventory inv = Bukkit.createInventory(
                new ClanDiplomacyHolder(clan.id(), filter, safePage, slotMap),
                54,
                Component.text(pagedTitle(TITLE_CLAN_DIPLOMACY, safePage, totalPages)));

        if (others.isEmpty()) {
            inv.setItem(22, uiItem(Material.PAPER, "§eNenhum clã neste filtro",
                    "§7Altere o filtro abaixo para ver outros clãs."));
        } else {
            for (int i = start; i < end; i++) {
                Clan other = others.get(i);
                int slot = i - start;
                slotMap.put(slot, other.id());
                inv.setItem(slot, diplomacyClanItem(clan, other));
            }
        }

        fillBottomBar(inv);
        if (safePage > 0) inv.setItem(45, uiItem(Material.ARROW, "§e⬅ Página anterior"));
        inv.setItem(47, uiItem(Material.HOPPER, "§bFiltro: §f" + filter.label(),
                "§7Clique para alternar:",
                "§7Todos · Aliados · Inimigos · Neutros"));
        inv.setItem(49, uiItem(Material.ARROW, "§e⬅ Voltar ao Clã"));
        if (safePage + 1 < totalPages) inv.setItem(53, uiItem(Material.ARROW, "§ePróxima página ➡"));
        player.openInventory(inv);
    }

    private void openJavaClanRelation(Player player, Clan source, Clan target, DiplomacyFilter returnFilter, int returnPage) {
        Inventory inv = Bukkit.createInventory(
                new ClanRelationHolder(source.id(), target.id(), returnFilter, returnPage),
                27,
                Component.text(TITLE_CLAN_RELATION));
        fillFrame(inv);

        boolean enemy = state.areEnemies(source.id(), target.id());
        Optional<Alliance> allianceOpt = state.alliance(source.id(), target.id());
        boolean activeAlly = allianceOpt.filter(a -> a.status() == Alliance.Status.ACTIVE).isPresent();
        boolean pendingIncoming = allianceOpt.filter(a -> a.status() == Alliance.Status.PENDING && a.clanB().equals(source.id())).isPresent();
        boolean pendingOutgoing = allianceOpt.filter(a -> a.status() == Alliance.Status.PENDING && a.clanA().equals(source.id())).isPresent();
        boolean truce = allianceOpt.filter(a -> a.status() == Alliance.Status.TRUCE && a.truceUntil() != null && a.truceUntil().isAfter(Instant.now())).isPresent();

        inv.setItem(4, diplomacyClanItem(source, target));

        if (activeAlly) {
            boolean access = allianceOpt.get().accessGranted();
            inv.setItem(10, uiItem(Material.LIME_BANNER, "§a🤝 Aliança Ativa",
                    "§7Vocês são aliados de [" + target.tag() + "]."));
            inv.setItem(11, uiItem(access ? Material.OAK_DOOR : Material.IRON_DOOR,
                    access ? "§a🔓 Acesso Aliado: ATIVO" : "§e🔒 Acesso Aliado: DESATIVADO",
                    "§7Permite construir/abrir baús entre aliados.",
                    "§eClique para alternar"));
            inv.setItem(12, uiItem(Material.ORANGE_CONCRETE, "§c🕊 Romper Aliança",
                    "§7Encerra a aliança e inicia trégua de 72h.",
                    "§eAbre confirmação."));
        } else if (pendingIncoming) {
            inv.setItem(10, uiItem(Material.LIME_BANNER, "§a🤝 Aceitar Pedido de Aliança",
                    "§7[" + target.tag() + "] pediu aliança com vocês.",
                    "§aClique para firmar aliança!"));
            inv.setItem(12, uiItem(Material.ORANGE_CONCRETE, "§eRecusar Pedido",
                    "§7Cancela o pedido pendente."));
        } else if (pendingOutgoing) {
            inv.setItem(10, uiItem(Material.YELLOW_BANNER, "§e⏳ Pedido Enviado",
                    "§7Aguardando resposta de [" + target.tag() + "]."));
            inv.setItem(12, uiItem(Material.ORANGE_CONCRETE, "§eCancelar Pedido",
                    "§7Retira o pedido de aliança."));
        } else {
            inv.setItem(10, uiItem(enemy || truce ? Material.GRAY_DYE : Material.LIME_BANNER,
                    enemy ? "§7🤝 Aliança Bloqueada (Rival)" : truce ? "§7🤝 Aliança em Trégua" : "§a🤝 Pedir Aliança",
                    enemy ? "§cEncerre a rivalidade antes de aliar."
                            : truce ? "§eAguarde o fim da trégua."
                            : "§7Envia pedido de aliança para [" + target.tag() + "]."));
        }

        if (enemy) {
            inv.setItem(14, uiItem(Material.WHITE_BANNER, "§a🏳 Encerrar Rivalidade (Paz)",
                    "§7Remove [" + target.tag() + "] dos inimigos.",
                    "§7Comando: §f/clan paz " + target.tag()));
        } else {
            inv.setItem(14, uiItem(activeAlly ? Material.GRAY_DYE : Material.NETHERITE_SWORD,
                    activeAlly ? "§7⚔ Rivalidade Bloqueada" : "§c⚔ Declarar Inimigo/Rival",
                    activeAlly ? "§eRompa a aliança antes de declarar rivalidade."
                            : "§7Marca [" + target.tag() + "] como rival (bloqueia aliança)."));
        }

        inv.setItem(16, uiItem(Material.BOOK, "§b📖 Ver /clan info " + target.tag(),
                "§7Mostra resumo detalhado no chat."));
        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar à Diplomacia"));
        player.openInventory(inv);
    }

    private void openJavaClanCoffer(Player player, Clan clan) {
        Inventory inv = Bukkit.createInventory(new ClanCofferHolder(clan.id()), 27, Component.text(TITLE_CLAN_COFFER));
        fillFrame(inv);

        String cofferPos = clan.coffer() == null
                ? "§8não definido"
                : "§fX " + clan.coffer().x() + ", Y " + clan.coffer().y() + ", Z " + clan.coffer().z();
        int playerDiamonds = countMaterial(player, Material.DIAMOND);
        String shieldText = state.hasSiegeShield(clan.id(), Instant.now())
                ? "§aAtivo"
                : "§cVulnerável a Carga de Cerco";

        inv.setItem(4, uiItem(Material.DIAMOND_BLOCK, "§b💎 Cofre de [" + clan.tag() + "]",
                "§7Saldo: §b" + clan.cofferDiamonds() + " diamantes",
                "§7Magnetita: " + cofferPos,
                "§7Seus diamantes na bolsa: §f" + playerDiamonds,
                "§7Escudo pós-cerco: " + shieldText));

        inv.setItem(10, uiItem(Material.LODESTONE, "§e🧭 Definir Cofre",
                "§7Olhe para uma Magnetita a até 5 blocos",
                "§7dentro do território do clã."));
        inv.setItem(11, uiItem(Material.DIAMOND, "§bDepositar 1♦",
                "§7Move 1 diamante do inventário ao cofre."));
        ItemStack stack8 = uiItem(Material.DIAMOND, "§bDepositar 8♦",
                "§7Move 8 diamantes ao cofre.");
        stack8.setAmount(8);
        inv.setItem(12, stack8);
        ItemStack stack16 = uiItem(Material.DIAMOND, "§bDepositar 16♦",
                "§7Move 16 diamantes ao cofre.");
        stack16.setAmount(16);
        inv.setItem(13, stack16);
        inv.setItem(14, uiItem(Material.DIAMOND_BLOCK, "§bDepositar Tudo (" + playerDiamonds + "♦)",
                "§7Deposita todos os diamantes da sua bolsa."));
        inv.setItem(16, uiItem(Material.TNT, "§c⚔ Status de Cercos",
                "§7Exibe cercos ativos e tempo de escudo."));

        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar ao Clã"));
        player.openInventory(inv);
    }

    private void openJavaClanExplore(Player player, int page) {
        List<Clan> all = state.clans().stream()
                .sorted(Comparator
                        .comparingInt((Clan c) -> c.members().size()).reversed()
                        .thenComparingLong(Clan::claimedBlocks).reversed()
                        .thenComparing(Clan::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        int totalPages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(all.size(), start + PAGE_SIZE);

        Optional<Clan> viewerClan = state.clanOf(player.getUniqueId());
        boolean viewerManager = viewerClan
                .map(c -> c.roleOf(player.getUniqueId()))
                .map(ClanRole::canManage)
                .orElse(false);

        Map<Integer, UUID> slotMap = new HashMap<>();
        Inventory inv = Bukkit.createInventory(
                new ClanExploreHolder(safePage, slotMap),
                54,
                Component.text(pagedTitle(TITLE_CLAN_EXPLORE, safePage, totalPages)));

        if (all.isEmpty()) {
            inv.setItem(22, uiItem(Material.PAPER, "§eNenhum clã fundado ainda",
                    "§7Seja o primeiro com §f/clan criar <nome> <tag>§7!"));
        } else {
            for (int i = start; i < end; i++) {
                Clan clan = all.get(i);
                int slot = i - start;
                slotMap.put(slot, clan.id());
                SupporterCosmetics.ClanTagColor color = supporters.resolveClanTagColor(clan);
                int online = countOnlineMembers(clan);
                int allies = state.activeAllyIds(clan.id()).size();
                int enemies = state.enemyIds(clan.id()).size();
                int trophies = state.trophiesOfClan(clan.id()).size();

                List<String> lore = new ArrayList<>();
                lore.add("§7Líder: §f" + resolveName(clan.owner()));
                lore.add("§7Membros: §a" + online + "§7/§f" + clan.members().size() + " online");
                lore.add("§7Área: §b" + clan.claimedBlocks() + " blocos² §8(" + clan.claimAreas().size() + " zonas)");
                lore.add("§7Aliados: §a" + allies + " §7· Inimigos: §c" + enemies + " §7· Troféus: §6" + trophies);
                if (viewerClan.isPresent() && !viewerClan.get().id().equals(clan.id())) {
                    lore.add("§7Relação: " + relationBadge(viewerClan.get(), clan));
                }
                lore.add("§eClique esq.: §7ver /clan info " + clan.tag());
                if (viewerManager && viewerClan.isPresent() && !viewerClan.get().id().equals(clan.id())) {
                    lore.add("§bClique dir.: §7abrir diplomacia");
                }
                Material banner = viewerClan.isPresent() && !viewerClan.get().id().equals(clan.id())
                        ? relationBanner(viewerClan.get(), clan)
                        : Material.WHITE_BANNER;
                inv.setItem(slot, uiItem(banner, color.legacyCode() + "[" + clan.tag() + "] §f" + clan.name(),
                        lore.toArray(String[]::new)));
            }
        }

        fillBottomBar(inv);
        if (safePage > 0) inv.setItem(45, uiItem(Material.ARROW, "§e⬅ Página anterior"));
        inv.setItem(49, uiItem(Material.ARROW, "§e⬅ Voltar"));
        if (safePage + 1 < totalPages) inv.setItem(53, uiItem(Material.ARROW, "§ePróxima página ➡"));
        player.openInventory(inv);
    }

    private void openJavaSanctuaryMain(Player player) {
        Inventory inv = Bukkit.createInventory(new SanctuaryMainHolder(), 27, Component.text(TITLE_SANCTUARY_MAIN));
        fillFrame(inv);

        long used = claims.sanctuaryUsedBlocks(player.getUniqueId());
        long max = claims.sanctuaryMaxBlocks();
        List<TerritoryBox> areas = state.sanctuaryAreasOf(player.getUniqueId());
        int trusted = state.sanctuaryTrustedPlayers(player.getUniqueId()).size();

        inv.setItem(4, uiItem(Material.SHIELD, "§a✦ Seu Santuário",
                "§7Área: §f" + used + "/" + max + " blocos² §8(" + areas.size() + " zona(s))",
                "§7Confiáveis: §f" + trusted,
                "§7Proteção: §aENTRY=DENY · PvP OFF · TNT OFF",
                "§7Posição: §eX " + player.getLocation().getBlockX() + ", Z " + player.getLocation().getBlockZ()));

        inv.setItem(10, uiItem(Material.NETHERITE_HOE, "§a🪓 Pegar Enxada",
                "§7Exige mão principal vazia.",
                "§7Marque Pos1 (Esq) e Pos2 (Dir)."));
        inv.setItem(11, uiItem(Material.LIME_DYE, "§a✅ Confirmar Seleção",
                "§7Protege a área marcada com a Enxada."));
        inv.setItem(12, uiItem(Material.RED_DYE, "§c❌ Cancelar Seleção",
                "§7Descarta a seleção e recolhe a Enxada."));
        inv.setItem(13, uiItem(Material.GLOWSTONE_DUST, "§e✨ Alternar Borda",
                "§7Liga/desliga poeira nas fronteiras."));
        inv.setItem(15, uiItem(Material.PLAYER_HEAD, "§b👥 Confiáveis (" + trusted + ")",
                "§7Gerencie quem pode entrar e construir."));
        inv.setItem(16, uiItem(Material.TNT, "§c🗑 Remover Área Atual",
                "§7Remove a zona onde você está pisando.",
                "§eAbre confirmação."));

        inv.setItem(20, uiItem(Material.BOOK, "§e❓ Ajuda (/santuario help)",
                "§7Lista todos os comandos clicáveis no chat."));
        inv.setItem(22, uiItem(Material.ARROW, "§e⬅ Voltar ao /menu"));
        inv.setItem(26, uiItem(Material.BARRIER, "§cFechar"));
        player.openInventory(inv);
    }

    private void openJavaSanctuaryTrust(Player player, int page) {
        List<TrustEntry> entries = buildSanctuaryTrustEntries(player.getUniqueId());
        int totalPages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(entries.size(), start + PAGE_SIZE);

        Map<Integer, TrustEntry> slotMap = new HashMap<>();
        String title = totalPages <= 1 ? TITLE_SANCTUARY_TRUST : pagedTitle("Confiáveis", safePage, totalPages);
        Inventory inv = Bukkit.createInventory(
                new SanctuaryTrustHolder(safePage, slotMap),
                54,
                Component.text(title));

        if (entries.isEmpty()) {
            inv.setItem(22, uiItem(Material.PAPER, "§eNenhum jogador disponível",
                    "§7Use §f/santuario confiar <nick> §7para autorizar offline."));
        } else {
            for (int i = start; i < end; i++) {
                TrustEntry entry = entries.get(i);
                int slot = i - start;
                slotMap.put(slot, entry);
                inv.setItem(slot, playerHead(entry.playerId(),
                        (entry.trusted() ? "§a✓ " : "§e+ ") + entry.name(),
                        entry.trusted() ? "§aConfiável no seu Santuário" : "§7Online agora",
                        entry.trusted() ? "§cClique para remover confiança" : "§aClique para confiar"));
            }
        }

        fillBottomBar(inv);
        if (safePage > 0) inv.setItem(45, uiItem(Material.ARROW, "§e⬅ Página anterior"));
        inv.setItem(49, uiItem(Material.ARROW, "§e⬅ Voltar ao Santuário"));
        if (safePage + 1 < totalPages) inv.setItem(53, uiItem(Material.ARROW, "§ePróxima página ➡"));
        player.openInventory(inv);
    }

    private void openJavaConfirm(Player player, ItemStack summaryItem, Runnable onConfirm, Runnable onCancel) {
        Inventory inv = Bukkit.createInventory(new ConfirmHolder(onConfirm, onCancel), 27, Component.text(TITLE_CONFIRM));
        fillFrame(inv);
        inv.setItem(11, uiItem(Material.LIME_CONCRETE, "§a§l✅ CONFIRMAR", "§7Clique para confirmar esta ação."));
        inv.setItem(13, summaryItem);
        inv.setItem(15, uiItem(Material.RED_CONCRETE, "§c§l✖ CANCELAR", "§7Volta sem alterar nada."));
        player.openInventory(inv);
    }

    private void openJavaDissolveConfirm(Player player, Clan clan) {
        int coffer = clan.cofferDiamonds();
        ItemStack summary = uiItem(Material.TNT, "§c💥 Dissolver [" + clan.tag() + "] " + clan.name() + "?",
                "§7Membros: §f" + clan.members().size() + " §7· Áreas: §f" + clan.claimAreas().size(),
                coffer > 0 ? "§bCofre: " + coffer + "♦ serão devolvidos a você." : "§7Cofre: vazio.",
                "§7Discord: cargos removidos (histórico preservado).",
                "§cEsta ação é permanente!");
        openJavaConfirm(player, summary,
                () -> {
                    player.closeInventory();
                    runSafely(player, () -> {
                        clans.dissolve(clan, player.getUniqueId());
                        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_BREAK_BLOCK, 0.7f, 0.9f);
                    });
                },
                () -> openJavaClanEdit(player, clan));
    }

    private void startPrompt(Player player, PromptKind kind, String pendingName) {
        player.closeInventory();
        activePrompts.put(player.getUniqueId(), new ChatPrompt(kind, pendingName, Instant.now().plus(PROMPT_TIMEOUT)));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.65f, 1.2f);
        switch (kind) {
            case CREATE_NAME -> {
                player.sendMessage("§8────────────────────────────────────────");
                player.sendMessage("§a✦ Criar Clã §7(Passo 1/2)");
                player.sendMessage("§fDigite no chat o §eNOME do clã §7(3 a 32 caracteres).");
                player.sendMessage("§8Digite §ccancelar §8para abortar · expira em 60s.");
                player.sendMessage("§8────────────────────────────────────────");
            }
            case CREATE_TAG -> {
                player.sendMessage("§a✦ Criar Clã §7(Passo 2/2) — Nome: §f" + pendingName);
                player.sendMessage("§fDigite no chat a §eTAG do clã §7(2 a 8 letras ou números, sem espaços).");
                player.sendMessage("§8Digite §ccancelar §8para abortar · expira em 60s.");
            }
            case RENAME -> {
                player.sendMessage("§e✏ Digite no chat o §fNOVO NOME do clã §7(3 a 32 caracteres) ou §ccancelar§7.");
            }
            case RETAG -> {
                player.sendMessage("§b🏷 Digite no chat a §fNOVA TAG do clã §7(2 a 8 letras/números) ou §ccancelar§7.");
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAsyncChat(AsyncChatEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        ChatPrompt prompt = activePrompts.get(playerId);
        if (prompt == null) return;
        if (prompt.expiresAt().isBefore(Instant.now())) {
            activePrompts.remove(playerId, prompt);
            return;
        }
        event.setCancelled(true);
        activePrompts.remove(playerId, prompt);
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> handlePromptInput(player, prompt, text));
    }

    private void handlePromptInput(Player player, ChatPrompt prompt, String text) {
        if (!player.isOnline()) return;
        if (text.equalsIgnoreCase("cancelar") || text.equalsIgnoreCase("sair")) {
            player.sendMessage("§eOperação cancelada.");
            openClan(player);
            return;
        }
        try {
            switch (prompt.kind()) {
                case CREATE_NAME -> {
                    String validName = ClanRules.validateName(text);
                    startPrompt(player, PromptKind.CREATE_TAG, validName);
                }
                case CREATE_TAG -> {
                    Clan created = clans.create(player.getUniqueId(), prompt.pendingName(), text);
                    player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.15f);
                    player.sendMessage("§a✦ Clã §f" + created.name() + " [" + created.tag() + "] §acriado com sucesso!");
                    openClan(player);
                }
                case RENAME -> {
                    Clan clan = requireClan(player);
                    clans.rename(clan, player.getUniqueId(), text);
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
                    openJavaClanEdit(player, clan);
                }
                case RETAG -> {
                    Clan clan = requireClan(player);
                    clans.retag(clan, player.getUniqueId(), text);
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
                    openJavaClanEdit(player, clan);
                }
            }
        } catch (IllegalArgumentException exception) {
            player.sendMessage("§c" + exception.getMessage());
            player.sendMessage("§7Tente novamente no chat ou digite §ccancelar§7.");
            activePrompts.put(player.getUniqueId(), new ChatPrompt(prompt.kind(), prompt.pendingName(), Instant.now().plus(PROMPT_TIMEOUT)));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        activePrompts.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof GuiHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryHolder raw = event.getView().getTopInventory().getHolder();
        if (!(raw instanceof GuiHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) return;

        if (raw instanceof MenuHolder) handleMenuClick(player, slot, event.isRightClick());
        else if (raw instanceof ClanNoneHolder) handleClanNoneClick(player, slot);
        else if (raw instanceof ClanMainHolder holder) handleClanMainClick(player, holder, slot);
        else if (raw instanceof ClanEditHolder holder) handleClanEditClick(player, holder, slot);
        else if (raw instanceof ClanMembersHolder holder) handleClanMembersClick(player, holder, slot);
        else if (raw instanceof ClanMemberActionHolder holder) handleMemberActionClick(player, holder, slot);
        else if (raw instanceof ClanInviteHolder holder) handleClanInviteClick(player, holder, slot);
        else if (raw instanceof ClanTransferHolder holder) handleClanTransferClick(player, holder, slot);
        else if (raw instanceof ClanTerritoryHolder holder) handleClanTerritoryClick(player, holder, slot);
        else if (raw instanceof ClanTrustHolder holder) handleClanTrustClick(player, holder, slot);
        else if (raw instanceof ClanDiplomacyHolder holder) handleClanDiplomacyClick(player, holder, slot);
        else if (raw instanceof ClanRelationHolder holder) handleClanRelationClick(player, holder, slot);
        else if (raw instanceof ClanCofferHolder holder) handleClanCofferClick(player, holder, slot);
        else if (raw instanceof ClanExploreHolder holder) handleClanExploreClick(player, holder, slot, event.isRightClick());
        else if (raw instanceof SanctuaryMainHolder) handleSanctuaryMainClick(player, slot);
        else if (raw instanceof SanctuaryTrustHolder holder) handleSanctuaryTrustClick(player, holder, slot);
        else if (raw instanceof ConfirmHolder holder) {
            if (slot == 11) holder.onConfirm().run();
            else if (slot == 15) holder.onCancel().run();
        }
    }

    private void handleMenuClick(Player player, int slot, boolean rightClick) {
        switch (slot) {
            case 10 -> runCommandClose(player, "tutorial");
            case 11 -> runCommandClose(player, "ponto");
            case 12 -> runCommandClose(player, "tpa");
            case 13 -> runCommandClose(player, "nemeton");
            case 14 -> runCommandClose(player, "mapa");
            case 15 -> runCommandClose(player, "lapide");
            case 16 -> runCommandClose(player, rightClick ? "kit" : "guia");
            case 19 -> openSanctuary(player);
            case 20 -> openClan(player);
            case 21 -> runCommandClose(player, rightClick ? "cerco help" : "cerco status");
            case 22 -> runCommandClose(player, "coroa");
            case 23 -> runCommandClose(player, "mods itens");
            case 24 -> runCommandClose(player, "mochila");
            case 25 -> runCommandClose(player, "apoiador");
            case 30 -> runCommandClose(player, "mercado");
            case 31 -> runCommandClose(player, "troca");
            case 32 -> runCommandClose(player, "menu help");
            case 40 -> player.closeInventory();
            default -> { }
        }
    }

    private void handleClanNoneClick(Player player, int slot) {
        switch (slot) {
            case 11 -> startPrompt(player, PromptKind.CREATE_NAME, null);
            case 13 -> {
                player.closeInventory();
                runSafely(player, () -> {
                    Clan joined = clans.accept(player.getUniqueId());
                    player.sendMessage("§aVocê entrou no clã §f[" + joined.tag() + "] " + joined.name() + "§a.");
                    openClan(player);
                });
            }
            case 15 -> openJavaClanExplore(player, 0);
            case 20 -> runCommandClose(player, "clan help");
            case 22 -> openMenu(player);
            case 24 -> player.closeInventory();
            default -> { }
        }
    }

    private void handleClanMainClick(Player player, ClanMainHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.contains(player.getUniqueId())) {
            openClan(player);
            return;
        }
        ClanRole role = clan.roleOf(player.getUniqueId());
        boolean manager = role != null && role.canManage();
        switch (slot) {
            case 10 -> openJavaClanMembers(player, clan, 0);
            case 11 -> {
                if (!manager) { player.sendMessage("§cApenas líder ou vice-líder pode convidar."); return; }
                openJavaClanInvite(player, clan, 0);
            }
            case 13 -> openJavaClanTerritory(player, clan);
            case 15 -> openJavaClanDiplomacy(player, clan, DiplomacyFilter.ALL, 0);
            case 16 -> openJavaClanCoffer(player, clan);
            case 20 -> {
                if (!manager) { player.sendMessage("§cApenas líder ou vice-líder pode editar o clã."); return; }
                openJavaClanEdit(player, clan);
            }
            case 22 -> openJavaClanExplore(player, 0);
            case 24 -> {
                player.closeInventory();
                Component suggestion = Component.text("💬 Clique aqui para escrever no chat de [" + clan.tag() + "]", TextColor.color(0x4ADE80), TextDecoration.BOLD)
                        .clickEvent(ClickEvent.suggestCommand("/clan chat "))
                        .hoverEvent(HoverEvent.showText(Component.text("Preenche /clan chat no seu chat", NamedTextColor.GRAY)));
                player.sendMessage(suggestion);
            }
            case 30 -> runCommandClose(player, "clan help");
            case 31 -> openMenu(player);
            case 32 -> {
                if (clan.owner().equals(player.getUniqueId())) {
                    openJavaClanEdit(player, clan);
                    return;
                }
                openJavaConfirm(player,
                        uiItem(Material.DARK_OAK_DOOR, "§c🚪 Sair de [" + clan.tag() + "]?",
                                "§7Você perderá acesso ao território do clã."),
                        () -> {
                            player.closeInventory();
                            runSafely(player, () -> {
                                clans.leave(player.getUniqueId());
                                player.sendMessage("§eVocê saiu do clã.");
                            });
                        },
                        () -> openJavaClanMain(player, clan));
            }
            case 40 -> player.closeInventory();
            default -> { }
        }
    }

    private void handleClanEditClick(Player player, ClanEditHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.contains(player.getUniqueId())) { openClan(player); return; }
        boolean leader = clan.owner().equals(player.getUniqueId());
        boolean manager = clan.roleOf(player.getUniqueId()) != null && clan.roleOf(player.getUniqueId()).canManage();
        switch (slot) {
            case 10 -> {
                if (!leader) { player.sendMessage("§cApenas o líder pode renomear o clã."); return; }
                startPrompt(player, PromptKind.RENAME, null);
            }
            case 11 -> {
                if (!leader) { player.sendMessage("§cApenas o líder pode alterar a tag do clã."); return; }
                startPrompt(player, PromptKind.RETAG, null);
            }
            case 13 -> {
                if (!manager) { player.sendMessage("§cApenas líder ou vice-líder pode escolher a cor da tag."); return; }
                supporters.openClanColorSelector(player);
            }
            case 15 -> {
                if (!leader) { player.sendMessage("§cApenas o líder pode transferir a liderança."); return; }
                openJavaClanTransfer(player, clan, 0);
            }
            case 16 -> {
                if (!leader) { player.sendMessage("§cApenas o líder pode dissolver o clã."); return; }
                openJavaDissolveConfirm(player, clan);
            }
            case 22 -> openJavaClanMain(player, clan);
            default -> { }
        }
    }

    private void handleClanMembersClick(Player player, ClanMembersHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.contains(player.getUniqueId())) { openClan(player); return; }
        if (slot == 45 && holder.page() > 0) { openJavaClanMembers(player, clan, holder.page() - 1); return; }
        if (slot == 49) { openJavaClanMain(player, clan); return; }
        if (slot == 53) { openJavaClanMembers(player, clan, holder.page() + 1); return; }
        UUID targetId = holder.slots().get(slot);
        if (targetId == null) return;
        ClanRole viewerRole = clan.roleOf(player.getUniqueId());
        ClanRole targetRole = clan.roleOf(targetId);
        if (!canManageTarget(viewerRole, targetRole, player.getUniqueId(), targetId)) return;
        openJavaMemberAction(player, clan, targetId);
    }

    private void handleMemberActionClick(Player player, ClanMemberActionHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.contains(player.getUniqueId())) { openClan(player); return; }
        UUID targetId = holder.targetId();
        String targetName = resolveName(targetId);
        switch (slot) {
            case 11 -> {
                ClanRole targetRole = clan.roleOf(targetId);
                runSafely(player, () -> {
                    if (targetRole == ClanRole.MEMBER) {
                        clans.promote(clan, player.getUniqueId(), targetId);
                        player.sendMessage("§a" + targetName + " promovido a Vice-Líder.");
                    } else if (targetRole == ClanRole.OFFICER) {
                        clans.demote(clan, player.getUniqueId(), targetId);
                        player.sendMessage("§e" + targetName + " rebaixado a Membro.");
                    }
                });
                openJavaMemberAction(player, clan, targetId);
            }
            case 13 -> {
                if (!clan.owner().equals(player.getUniqueId())) return;
                openJavaConfirm(player,
                        uiItem(Material.GOLDEN_HELMET, "§6👑 Transferir liderança para " + targetName + "?",
                                "§7Você passará a Vice-Líder de [" + clan.tag() + "]."),
                        () -> {
                            runSafely(player, () -> clans.transferLeadership(clan, player.getUniqueId(), targetId));
                            openJavaClanMain(player, clan);
                        },
                        () -> openJavaMemberAction(player, clan, targetId));
            }
            case 15 -> openJavaConfirm(player,
                    uiItem(Material.RED_CONCRETE, "§c⛔ Expulsar " + targetName + "?",
                            "§7Remove este jogador do clã [" + clan.tag() + "]."),
                    () -> {
                        runSafely(player, () -> {
                            clans.kick(clan, player.getUniqueId(), targetId);
                            player.sendMessage("§e" + targetName + " removido do clã.");
                        });
                        openJavaClanMembers(player, clan, 0);
                    },
                    () -> openJavaMemberAction(player, clan, targetId));
            case 22 -> openJavaClanMembers(player, clan, 0);
            default -> { }
        }
    }

    private void handleClanInviteClick(Player player, ClanInviteHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.contains(player.getUniqueId())) { openClan(player); return; }
        if (slot == 45 && holder.page() > 0) { openJavaClanInvite(player, clan, holder.page() - 1); return; }
        if (slot == 49) { openJavaClanMain(player, clan); return; }
        if (slot == 53) { openJavaClanInvite(player, clan, holder.page() + 1); return; }
        UUID targetId = holder.slots().get(slot);
        if (targetId == null) return;
        runSafely(player, () -> {
            clans.invite(clan, player.getUniqueId(), targetId);
            player.sendMessage("§aConvite enviado para §f" + resolveName(targetId) + "§a.");
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.25f);
        });
        openJavaClanInvite(player, clan, holder.page());
    }

    private void handleClanTransferClick(Player player, ClanTransferHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.owner().equals(player.getUniqueId())) { openClan(player); return; }
        if (slot == 45 && holder.page() > 0) { openJavaClanTransfer(player, clan, holder.page() - 1); return; }
        if (slot == 49) { openJavaClanEdit(player, clan); return; }
        if (slot == 53) { openJavaClanTransfer(player, clan, holder.page() + 1); return; }
        UUID targetId = holder.slots().get(slot);
        if (targetId == null) return;
        String targetName = resolveName(targetId);
        openJavaConfirm(player,
                uiItem(Material.GOLDEN_HELMET, "§6👑 Passar liderança para " + targetName + "?",
                        "§7Você passará a Vice-Líder de [" + clan.tag() + "]."),
                () -> {
                    runSafely(player, () -> clans.transferLeadership(clan, player.getUniqueId(), targetId));
                    openJavaClanMain(player, clan);
                },
                () -> openJavaClanTransfer(player, clan, holder.page()));
    }

    private void handleClanTerritoryClick(Player player, ClanTerritoryHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.contains(player.getUniqueId())) { openClan(player); return; }
        switch (slot) {
            case 10 -> { player.closeInventory(); runSafely(player, () -> claimWand.giveWand(player, ClaimWandService.Mode.CLAN)); }
            case 11 -> { player.closeInventory(); runSafely(player, () -> claimWand.confirmSelection(player)); }
            case 12 -> { player.closeInventory(); runSafely(player, () -> claimWand.cancelSelection(player, true)); }
            case 13 -> { player.closeInventory(); runSafely(player, () -> claimWand.toggleBorder(player, ClaimWandService.Mode.CLAN)); }
            case 15 -> openJavaConfirm(player,
                    uiItem(Material.TNT, "§c🗑 Remover área atual do Clã?",
                            "§7Posição: X " + player.getLocation().getBlockX() + ", Z " + player.getLocation().getBlockZ(),
                            "§7Remove a proteção da zona onde você está."),
                    () -> {
                        player.closeInventory();
                        runSafely(player, () -> {
                            TerritoryBox removed = claims.removeClanAreaAt(clan, player.getUniqueId(), player.getLocation());
                            player.sendMessage("§eÁrea do clã removida (" + removed.width() + "×" + removed.depth() + " = " + removed.area() + " blocos²).");
                        });
                    },
                    () -> openJavaClanTerritory(player, clan));
            case 16 -> {
                if (clan.roleOf(player.getUniqueId()) == null || !clan.roleOf(player.getUniqueId()).canManage()) {
                    player.sendMessage("§cApenas líder ou vice-líder gerencia confiáveis do clã.");
                    return;
                }
                openJavaClanTrust(player, clan, 0);
            }
            case 22 -> openJavaClanMain(player, clan);
            default -> { }
        }
    }

    private void handleClanTrustClick(Player player, ClanTrustHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.contains(player.getUniqueId())) { openClan(player); return; }
        if (slot == 45 && holder.page() > 0) { openJavaClanTrust(player, clan, holder.page() - 1); return; }
        if (slot == 49) { openJavaClanTerritory(player, clan); return; }
        if (slot == 53) { openJavaClanTrust(player, clan, holder.page() + 1); return; }
        TrustEntry entry = holder.slots().get(slot);
        if (entry == null) return;
        runSafely(player, () -> {
            boolean add = !entry.trusted();
            claims.trustClan(clan, player.getUniqueId(), entry.playerId(), add);
            player.sendMessage(add
                    ? "§a" + entry.name() + " autorizado no território do clã."
                    : "§eAcesso de " + entry.name() + " removido.");
        });
        openJavaClanTrust(player, clan, holder.page());
    }

    private void handleClanDiplomacyClick(Player player, ClanDiplomacyHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.contains(player.getUniqueId())) { openClan(player); return; }
        if (slot == 45 && holder.page() > 0) { openJavaClanDiplomacy(player, clan, holder.filter(), holder.page() - 1); return; }
        if (slot == 47) { openJavaClanDiplomacy(player, clan, holder.filter().next(), 0); return; }
        if (slot == 49) { openJavaClanMain(player, clan); return; }
        if (slot == 53) { openJavaClanDiplomacy(player, clan, holder.filter(), holder.page() + 1); return; }
        UUID targetId = holder.slots().get(slot);
        if (targetId == null) return;
        Clan target = state.clan(targetId).orElse(null);
        if (target == null) { openJavaClanDiplomacy(player, clan, holder.filter(), holder.page()); return; }
        openJavaClanRelation(player, clan, target, holder.filter(), holder.page());
    }

    private void handleClanRelationClick(Player player, ClanRelationHolder holder, int slot) {
        Clan source = state.clan(holder.sourceId()).orElse(null);
        Clan target = state.clan(holder.targetId()).orElse(null);
        if (source == null || target == null || !source.contains(player.getUniqueId())) { openClan(player); return; }
        Optional<Alliance> allianceOpt = state.alliance(source.id(), target.id());
        boolean activeAlly = allianceOpt.filter(a -> a.status() == Alliance.Status.ACTIVE).isPresent();
        boolean pending = allianceOpt.filter(a -> a.status() == Alliance.Status.PENDING).isPresent();
        boolean enemy = state.areEnemies(source.id(), target.id());

        switch (slot) {
            case 10 -> {
                if (activeAlly) return;
                runSafely(player, () -> {
                    Alliance result = alliances.requestOrAccept(source, target, player.getUniqueId());
                    player.sendMessage(result.status() == Alliance.Status.ACTIVE
                            ? "§aAliança firmada com [" + target.tag() + "]!"
                            : "§ePedido de aliança enviado para [" + target.tag() + "].");
                });
                openJavaClanRelation(player, source, target, holder.returnFilter(), holder.returnPage());
            }
            case 11 -> {
                if (!activeAlly) return;
                boolean next = !allianceOpt.get().accessGranted();
                runSafely(player, () -> {
                    alliances.setAccess(source, target, player.getUniqueId(), next);
                    player.sendMessage(next ? "§aAcesso aliado ativado." : "§eAcesso aliado desativado.");
                });
                openJavaClanRelation(player, source, target, holder.returnFilter(), holder.returnPage());
            }
            case 12 -> {
                if (pending) {
                    runSafely(player, () -> alliances.breakAlliance(source, target, player.getUniqueId()));
                    openJavaClanRelation(player, source, target, holder.returnFilter(), holder.returnPage());
                    return;
                }
                if (!activeAlly) return;
                openJavaConfirm(player,
                        uiItem(Material.ORANGE_CONCRETE, "§c🕊 Romper aliança com [" + target.tag() + "]?",
                                "§7Inicia uma trégua automática de 72 horas."),
                        () -> {
                            runSafely(player, () -> {
                                alliances.breakAlliance(source, target, player.getUniqueId());
                                player.sendMessage("§eAliança rompida; trégua iniciada.");
                            });
                            openJavaClanRelation(player, source, target, holder.returnFilter(), holder.returnPage());
                        },
                        () -> openJavaClanRelation(player, source, target, holder.returnFilter(), holder.returnPage()));
            }
            case 14 -> {
                if (enemy) {
                    runSafely(player, () -> alliances.removeEnemy(source, target, player.getUniqueId()));
                    openJavaClanRelation(player, source, target, holder.returnFilter(), holder.returnPage());
                    return;
                }
                if (activeAlly) {
                    player.sendMessage("§cRompa a aliança ativa antes de declarar rivalidade.");
                    return;
                }
                openJavaConfirm(player,
                        uiItem(Material.NETHERITE_SWORD, "§c⚔ Declarar [" + target.tag() + "] como rival?",
                                "§7Alianças ficam bloqueadas enquanto",
                                "§7a rivalidade estiver ativa."),
                        () -> {
                            runSafely(player, () -> alliances.declareEnemy(source, target, player.getUniqueId()));
                            openJavaClanRelation(player, source, target, holder.returnFilter(), holder.returnPage());
                        },
                        () -> openJavaClanRelation(player, source, target, holder.returnFilter(), holder.returnPage()));
            }
            case 16 -> runCommandClose(player, "clan info " + target.tag());
            case 22 -> openJavaClanDiplomacy(player, source, holder.returnFilter(), holder.returnPage());
            default -> { }
        }
    }

    private void handleClanCofferClick(Player player, ClanCofferHolder holder, int slot) {
        Clan clan = state.clan(holder.clanId()).orElse(null);
        if (clan == null || !clan.contains(player.getUniqueId())) { openClan(player); return; }
        switch (slot) {
            case 10 -> { player.closeInventory(); runSafely(player, () -> defineCoffer(player, clan)); }
            case 11 -> { runSafely(player, () -> depositCoffer(player, clan, 1)); openJavaClanCoffer(player, clan); }
            case 12 -> { runSafely(player, () -> depositCoffer(player, clan, 8)); openJavaClanCoffer(player, clan); }
            case 13 -> { runSafely(player, () -> depositCoffer(player, clan, 16)); openJavaClanCoffer(player, clan); }
            case 14 -> {
                int all = countMaterial(player, Material.DIAMOND);
                runSafely(player, () -> depositCoffer(player, clan, all));
                openJavaClanCoffer(player, clan);
            }
            case 16 -> runCommandClose(player, "cerco status");
            case 22 -> openJavaClanMain(player, clan);
            default -> { }
        }
    }

    private void handleClanExploreClick(Player player, ClanExploreHolder holder, int slot, boolean rightClick) {
        if (slot == 45 && holder.page() > 0) { openJavaClanExplore(player, holder.page() - 1); return; }
        if (slot == 49) { openClan(player); return; }
        if (slot == 53) { openJavaClanExplore(player, holder.page() + 1); return; }
        UUID targetId = holder.slots().get(slot);
        if (targetId == null) return;
        Clan target = state.clan(targetId).orElse(null);
        if (target == null) { openJavaClanExplore(player, holder.page()); return; }
        if (rightClick) {
            Optional<Clan> own = state.clanOf(player.getUniqueId());
            if (own.isPresent() && !own.get().id().equals(target.id())
                    && own.get().roleOf(player.getUniqueId()) != null
                    && own.get().roleOf(player.getUniqueId()).canManage()) {
                openJavaClanRelation(player, own.get(), target, DiplomacyFilter.ALL, 0);
                return;
            }
        }
        runCommandClose(player, "clan info " + target.tag());
    }

    private void handleSanctuaryMainClick(Player player, int slot) {
        switch (slot) {
            case 10 -> { player.closeInventory(); runSafely(player, () -> claimWand.giveWand(player, ClaimWandService.Mode.SANCTUARY)); }
            case 11 -> { player.closeInventory(); runSafely(player, () -> claimWand.confirmSelection(player)); }
            case 12 -> { player.closeInventory(); runSafely(player, () -> claimWand.cancelSelection(player, true)); }
            case 13 -> { player.closeInventory(); runSafely(player, () -> claimWand.toggleBorder(player, ClaimWandService.Mode.SANCTUARY)); }
            case 15 -> openJavaSanctuaryTrust(player, 0);
            case 16 -> openJavaConfirm(player,
                    uiItem(Material.TNT, "§c🗑 Remover área atual do Santuário?",
                            "§7Posição: X " + player.getLocation().getBlockX() + ", Z " + player.getLocation().getBlockZ(),
                            "§7Remove a proteção da zona onde você está."),
                    () -> {
                        player.closeInventory();
                        runSafely(player, () -> {
                            TerritoryBox removed = claims.removeSanctuaryAreaAt(player.getUniqueId(), player.getLocation());
                            player.sendMessage("§eÁrea removida do santuário (" + removed.width() + "×" + removed.depth() + " = " + removed.area() + " blocos²).");
                        });
                    },
                    () -> openJavaSanctuaryMain(player));
            case 20 -> runCommandClose(player, "santuario help");
            case 22 -> openMenu(player);
            case 26 -> player.closeInventory();
            default -> { }
        }
    }

    private void handleSanctuaryTrustClick(Player player, SanctuaryTrustHolder holder, int slot) {
        if (slot == 45 && holder.page() > 0) { openJavaSanctuaryTrust(player, holder.page() - 1); return; }
        if (slot == 49) { openJavaSanctuaryMain(player); return; }
        if (slot == 53) { openJavaSanctuaryTrust(player, holder.page() + 1); return; }
        TrustEntry entry = holder.slots().get(slot);
        if (entry == null) return;
        runSafely(player, () -> {
            boolean add = !entry.trusted();
            claims.trust(player.getUniqueId(), entry.playerId(), add);
            player.sendMessage(add
                    ? "§a" + entry.name() + " adicionado aos confiáveis do seu Santuário."
                    : "§e" + entry.name() + " removido dos confiáveis do seu Santuário.");
        });
        openJavaSanctuaryTrust(player, holder.page());
    }

    private void openBedrockMenu(Player player) {
        BedrockForms.sendSimple(plugin, player, "Painel do Nemeton",
                "Tudo que você precisa por interface ou comando.\n\nSantuário = paz impenetrável (ENTRY=DENY).\nClã = PvP 24/7, Cerco TNT, Troféus e Coroa.",
                index -> {
                    switch (index) {
                        case 0 -> player.performCommand("tutorial");
                        case 1 -> player.performCommand("ponto");
                        case 2 -> player.performCommand("tpa");
                        case 3 -> openSanctuary(player);
                        case 4 -> openClan(player);
                        case 5 -> player.performCommand("mercado");
                        case 6 -> player.performCommand("troca");
                        case 7 -> player.performCommand("coroa");
                        case 8 -> player.performCommand("cerco status");
                        case 9 -> player.performCommand("mods itens");
                        case 10 -> player.performCommand("apoiador");
                        case 11 -> player.performCommand("guia");
                        case 12 -> player.performCommand("mapa");
                        case 13 -> player.performCommand("mochila");
                        case 14 -> player.performCommand("lapide");
                        case 15 -> player.performCommand("nemeton");
                        default -> { }
                    }
                },
                "✦ Jornada (/tutorial)", "📍 Checkpoints (/ponto)", "🧭 Teleporte (/tpa)",
                "🛡 Santuário", "⚔ Clãs", "🏪 Mercado da Mara", "🤝 Troca",
                "👑 Coroa da Clareira", "💣 Cerco 24/7", "⚒ Receitas 3×3",
                "✨ Apoiador (0% P2W)", "📖 Guia", "🗺 Mapa", "🎒 Mochila",
                "🪦 Lápide", "🌳 Clareira (/nemeton)", "Fechar");
    }

    private void openBedrockClanNone(Player player) {
        Optional<Clan> invite = clans.pendingInvite(player.getUniqueId());
        String content = "Você ainda não pertence a um clã. Seu santuário pessoal continua inviolável."
                + invite.map(c -> "\n\nConvite pendente: [" + c.tag() + "] " + c.name()).orElse("");
        BedrockForms.sendSimple(plugin, player, "Clãs", content, index -> {
            switch (index) {
                case 0 -> openBedrockClanCreate(player);
                case 1 -> runSafely(player, () -> {
                    Clan joined = clans.accept(player.getUniqueId());
                    player.sendMessage("§aVocê entrou no clã [" + joined.tag() + "] " + joined.name() + ".");
                });
                case 2 -> openBedrockClanExplore(player, 0);
                case 3 -> player.performCommand("clan help");
                default -> { }
            }
        }, "➕ Criar clã", invite.isPresent() ? "✅ Aceitar [" + invite.get().tag() + "]" : "📨 Aceitar convite",
                "🌍 Explorar clãs (" + state.clans().size() + ")", "❓ Ajuda", "Fechar");
    }

    private void openBedrockClanCreate(Player player) {
        BedrockForms.sendInput(plugin, player, "Criar Clã", values -> runSafely(player, () -> {
            String name = values.isEmpty() ? "" : values.get(0).trim();
            String tag = values.size() < 2 ? "" : values.get(1).trim();
            Clan created = clans.create(player.getUniqueId(), name.replace('_', ' '), tag);
            player.sendMessage("§aClã " + created.name() + " [" + created.tag() + "] criado!");
        }), new BedrockForms.Input("Nome do clã (3–32 chars)", "Guardiões do Nemeton"),
                new BedrockForms.Input("Tag curta (2–8 chars)", "GN"));
    }

    private void openBedrockClanMain(Player player, Clan clan) {
        ClanRole role = clan.roleOf(player.getUniqueId());
        String status = "Clã: " + clan.name() + " [" + clan.tag() + "]\n"
                + "Cargo: " + (role == null ? "-" : clans.roleLabel(role)) + "\n"
                + "Líder: " + resolveName(clan.owner()) + "\n"
                + "Membros: " + countOnlineMembers(clan) + "/" + clan.members().size() + " online\n"
                + "Área: " + clan.claimedBlocks() + "/" + claims.clanMaxBlocks(clan) + " blocos²\n"
                + "Aliados: " + state.activeAllyIds(clan.id()).size() + " · Inimigos: " + state.enemyIds(clan.id()).size() + "\n"
                + "Cofre: " + clan.cofferDiamonds() + " diamantes";
        BedrockForms.sendSimple(plugin, player, "Clã [" + clan.tag() + "]", status, index -> {
            switch (index) {
                case 0 -> player.performCommand("clan info");
                case 1 -> openBedrockClanMembers(player, clan);
                case 2 -> openBedrockClanInvite(player, clan);
                case 3 -> openBedrockClanTerritory(player, clan);
                case 4 -> openBedrockClanDiplomacy(player, clan, 0);
                case 5 -> openBedrockClanCoffer(player, clan);
                case 6 -> openBedrockClanEdit(player, clan);
                case 7 -> openBedrockClanExplore(player, 0);
                case 8 -> openBedrockLeaveOrDissolve(player, clan);
                default -> { }
            }
        }, "📖 Info", "👥 Membros", "📨 Convidar", "🗺 Território", "🤝 Diplomacia",
                "💎 Cofre & Guerra", "⚙ Editar Clã", "🌍 Explorar Clãs",
                clan.owner().equals(player.getUniqueId()) ? "💥 Dissolver Clã" : "🚪 Sair do Clã", "Fechar");
    }

    private void openBedrockClanEdit(Player player, Clan clan) {
        BedrockForms.sendSimple(plugin, player, "Editar Clã [" + clan.tag() + "]",
                "Nome atual: " + clan.name() + "\nTag atual: [" + clan.tag() + "]\nCor da tag: " + supporters.resolveClanTagColor(clan).displayName(),
                index -> {
                    switch (index) {
                        case 0 -> BedrockForms.sendInput(plugin, player, "Renomear Clã", values -> runSafely(player, () -> {
                            clans.rename(clan, player.getUniqueId(), values.isEmpty() ? "" : values.getFirst());
                        }), new BedrockForms.Input("Novo nome (3–32 chars)", clan.name(), clan.name()));
                        case 1 -> BedrockForms.sendInput(plugin, player, "Alterar Tag", values -> runSafely(player, () -> {
                            clans.retag(clan, player.getUniqueId(), values.isEmpty() ? "" : values.getFirst());
                        }), new BedrockForms.Input("Nova tag (2–8 chars)", clan.tag(), clan.tag()));
                        case 2 -> supporters.openClanColorSelector(player);
                        case 3 -> openBedrockClanTransfer(player, clan);
                        case 4 -> openBedrockDissolveConfirm(player, clan);
                        case 5 -> openBedrockClanMain(player, clan);
                        default -> { }
                    }
                }, "✏ Renomear", "🏷 Alterar Tag", "🎨 Cor da Tag (Apoiador)", "👑 Transferir Liderança", "💥 Dissolver Clã", "⬅ Voltar");
    }

    private void openBedrockClanMembers(Player player, Clan clan) {
        List<UUID> members = orderedMembers(clan);
        List<String> buttons = new ArrayList<>();
        for (UUID id : members) {
            buttons.add(resolveName(id) + " (" + clans.roleLabel(clan.roleOf(id)) + (isOnline(id) ? " · Online)" : ")"));
        }
        int backIdx = buttons.size();
        buttons.add("⬅ Voltar");
        BedrockForms.sendSimple(plugin, player, "Membros (" + members.size() + ")",
                "Toque em um membro para gerenciar:", index -> {
                    if (index >= 0 && index < members.size()) {
                        UUID targetId = members.get(index);
                        if (canManageTarget(clan.roleOf(player.getUniqueId()), clan.roleOf(targetId), player.getUniqueId(), targetId)) {
                            openBedrockMemberAction(player, clan, targetId);
                        } else {
                            openBedrockClanMembers(player, clan);
                        }
                    } else if (index == backIdx) {
                        openBedrockClanMain(player, clan);
                    }
                }, buttons.toArray(String[]::new));
    }

    private void openBedrockMemberAction(Player player, Clan clan, UUID targetId) {
        ClanRole viewerRole = clan.roleOf(player.getUniqueId());
        ClanRole targetRole = clan.roleOf(targetId);
        String name = resolveName(targetId);
        List<String> buttons = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (viewerRole == ClanRole.LEADER && targetRole == ClanRole.MEMBER) {
            buttons.add("⬆ Promover a Vice-Líder");
            actions.add(() -> runSafely(player, () -> { clans.promote(clan, player.getUniqueId(), targetId); player.sendMessage("§aCargo atualizado."); }));
        } else if (viewerRole == ClanRole.LEADER && targetRole == ClanRole.OFFICER) {
            buttons.add("⬇ Rebaixar a Membro");
            actions.add(() -> runSafely(player, () -> { clans.demote(clan, player.getUniqueId(), targetId); player.sendMessage("§eRebaixado a Membro."); }));
        }
        if (viewerRole == ClanRole.LEADER) {
            buttons.add("👑 Transferir Liderança");
            actions.add(() -> BedrockForms.sendModal(plugin, player, "Transferir Liderança?",
                    "Passar a liderança de [" + clan.tag() + "] para " + name + "?", "Confirmar", "Cancelar",
                    ok -> { if (ok) runSafely(player, () -> clans.transferLeadership(clan, player.getUniqueId(), targetId)); }));
        }
        if (canKickTarget(viewerRole, targetRole, player.getUniqueId(), targetId)) {
            buttons.add("⛔ Expulsar");
            actions.add(() -> BedrockForms.sendModal(plugin, player, "Expulsar " + name + "?",
                    "Remover " + name + " do clã [" + clan.tag() + "]?", "Expulsar", "Cancelar",
                    ok -> { if (ok) runSafely(player, () -> { clans.kick(clan, player.getUniqueId(), targetId); player.sendMessage("§eMembro removido."); }); }));
        }
        buttons.add("⬅ Voltar");
        actions.add(() -> openBedrockClanMembers(player, clan));
        BedrockForms.sendSimple(plugin, player, "Membro • " + name, "Cargo atual: " + clans.roleLabel(targetRole),
                index -> { if (index >= 0 && index < actions.size()) actions.get(index).run(); },
                buttons.toArray(String[]::new));
    }

    private void openBedrockClanTransfer(Player player, Clan clan) {
        List<UUID> targets = orderedMembers(clan).stream().filter(id -> !id.equals(clan.owner())).toList();
        if (targets.isEmpty()) {
            player.sendMessage("§eNenhum outro membro disponível para receber a liderança.");
            return;
        }
        List<String> buttons = new ArrayList<>();
        targets.forEach(id -> buttons.add(resolveName(id) + " (" + clans.roleLabel(clan.roleOf(id)) + ")"));
        buttons.add("⬅ Voltar");
        BedrockForms.sendSimple(plugin, player, "Transferir Liderança", "Escolha o novo líder:", index -> {
            if (index >= 0 && index < targets.size()) {
                UUID targetId = targets.get(index);
                BedrockForms.sendModal(plugin, player, "Confirmar transferência",
                        "Tornar " + resolveName(targetId) + " o líder de [" + clan.tag() + "]?", "Confirmar", "Cancelar",
                        ok -> { if (ok) runSafely(player, () -> clans.transferLeadership(clan, player.getUniqueId(), targetId)); });
            } else {
                openBedrockClanEdit(player, clan);
            }
        }, buttons.toArray(String[]::new));
    }

    private void openBedrockClanInvite(Player player, Clan clan) {
        List<Player> candidates = Bukkit.getOnlinePlayers().stream()
                .filter(p -> state.clanOf(p.getUniqueId()).isEmpty())
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .map(Player.class::cast)
                .toList();
        List<String> buttons = new ArrayList<>();
        candidates.forEach(p -> buttons.add("📨 Convidar " + p.getName()));
        int manualIdx = buttons.size();
        buttons.add("✏ Digitar nick");
        int backIdx = buttons.size();
        buttons.add("⬅ Voltar");
        BedrockForms.sendSimple(plugin, player, "Convidar para [" + clan.tag() + "]",
                candidates.isEmpty() ? "Nenhum jogador sem clã online agora." : "Toque em um jogador online para convidar:",
                index -> {
                    if (index >= 0 && index < candidates.size()) {
                        Player target = candidates.get(index);
                        runSafely(player, () -> {
                            clans.invite(clan, player.getUniqueId(), target.getUniqueId());
                            player.sendMessage("§aConvite enviado para " + target.getName() + ".");
                        });
                    } else if (index == manualIdx) {
                        BedrockForms.sendInput(plugin, player, "Convidar Jogador", values -> runSafely(player, () -> {
                            String nick = values.isEmpty() ? "" : values.getFirst().trim();
                            if (nick.isBlank()) throw new IllegalArgumentException("Informe um jogador.");
                            clans.invite(clan, player.getUniqueId(), Bukkit.getOfflinePlayer(nick).getUniqueId());
                            player.sendMessage("§aConvite enviado para " + nick + ".");
                        }), new BedrockForms.Input("Nick exato", "Jogador"));
                    } else if (index == backIdx) {
                        openBedrockClanMain(player, clan);
                    }
                }, buttons.toArray(String[]::new));
    }

    private void openBedrockClanTerritory(Player player, Clan clan) {
        String info = "Área: " + clan.claimedBlocks() + "/" + claims.clanMaxBlocks(clan) + " blocos² (" + clan.claimAreas().size() + " zonas)\n"
                + "Confiáveis extras: " + state.clanTrustedPlayers(clan.id()).size();
        BedrockForms.sendSimple(plugin, player, "Território [" + clan.tag() + "]", info, index -> {
            switch (index) {
                case 0 -> runSafely(player, () -> claimWand.giveWand(player, ClaimWandService.Mode.CLAN));
                case 1 -> runSafely(player, () -> claimWand.confirmSelection(player));
                case 2 -> runSafely(player, () -> claimWand.cancelSelection(player, true));
                case 3 -> runSafely(player, () -> claimWand.toggleBorder(player, ClaimWandService.Mode.CLAN));
                case 4 -> BedrockForms.sendModal(plugin, player, "Remover área atual?",
                        "Remover a proteção da zona do clã na sua posição atual?", "Remover", "Cancelar",
                        ok -> {
                            if (ok) runSafely(player, () -> {
                                TerritoryBox removed = claims.removeClanAreaAt(clan, player.getUniqueId(), player.getLocation());
                                player.sendMessage("§eÁrea removida (" + removed.area() + " blocos²).");
                            });
                        });
                case 5 -> openBedrockClanTrust(player, clan, 0);
                case 6 -> openBedrockClanMain(player, clan);
                default -> { }
            }
        }, "🪓 Pegar Enxada", "✅ Confirmar", "❌ Cancelar", "✨ Alternar Borda", "🗑 Remover Área Atual", "🤝 Confiáveis", "⬅ Voltar");
    }

    private void openBedrockClanTrust(Player player, Clan clan, int page) {
        List<TrustEntry> entries = buildClanTrustEntries(clan);
        int totalPages = Math.max(1, (entries.size() + BEDROCK_PAGE_SIZE - 1) / BEDROCK_PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * BEDROCK_PAGE_SIZE;
        int end = Math.min(entries.size(), start + BEDROCK_PAGE_SIZE);
        List<TrustEntry> slice = entries.subList(start, end);

        List<String> buttons = new ArrayList<>();
        for (TrustEntry entry : slice) {
            buttons.add((entry.trusted() ? "❌ Remover: " : "✅ Autorizar: ") + entry.name());
        }
        int manualIdx = buttons.size();
        buttons.add("✏ Digitar nick");
        int nextIdx = safePage + 1 < totalPages ? buttons.size() : -1;
        if (nextIdx >= 0) buttons.add("➡ Próxima página");
        int backIdx = buttons.size();
        buttons.add("⬅ Voltar");

        BedrockForms.sendSimple(plugin, player, "Confiáveis [" + clan.tag() + "]",
                "Toque para autorizar ou remover acesso ao território do clã:",
                index -> {
                    if (index >= 0 && index < slice.size()) {
                        TrustEntry entry = slice.get(index);
                        runSafely(player, () -> {
                            claims.trustClan(clan, player.getUniqueId(), entry.playerId(), !entry.trusted());
                            player.sendMessage(!entry.trusted() ? "§aAutorizado." : "§eAcesso removido.");
                        });
                        openBedrockClanTrust(player, clan, safePage);
                    } else if (index == manualIdx) {
                        BedrockForms.sendInput(plugin, player, "Autorizar no Clã", values -> runSafely(player, () -> {
                            String nick = values.isEmpty() ? "" : values.getFirst().trim();
                            if (nick.isBlank()) throw new IllegalArgumentException("Informe um jogador.");
                            claims.trustClan(clan, player.getUniqueId(), Bukkit.getOfflinePlayer(nick).getUniqueId(), true);
                            player.sendMessage("§a" + nick + " autorizado.");
                        }), new BedrockForms.Input("Nick exato", "Jogador"));
                    } else if (index == nextIdx) {
                        openBedrockClanTrust(player, clan, safePage + 1);
                    } else if (index == backIdx) {
                        openBedrockClanTerritory(player, clan);
                    }
                }, buttons.toArray(String[]::new));
    }

    private void openBedrockClanDiplomacy(Player player, Clan clan, int page) {
        List<Clan> others = state.clans().stream()
                .filter(c -> !c.id().equals(clan.id()))
                .sorted(Comparator
                        .comparingInt((Clan other) -> relationSortRank(clan, other))
                        .thenComparing(Clan::tag, String.CASE_INSENSITIVE_ORDER))
                .toList();
        int totalPages = Math.max(1, (others.size() + BEDROCK_PAGE_SIZE - 1) / BEDROCK_PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * BEDROCK_PAGE_SIZE;
        int end = Math.min(others.size(), start + BEDROCK_PAGE_SIZE);
        List<Clan> slice = others.subList(start, end);

        List<String> buttons = new ArrayList<>();
        for (Clan other : slice) {
            buttons.add("[" + other.tag() + "] " + other.name() + " — " + plainRelation(clan, other));
        }
        int nextIdx = safePage + 1 < totalPages ? buttons.size() : -1;
        if (nextIdx >= 0) buttons.add("➡ Próxima página");
        int backIdx = buttons.size();
        buttons.add("⬅ Voltar");

        BedrockForms.sendSimple(plugin, player, "Diplomacia [" + clan.tag() + "]",
                others.isEmpty() ? "Nenhum outro clã no servidor ainda." : "Escolha um clã para gerenciar aliança ou rivalidade:",
                index -> {
                    if (index >= 0 && index < slice.size()) {
                        openBedrockClanRelation(player, clan, slice.get(index));
                    } else if (index == nextIdx) {
                        openBedrockClanDiplomacy(player, clan, safePage + 1);
                    } else if (index == backIdx) {
                        openBedrockClanMain(player, clan);
                    }
                }, buttons.toArray(String[]::new));
    }

    private void openBedrockClanRelation(Player player, Clan source, Clan target) {
        Optional<Alliance> allianceOpt = state.alliance(source.id(), target.id());
        boolean activeAlly = allianceOpt.filter(a -> a.status() == Alliance.Status.ACTIVE).isPresent();
        boolean pending = allianceOpt.filter(a -> a.status() == Alliance.Status.PENDING).isPresent();
        boolean enemy = state.areEnemies(source.id(), target.id());

        List<String> buttons = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        if (activeAlly) {
            boolean access = allianceOpt.get().accessGranted();
            buttons.add(access ? "🔒 Desativar acesso aliado" : "🔓 Ativar acesso aliado");
            actions.add(() -> runSafely(player, () -> alliances.setAccess(source, target, player.getUniqueId(), !access)));
            buttons.add("🕊 Romper aliança (72h trégua)");
            actions.add(() -> BedrockForms.sendModal(plugin, player, "Romper aliança?",
                    "Romper aliança com [" + target.tag() + "] inicia trégua de 72h.", "Romper", "Cancelar",
                    ok -> { if (ok) runSafely(player, () -> alliances.breakAlliance(source, target, player.getUniqueId())); }));
        } else if (pending) {
            if (allianceOpt.get().clanB().equals(source.id())) {
                buttons.add("🤝 Aceitar aliança");
                actions.add(() -> runSafely(player, () -> alliances.requestOrAccept(source, target, player.getUniqueId())));
            }
            buttons.add("❌ Cancelar pedido");
            actions.add(() -> runSafely(player, () -> alliances.breakAlliance(source, target, player.getUniqueId())));
        } else if (!enemy) {
            buttons.add("🤝 Pedir aliança");
            actions.add(() -> runSafely(player, () -> {
                Alliance result = alliances.requestOrAccept(source, target, player.getUniqueId());
                player.sendMessage(result.status() == Alliance.Status.ACTIVE ? "§aAliança firmada!" : "§ePedido enviado.");
            }));
        }

        if (enemy) {
            buttons.add("🏳 Encerrar rivalidade (Paz)");
            actions.add(() -> runSafely(player, () -> alliances.removeEnemy(source, target, player.getUniqueId())));
        } else if (!activeAlly) {
            buttons.add("⚔ Declarar inimigo/rival");
            actions.add(() -> BedrockForms.sendModal(plugin, player, "Declarar rivalidade?",
                    "Marcar [" + target.tag() + "] como rival (bloqueia aliança)?", "Declarar", "Cancelar",
                    ok -> { if (ok) runSafely(player, () -> alliances.declareEnemy(source, target, player.getUniqueId())); }));
        }

        buttons.add("📖 Ver info");
        actions.add(() -> player.performCommand("clan info " + target.tag()));
        buttons.add("⬅ Voltar");
        actions.add(() -> openBedrockClanDiplomacy(player, source, 0));

        BedrockForms.sendSimple(plugin, player, "Relação • [" + target.tag() + "]",
                target.name() + "\nRelação atual: " + plainRelation(source, target)
                        + "\nMembros: " + target.members().size() + " · Área: " + target.claimedBlocks() + " blocos²",
                index -> { if (index >= 0 && index < actions.size()) actions.get(index).run(); },
                buttons.toArray(String[]::new));
    }

    private void openBedrockClanCoffer(Player player, Clan clan) {
        BedrockForms.sendSimple(plugin, player, "Cofre [" + clan.tag() + "]",
                "Saldo: " + clan.cofferDiamonds() + " diamantes.\nOlhe para uma Magnetita dentro do território para definir o cofre.",
                index -> {
                    switch (index) {
                        case 0 -> runSafely(player, () -> defineCoffer(player, clan));
                        case 1 -> BedrockForms.sendInput(plugin, player, "Depositar Diamantes", values -> runSafely(player, () -> {
                            String raw = values.isEmpty() ? "" : values.getFirst().trim();
                            int amount = raw.equalsIgnoreCase("tudo") ? countMaterial(player, Material.DIAMOND) : Integer.parseInt(raw);
                            depositCoffer(player, clan, amount);
                        }), new BedrockForms.Input("Quantidade (ou 'tudo')", "16", "16"));
                        case 2 -> player.performCommand("cerco status");
                        case 3 -> openBedrockClanMain(player, clan);
                        default -> { }
                    }
                }, "🧭 Definir Magnetita", "💎 Depositar Diamantes", "⚔ Status de Cercos", "⬅ Voltar");
    }

    private void openBedrockClanExplore(Player player, int page) {
        List<Clan> all = state.clans().stream()
                .sorted(Comparator.comparingInt((Clan c) -> c.members().size()).reversed()
                        .thenComparing(Clan::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        int totalPages = Math.max(1, (all.size() + BEDROCK_PAGE_SIZE - 1) / BEDROCK_PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * BEDROCK_PAGE_SIZE;
        int end = Math.min(all.size(), start + BEDROCK_PAGE_SIZE);
        List<Clan> slice = all.subList(start, end);

        List<String> buttons = new ArrayList<>();
        for (Clan c : slice) {
            buttons.add("[" + c.tag() + "] " + c.name() + " (" + c.members().size() + " membros · " + c.claimedBlocks() + " bl²)");
        }
        int nextIdx = safePage + 1 < totalPages ? buttons.size() : -1;
        if (nextIdx >= 0) buttons.add("➡ Próxima página");
        int backIdx = buttons.size();
        buttons.add("⬅ Voltar");

        BedrockForms.sendSimple(plugin, player, "Clãs (" + (safePage + 1) + "/" + totalPages + ")",
                all.isEmpty() ? "Nenhum clã criado ainda." : "Toque em um clã para ver informações:",
                index -> {
                    if (index >= 0 && index < slice.size()) {
                        player.performCommand("clan info " + slice.get(index).tag());
                    } else if (index == nextIdx) {
                        openBedrockClanExplore(player, safePage + 1);
                    } else if (index == backIdx) {
                        openClan(player);
                    }
                }, buttons.toArray(String[]::new));
    }

    private void openBedrockLeaveOrDissolve(Player player, Clan clan) {
        if (clan.owner().equals(player.getUniqueId())) {
            openBedrockDissolveConfirm(player, clan);
            return;
        }
        BedrockForms.sendModal(plugin, player, "Sair do clã?",
                "Você perderá acesso aos territórios de [" + clan.tag() + "]. Confirma?", "Sair", "Cancelar",
                ok -> { if (ok) runSafely(player, () -> { clans.leave(player.getUniqueId()); player.sendMessage("§eVocê saiu do clã."); }); });
    }

    private void openBedrockDissolveConfirm(Player player, Clan clan) {
        String refund = clan.cofferDiamonds() > 0
                ? "\n\nOs " + clan.cofferDiamonds() + " diamantes do cofre serão devolvidos a você."
                : "";
        BedrockForms.sendModal(plugin, player, "Dissolver [" + clan.tag() + "]?",
                "Isso encerrará permanentemente o clã " + clan.name() + ", removerá as áreas e os cargos do Discord (mantendo o histórico do canal)." + refund,
                "Dissolver", "Cancelar",
                ok -> { if (ok) runSafely(player, () -> clans.dissolve(clan, player.getUniqueId())); });
    }

    private void openBedrockSanctuary(Player player) {
        long used = claims.sanctuaryUsedBlocks(player.getUniqueId());
        long max = claims.sanctuaryMaxBlocks();
        int zones = state.sanctuaryAreasOf(player.getUniqueId()).size();
        int trusted = state.sanctuaryTrustedPlayers(player.getUniqueId()).size();
        BedrockForms.sendSimple(plugin, player, "Santuário",
                "Área: " + used + "/" + max + " blocos² (" + zones + " zona(s))\n"
                        + "Confiáveis: " + trusted + "\n"
                        + "Proteção: ENTRY=DENY · sem PvP · sem TNT\n"
                        + "Posição: X " + player.getLocation().getBlockX() + ", Z " + player.getLocation().getBlockZ(),
                index -> {
                    switch (index) {
                        case 0 -> runSafely(player, () -> claimWand.giveWand(player, ClaimWandService.Mode.SANCTUARY));
                        case 1 -> runSafely(player, () -> claimWand.confirmSelection(player));
                        case 2 -> runSafely(player, () -> claimWand.cancelSelection(player, true));
                        case 3 -> runSafely(player, () -> claimWand.toggleBorder(player, ClaimWandService.Mode.SANCTUARY));
                        case 4 -> openBedrockSanctuaryTrust(player, 0);
                        case 5 -> BedrockForms.sendModal(plugin, player, "Remover área atual?",
                                "Remover a área do seu santuário onde você está agora?", "Remover", "Cancelar",
                                ok -> {
                                    if (ok) runSafely(player, () -> {
                                        TerritoryBox removed = claims.removeSanctuaryAreaAt(player.getUniqueId(), player.getLocation());
                                        player.sendMessage("§eÁrea removida (" + removed.area() + " blocos²).");
                                    });
                                });
                        case 6 -> player.performCommand("santuario help");
                        default -> { }
                    }
                }, "🪓 Pegar Enxada", "✅ Confirmar", "❌ Cancelar", "✨ Alternar Borda",
                "👥 Confiáveis (" + trusted + ")", "🗑 Remover Área Atual", "❓ Ajuda", "Fechar");
    }

    private void openBedrockSanctuaryTrust(Player player, int page) {
        List<TrustEntry> entries = buildSanctuaryTrustEntries(player.getUniqueId());
        int totalPages = Math.max(1, (entries.size() + BEDROCK_PAGE_SIZE - 1) / BEDROCK_PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * BEDROCK_PAGE_SIZE;
        int end = Math.min(entries.size(), start + BEDROCK_PAGE_SIZE);
        List<TrustEntry> slice = entries.subList(start, end);

        List<String> buttons = new ArrayList<>();
        for (TrustEntry entry : slice) {
            buttons.add((entry.trusted() ? "❌ Remover: " : "✅ Confiar: ") + entry.name());
        }
        int manualIdx = buttons.size();
        buttons.add("✏ Digitar nick");
        int nextIdx = safePage + 1 < totalPages ? buttons.size() : -1;
        if (nextIdx >= 0) buttons.add("➡ Próxima página");
        int backIdx = buttons.size();
        buttons.add("⬅ Voltar");

        BedrockForms.sendSimple(plugin, player, "Confiáveis do Santuário",
                "Toque para confiar ou remover acesso:",
                index -> {
                    if (index >= 0 && index < slice.size()) {
                        TrustEntry entry = slice.get(index);
                        runSafely(player, () -> {
                            claims.trust(player.getUniqueId(), entry.playerId(), !entry.trusted());
                            player.sendMessage(!entry.trusted() ? "§aConfiança concedida." : "§eConfiança removida.");
                        });
                        openBedrockSanctuaryTrust(player, safePage);
                    } else if (index == manualIdx) {
                        BedrockForms.sendInput(plugin, player, "Confiar Jogador", values -> runSafely(player, () -> {
                            String nick = values.isEmpty() ? "" : values.getFirst().trim();
                            if (nick.isBlank()) throw new IllegalArgumentException("Informe um jogador.");
                            claims.trust(player.getUniqueId(), Bukkit.getOfflinePlayer(nick).getUniqueId(), true);
                            player.sendMessage("§aConfiança concedida a " + nick + ".");
                        }), new BedrockForms.Input("Nick exato", "Jogador"));
                    } else if (index == nextIdx) {
                        openBedrockSanctuaryTrust(player, safePage + 1);
                    } else if (index == backIdx) {
                        openBedrockSanctuary(player);
                    }
                }, buttons.toArray(String[]::new));
    }

    public void defineCoffer(Player player, Clan clan) {
        clans.requireManager(clan, player.getUniqueId());
        var target = player.getTargetBlockExact(5);
        if (target == null || target.getType() != Material.LODESTONE) {
            throw new IllegalArgumentException("Olhe para uma magnetita a até cinco blocos.");
        }
        if (!clan.containsBlock(target.getWorld().getName(), target.getX(), target.getZ())) {
            throw new IllegalArgumentException("O cofre precisa ficar em território do clã.");
        }
        clan.setCoffer(new Clan.BlockPoint(target.getWorld().getName(), target.getX(), target.getY(), target.getZ()));
        repository.saveClanRuntime(clan);
        player.sendMessage("§aCofre de guerra definido.");
    }

    public void depositCoffer(Player player, Clan clan, int amount) {
        clans.requireManager(clan, player.getUniqueId());
        if (amount <= 0 || countMaterial(player, Material.DIAMOND) < amount) {
            throw new IllegalArgumentException("Diamantes insuficientes no inventário.");
        }
        removeMaterial(player, Material.DIAMOND, amount);
        clan.deposit(amount);
        repository.saveClanRuntime(clan);
        supporters.refreshClanVisuals(clan);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f);
        player.sendMessage("§a" + amount + " diamantes depositados no cofre de [" + clan.tag() + "] (total: " + clan.cofferDiamonds() + "♦).");
    }

    private ItemStack diplomacyClanItem(Clan source, Clan target) {
        SupporterCosmetics.ClanTagColor color = supporters.resolveClanTagColor(target);
        return uiItem(relationBanner(source, target),
                color.legacyCode() + "[" + target.tag() + "] §f" + target.name(),
                "§7Relação: " + relationBadge(source, target),
                "§7Líder: §f" + resolveName(target.owner()),
                "§7Membros: §a" + countOnlineMembers(target) + "§7/§f" + target.members().size() + " online",
                "§7Área: §b" + target.claimedBlocks() + " blocos²",
                "§eClique para gerenciar relação");
    }

    private boolean matchesFilter(Clan source, Clan target, DiplomacyFilter filter) {
        return switch (filter) {
            case ALL -> true;
            case ALLIES -> state.alliance(source.id(), target.id())
                    .filter(a -> a.status() == Alliance.Status.ACTIVE || a.status() == Alliance.Status.PENDING).isPresent();
            case ENEMIES -> state.areEnemies(source.id(), target.id());
            case NEUTRAL -> !state.areEnemies(source.id(), target.id())
                    && state.alliance(source.id(), target.id())
                    .filter(a -> a.status() == Alliance.Status.ACTIVE || a.status() == Alliance.Status.PENDING).isEmpty();
        };
    }

    private int relationSortRank(Clan source, Clan target) {
        Optional<Alliance> a = state.alliance(source.id(), target.id());
        if (a.isPresent() && a.get().status() == Alliance.Status.PENDING && a.get().clanB().equals(source.id())) return 0;
        if (a.isPresent() && a.get().status() == Alliance.Status.ACTIVE) return 1;
        if (state.areEnemies(source.id(), target.id())) return 2;
        if (a.isPresent() && a.get().status() == Alliance.Status.PENDING) return 3;
        if (a.isPresent() && a.get().status() == Alliance.Status.TRUCE) return 4;
        return 5;
    }

    private Material relationBanner(Clan source, Clan target) {
        if (state.areEnemies(source.id(), target.id())) return Material.RED_BANNER;
        Optional<Alliance> a = state.alliance(source.id(), target.id());
        if (a.isEmpty()) return Material.WHITE_BANNER;
        return switch (a.get().status()) {
            case ACTIVE -> Material.LIME_BANNER;
            case PENDING -> Material.YELLOW_BANNER;
            case TRUCE -> Material.ORANGE_BANNER;
        };
    }

    private String relationBadge(Clan source, Clan target) {
        if (state.areEnemies(source.id(), target.id())) return "§c⚔ Inimigo/Rival";
        Optional<Alliance> a = state.alliance(source.id(), target.id());
        if (a.isEmpty()) return "§7Neutro";
        return switch (a.get().status()) {
            case ACTIVE -> a.get().accessGranted() ? "§a🤝 Aliado (Acesso ON)" : "§a🤝 Aliado";
            case PENDING -> a.get().clanB().equals(source.id()) ? "§e⏳ Pedido recebido" : "§e⏳ Pedido enviado";
            case TRUCE -> (a.get().truceUntil() != null && a.get().truceUntil().isAfter(Instant.now())) ? "§6🕊 Trégua" : "§7Neutro";
        };
    }

    private String plainRelation(Clan source, Clan target) {
        return relationBadge(source, target).replaceAll("§.", "");
    }

    private List<TrustEntry> buildSanctuaryTrustEntries(UUID ownerId) {
        Set<UUID> trusted = state.sanctuaryTrustedPlayers(ownerId);
        List<TrustEntry> list = new ArrayList<>();
        trusted.stream()
                .map(id -> new TrustEntry(id, resolveName(id), true))
                .sorted(Comparator.comparing(TrustEntry::name, String.CASE_INSENSITIVE_ORDER))
                .forEach(list::add);
        Bukkit.getOnlinePlayers().stream()
                .filter(p -> !p.getUniqueId().equals(ownerId) && !trusted.contains(p.getUniqueId()))
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .forEach(p -> list.add(new TrustEntry(p.getUniqueId(), p.getName(), false)));
        return list;
    }

    private List<TrustEntry> buildClanTrustEntries(Clan clan) {
        Set<UUID> trusted = state.clanTrustedPlayers(clan.id());
        List<TrustEntry> list = new ArrayList<>();
        trusted.stream()
                .map(id -> new TrustEntry(id, resolveName(id), true))
                .sorted(Comparator.comparing(TrustEntry::name, String.CASE_INSENSITIVE_ORDER))
                .forEach(list::add);
        Bukkit.getOnlinePlayers().stream()
                .filter(p -> !clan.contains(p.getUniqueId()) && !trusted.contains(p.getUniqueId()))
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .forEach(p -> list.add(new TrustEntry(p.getUniqueId(), p.getName(), false)));
        return list;
    }

    private List<UUID> orderedMembers(Clan clan) {
        return clan.members().entrySet().stream()
                .sorted(Comparator
                        .comparingInt((Map.Entry<UUID, ClanRole> e) -> e.getValue().ordinal())
                        .thenComparing(e -> resolveName(e.getKey()), String.CASE_INSENSITIVE_ORDER))
                .map(Map.Entry::getKey)
                .toList();
    }

    private boolean canManageTarget(ClanRole viewerRole, ClanRole targetRole, UUID viewerId, UUID targetId) {
        if (viewerRole == null || targetRole == null || viewerId.equals(targetId) || targetRole == ClanRole.LEADER) return false;
        if (viewerRole == ClanRole.LEADER) return true;
        return viewerRole == ClanRole.OFFICER && targetRole == ClanRole.MEMBER;
    }

    private boolean canKickTarget(ClanRole viewerRole, ClanRole targetRole, UUID viewerId, UUID targetId) {
        return canManageTarget(viewerRole, targetRole, viewerId, targetId);
    }

    private int countOnlineMembers(Clan clan) {
        int count = 0;
        for (UUID id : clan.members().keySet()) {
            if (isOnline(id)) count++;
        }
        return count;
    }

    private boolean isOnline(UUID playerId) {
        Player p = Bukkit.getPlayer(playerId);
        return p != null && p.isOnline();
    }

    private String resolveName(UUID playerId) {
        Player online = Bukkit.getPlayer(playerId);
        if (online != null) return online.getName();
        OfflinePlayer offline = Bukkit.getOfflinePlayer(playerId);
        String name = offline.getName();
        return name == null || name.isBlank() ? playerId.toString().substring(0, 8) : name;
    }

    private Clan requireClan(Player player) {
        return state.clanOf(player.getUniqueId()).orElseThrow(() -> new IllegalArgumentException("Você não pertence a um clã."));
    }

    private int countMaterial(Player player, Material material) {
        int total = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getType() == material) total += item.getAmount();
        }
        return total;
    }

    private void removeMaterial(Player player, Material material, int amount) {
        int left = amount;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType() != material) continue;
            int take = Math.min(left, item.getAmount());
            item.setAmount(item.getAmount() - take);
            if (item.getAmount() <= 0) contents[i] = null;
            left -= take;
        }
        player.getInventory().setStorageContents(contents);
    }

    private void runCommandClose(Player player, String command) {
        player.closeInventory();
        player.performCommand(command);
    }

    private void runSafely(Player player, Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException exception) {
            player.sendMessage("§c" + exception.getMessage());
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
        } catch (Exception exception) {
            player.sendMessage("§cOcorreu um erro interno. A administração foi avisada.");
            plugin.getLogger().severe("NemetonGuiService error: " + exception);
        }
    }

    private void fillFrame(Inventory inv) {
        ItemStack pane = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, pane);
    }

    private void fillBottomBar(Inventory inv) {
        ItemStack pane = uiItem(Material.GRAY_STAINED_GLASS_PANE, "§8");
        for (int i = 45; i < 54; i++) inv.setItem(i, pane);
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

    private ItemStack playerHead(UUID ownerId, String title, String... loreLines) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        if (head.getItemMeta() instanceof SkullMeta meta) {
            try {
                meta.setOwningPlayer(Bukkit.getOfflinePlayer(ownerId));
            } catch (Exception ignored) { }
            meta.displayName(Component.text(title));
            if (loreLines.length > 0) {
                List<Component> lore = new ArrayList<>(loreLines.length);
                for (String line : loreLines) lore.add(Component.text(line));
                meta.lore(lore);
            }
            head.setItemMeta(meta);
            return head;
        }
        return uiItem(Material.PLAYER_HEAD, title, loreLines);
    }

    private enum PromptKind { CREATE_NAME, CREATE_TAG, RENAME, RETAG }
    private record ChatPrompt(PromptKind kind, String pendingName, Instant expiresAt) {}
    private record TrustEntry(UUID playerId, String name, boolean trusted) {}

    private enum DiplomacyFilter {
        ALL("Todos"), ALLIES("Aliados"), ENEMIES("Inimigos"), NEUTRAL("Neutros");
        private final String label;
        DiplomacyFilter(String label) { this.label = label; }
        String label() { return label; }
        DiplomacyFilter next() {
            DiplomacyFilter[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private sealed interface GuiHolder extends InventoryHolder permits
            MenuHolder, ClanNoneHolder, ClanMainHolder, ClanEditHolder, ClanMembersHolder,
            ClanMemberActionHolder, ClanInviteHolder, ClanTransferHolder, ClanTerritoryHolder,
            ClanTrustHolder, ClanDiplomacyHolder, ClanRelationHolder, ClanCofferHolder,
            ClanExploreHolder, SanctuaryMainHolder, SanctuaryTrustHolder, ConfirmHolder {
        @Override default Inventory getInventory() { return null; }
    }

    private record MenuHolder() implements GuiHolder {}
    private record ClanNoneHolder() implements GuiHolder {}
    private record ClanMainHolder(UUID clanId) implements GuiHolder {}
    private record ClanEditHolder(UUID clanId) implements GuiHolder {}
    private record ClanMembersHolder(UUID clanId, int page, Map<Integer, UUID> slots) implements GuiHolder {}
    private record ClanMemberActionHolder(UUID clanId, UUID targetId) implements GuiHolder {}
    private record ClanInviteHolder(UUID clanId, int page, Map<Integer, UUID> slots) implements GuiHolder {}
    private record ClanTransferHolder(UUID clanId, int page, Map<Integer, UUID> slots) implements GuiHolder {}
    private record ClanTerritoryHolder(UUID clanId) implements GuiHolder {}
    private record ClanTrustHolder(UUID clanId, int page, Map<Integer, TrustEntry> slots) implements GuiHolder {}
    private record ClanDiplomacyHolder(UUID clanId, DiplomacyFilter filter, int page, Map<Integer, UUID> slots) implements GuiHolder {}
    private record ClanRelationHolder(UUID sourceId, UUID targetId, DiplomacyFilter returnFilter, int returnPage) implements GuiHolder {}
    private record ClanCofferHolder(UUID clanId) implements GuiHolder {}
    private record ClanExploreHolder(int page, Map<Integer, UUID> slots) implements GuiHolder {}
    private record SanctuaryMainHolder() implements GuiHolder {}
    private record SanctuaryTrustHolder(int page, Map<Integer, TrustEntry> slots) implements GuiHolder {}
    private record ConfirmHolder(Runnable onConfirm, Runnable onCancel) implements GuiHolder {}
}
