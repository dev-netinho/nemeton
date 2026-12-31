package dev.nemeton.command;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.integration.BedrockForms;
import dev.nemeton.persistence.NemetonRepository;
import dev.nemeton.service.*;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class NemetonCommands implements TabExecutor {
    private static final ZoneId ZONE = ZoneId.of("America/Belem");
    private static final DateTimeFormatter SLOT_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final JavaPlugin plugin;
    private final Settings settings;
    private final ServerState state;
    private final ClanService clans;
    private final ClaimService claims;
    private final AllianceService alliances;
    private final RaidService raids;
    private final SiegeService sieges;
    private final TeleportService teleports;
    private final ExperienceService experience;
    private final NemetonRepository repository;
    private ClaimWandService claimWand;
    private SupporterService supporters;
    private NemetonGuiService gui;

    public NemetonCommands(JavaPlugin plugin, Settings settings, ServerState state, ClanService clans, ClaimService claims, AllianceService alliances, RaidService raids, SiegeService sieges, TeleportService teleports, ExperienceService experience, NemetonRepository repository) {
        this.plugin = plugin;
        this.settings = settings;
        this.state = state;
        this.clans = clans;
        this.claims = claims;
        this.alliances = alliances;
        this.raids = raids;
        this.sieges = sieges;
        this.teleports = teleports;
        this.experience = experience;
        this.repository = repository;
    }

    public void setClaimWandService(ClaimWandService claimWand) { this.claimWand = claimWand; }
    public void setSupporterService(SupporterService supporters) { this.supporters = supporters; }
    public void setGuiService(NemetonGuiService gui) { this.gui = gui; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Comando disponível apenas em jogo.");
            return true;
        }
        try {
            switch (command.getName().toLowerCase(Locale.ROOT)) {
                case "clan" -> clan(player, args);
                case "santuario" -> sanctuary(player, args);
                case "raid" -> raid(player, args);
                case "cerco" -> siege(player, args);
                case "menu", "painel" -> menu(player, args);
                case "nemeton", "spawn" -> teleports.request(player);
                case "guia" -> {
                    if (!bedrockGuide(player)) experience.giveGuide(player, false);
                }
                case "kit" -> kit(player, args);
                default -> { return false; }
            }
        } catch (IllegalArgumentException | DateTimeException exception) {
            player.sendMessage("§c" + exception.getMessage());
        } catch (Exception exception) {
            player.sendMessage("§cOcorreu um erro interno. A administração foi avisada.");
            Bukkit.getLogger().severe("Nemeton command: " + exception);
        }
        return true;
    }

    private void kit(Player player, String[] args) {
        if (args.length == 0) {
            experience.claimStarterKit(player);
            return;
        }
        if (args[0].equalsIgnoreCase("lascado")) {
            experience.claimLascadoKit(player);
            return;
        }
        throw new IllegalArgumentException("Use /kit ou /kit lascado.");
    }

    private void menu(Player player, String[] args) {
        if (args.length > 0 && ChatHelpFormatter.isHelpArg(args[0])) {
            sendMenuHelp(player);
            return;
        }
        requireGui().openMenu(player);
    }

    private void clan(Player player, String[] args) {
        if (args.length == 0) {
            requireGui().openClan(player);
            return;
        }
        if (ChatHelpFormatter.isHelpArg(args[0])) {
            sendClanHelp(player);
            return;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "criar" -> {
                requireArgs(args, 3);
                String tag = args[args.length - 1];
                String name = String.join(" ", Arrays.copyOfRange(args, 1, args.length - 1)).replace('_', ' ');
                Clan clan = clans.create(player.getUniqueId(), name, tag);
                player.sendMessage("§aClã §f" + clan.name() + " [" + clan.tag() + "] §acriado.");
            }
            case "renomear" -> {
                requireArgs(args, 2);
                String newName = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).replace('_', ' ');
                clans.rename(ownClan(player), player.getUniqueId(), newName);
            }
            case "tag" -> {
                requireArgs(args, 2);
                clans.retag(ownClan(player), player.getUniqueId(), args[1]);
            }
            case "cor" -> handleClanColor(player, args);
            case "transferir" -> {
                requireArgs(args, 2);
                clans.transferLeadership(ownClan(player), player.getUniqueId(), resolveOffline(args[1]).getUniqueId());
            }
            case "dissolver" -> {
                Clan clan = ownClan(player);
                clans.requireLeader(clan, player.getUniqueId());
                if (args.length >= 2 && args[1].equalsIgnoreCase("confirmar")) {
                    clans.dissolve(clan, player.getUniqueId());
                    return;
                }
                requireGui().openClanDissolveConfirm(player);
                player.sendMessage("§ePara dissolver pelo chat sem interface, digite §f/clan dissolver confirmar§e.");
            }
            case "convidar" -> {
                requireArgs(args, 2);
                Clan clan = ownClan(player);
                OfflinePlayer target = resolveOffline(args[1]);
                clans.invite(clan, player.getUniqueId(), target.getUniqueId());
                player.sendMessage("§aConvite enviado para §f" + (target.getName() != null ? target.getName() : args[1]) + "§a.");
            }
            case "aceitar" -> {
                Clan joined = clans.accept(player.getUniqueId());
                player.sendMessage("§aVocê entrou no clã §f[" + joined.tag() + "] " + joined.name() + "§a.");
            }
            case "sair" -> {
                clans.leave(player.getUniqueId());
                player.sendMessage("§eVocê saiu do clã.");
            }
            case "expulsar" -> {
                requireArgs(args, 2);
                clans.kick(ownClan(player), player.getUniqueId(), resolveOffline(args[1]).getUniqueId());
                player.sendMessage("§eMembro removido.");
            }
            case "promover" -> {
                requireArgs(args, 2);
                ClanRole next = clans.promote(ownClan(player), player.getUniqueId(), resolveOffline(args[1]).getUniqueId());
                player.sendMessage("§aCargo atualizado para §f" + clans.roleLabel(next) + "§a.");
            }
            case "rebaixar" -> {
                requireArgs(args, 2);
                clans.demote(ownClan(player), player.getUniqueId(), resolveOffline(args[1]).getUniqueId());
                player.sendMessage("§eMembro rebaixado para §fMembro§e.");
            }
            case "membros" -> sendClanMembersList(player, ownClan(player));
            case "lista" -> sendClanServerList(player);
            case "explorar" -> requireGui().openClanExplore(player, 0);
            case "claim" -> requireWand().giveWand(player, ClaimWandService.Mode.CLAN);
            case "confirmar" -> requireWand().confirmSelection(player);
            case "cancelar" -> requireWand().cancelSelection(player, true);
            case "borda" -> requireWand().toggleBorder(player, ClaimWandService.Mode.CLAN);
            case "unclaim" -> {
                TerritoryBox removed = claims.removeClanAreaAt(ownClan(player), player.getUniqueId(), player.getLocation());
                player.sendMessage("§eÁrea do clã removida (" + removed.width() + "×" + removed.depth() + " = " + removed.area() + " blocos²).");
            }
            case "guerra" -> clans.setWar(ownClan(player), player.getUniqueId(), true);
            case "confiar", "desconfiar" -> {
                requireArgs(args, 2);
                boolean add = args[0].equalsIgnoreCase("confiar");
                claims.trustClan(ownClan(player), player.getUniqueId(), resolveOffline(args[1]).getUniqueId(), add);
                player.sendMessage(add ? "§aJogador autorizado no território do clã." : "§eAcesso ao território do clã removido.");
            }
            case "confiaveis" -> sendClanTrustedList(player, ownClan(player));
            case "cofre" -> coffer(player, args);
            case "aliar" -> {
                requireArgs(args, 2);
                Clan source = ownClan(player);
                Clan target = clanTag(args[1]);
                Alliance alliance = alliances.requestOrAccept(source, target, player.getUniqueId());
                player.sendMessage(alliance.status() == Alliance.Status.ACTIVE ? "§aAliança firmada." : "§ePedido de aliança enviado.");
            }
            case "romper" -> {
                requireArgs(args, 2);
                alliances.breakAlliance(ownClan(player), clanTag(args[1]), player.getUniqueId());
                player.sendMessage("§eAliança atualizada/rompida.");
            }
            case "acesso" -> {
                requireArgs(args, 3);
                alliances.setAccess(ownClan(player), clanTag(args[1]), player.getUniqueId(), args[2].equalsIgnoreCase("ativar"));
                player.sendMessage("§aAcesso da aliança atualizado.");
            }
            case "inimigo", "rival" -> {
                requireArgs(args, 2);
                alliances.declareEnemy(ownClan(player), clanTag(args[1]), player.getUniqueId());
            }
            case "paz", "desinimigo", "neutro" -> {
                requireArgs(args, 2);
                alliances.removeEnemy(ownClan(player), clanTag(args[1]), player.getUniqueId());
            }
            case "diplomacia" -> requireGui().openClanDiplomacy(player);
            case "chat" -> {
                requireArgs(args, 2);
                Clan clan = ownClan(player);
                String message = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                clans.chat(clan, player.getName(), message);
            }
            case "info" -> {
                Clan clan = args.length >= 2 ? clanTag(args[1]) : ownClan(player);
                sendClanInfo(player, clan);
            }
            default -> throw new IllegalArgumentException("Subcomando de clã desconhecido. Use /clan help.");
        }
    }

    private void handleClanColor(Player player, String[] args) {
        Clan clan = ownClan(player);
        clans.requireManager(clan, player.getUniqueId());
        if (supporters == null) throw new IllegalStateException("Serviço de Apoiador indisponível.");
        if (args.length == 1) {
            supporters.openClanColorSelector(player);
            return;
        }
        SupporterCosmetics.ClanTagColor color = parseClanTagColor(args[1]);
        supporters.applyClanTagColor(player, color);
    }

    private SupporterCosmetics.ClanTagColor parseClanTagColor(String raw) {
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "padrao", "padrão", "ciano", "none" -> SupporterCosmetics.ClanTagColor.NONE;
            case "esmeralda", "verde", "emerald" -> SupporterCosmetics.ClanTagColor.EMERALD;
            case "ouro", "dourado", "ambar", "gold" -> SupporterCosmetics.ClanTagColor.GOLD;
            case "ametista", "roxo", "amethyst" -> SupporterCosmetics.ClanTagColor.AMETHYST;
            case "rubi", "vermelho", "rosa", "rose" -> SupporterCosmetics.ClanTagColor.ROSE;
            case "neve", "branco", "white" -> SupporterCosmetics.ClanTagColor.WHITE;
            default -> throw new IllegalArgumentException("Cor inválida. Opções: padrao, esmeralda, ouro, ametista, rubi, neve.");
        };
    }

    private void coffer(Player player, String[] args) {
        requireArgs(args, 2);
        Clan clan = ownClan(player);
        if (args[1].equalsIgnoreCase("definir")) {
            requireGui().defineCoffer(player, clan);
            return;
        }
        if (args[1].equalsIgnoreCase("depositar")) {
            requireArgs(args, 3);
            int amount = args[2].equalsIgnoreCase("tudo")
                    ? count(player, Material.DIAMOND)
                    : Integer.parseInt(args[2]);
            requireGui().depositCoffer(player, clan, amount);
            return;
        }
        throw new IllegalArgumentException("Use /clan cofre definir ou /clan cofre depositar <quantidade|tudo>.");
    }

    private void sanctuary(Player player, String[] args) {
        if (args.length == 0) {
            requireGui().openSanctuary(player);
            return;
        }
        if (ChatHelpFormatter.isHelpArg(args[0])) {
            sendSanctuaryHelp(player);
            return;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "marcar", "expandir" -> requireWand().giveWand(player, ClaimWandService.Mode.SANCTUARY);
            case "confirmar" -> requireWand().confirmSelection(player);
            case "cancelar" -> requireWand().cancelSelection(player, true);
            case "borda" -> requireWand().toggleBorder(player, ClaimWandService.Mode.SANCTUARY);
            case "info" -> {
                List<TerritoryBox> areas = state.sanctuaryAreasOf(player.getUniqueId());
                long used = claims.sanctuaryUsedBlocks(player.getUniqueId());
                long max = claims.sanctuaryMaxBlocks();
                player.sendMessage("§a✦ Seu Santuário: §f" + used + "/" + max + " blocos² §7(" + areas.size() + " área(s), confiáveis: " + state.sanctuaryTrustedPlayers(player.getUniqueId()).size() + ")");
                int idx = 1;
                for (TerritoryBox area : areas) {
                    player.sendMessage("§7  " + idx++ + ". §f" + area.width() + "×" + area.depth() + " §8(" + area.area() + " blocos²) §7de §e" + area.minX() + ", " + area.minZ() + " §7até §e" + area.maxX() + ", " + area.maxZ());
                }
                player.sendMessage("§7Use §f/santuario borda §7para ver as fronteiras exatas em poeira.");
            }
            case "remover" -> {
                TerritoryBox removed = claims.removeSanctuaryAreaAt(player.getUniqueId(), player.getLocation());
                player.sendMessage("§eÁrea removida do santuário (" + removed.width() + "×" + removed.depth() + " = " + removed.area() + " blocos²).");
            }
            case "confiar", "desconfiar" -> {
                requireArgs(args, 2);
                boolean add = args[0].equalsIgnoreCase("confiar");
                claims.trust(player.getUniqueId(), resolveOffline(args[1]).getUniqueId(), add);
                player.sendMessage(add ? "§aConfiança concedida no seu Santuário." : "§eConfiança removida do seu Santuário.");
            }
            case "confiaveis" -> sendSanctuaryTrustedList(player);
            default -> throw new IllegalArgumentException("Subcomando de santuário desconhecido. Use /santuario help.");
        }
    }

    private void raid(Player player, String[] args) {
        if (args.length == 0) {
            if (openRaidMenu(player)) return;
            sendRaidHelp(player);
            return;
        }
        if (ChatHelpFormatter.isHelpArg(args[0])) {
            sendRaidHelp(player);
            return;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "declarar" -> {
                requireRaidsEnabled();
                requireArgs(args, 6);
                Clan attacker = ownClan(player);
                Clan defender = clanTag(args[1]);
                int stake = Integer.parseInt(args[2]);
                List<Instant> slots = List.of(parseSlot(args[3]), parseSlot(args[4]), parseSlot(args[5]));
                Raid created = raids.declare(attacker, defender, player.getUniqueId(), stake, slots);
                player.sendMessage("§aRaid declarada: " + RaidService.shortId(created.id()));
            }
            case "agendar" -> {
                requireRaidsEnabled();
                requireArgs(args, 3);
                Raid selected = raidId(args[1]);
                raids.schedule(selected, ownClan(player), player.getUniqueId(), Integer.parseInt(args[2]));
                player.sendMessage("§aHorário confirmado.");
            }
            case "status" -> {
                Raid selected = args.length >= 2
                        ? raidId(args[1])
                        : state.clanOf(player.getUniqueId()).flatMap(c -> state.activeRaidForClan(c.id()))
                                .orElseThrow(() -> new IllegalArgumentException("Nenhuma raid encontrada."));
                player.sendMessage("§6Raid " + RaidService.shortId(selected.id()) + " §7— " + selected.state() + ", captura: " + selected.captureSeconds() + "s, início: " + selected.startsAt());
            }
            case "premio" -> player.sendMessage("§ePrêmios de raid são creditados diretamente no cofre do clã vencedor.");
            default -> throw new IllegalArgumentException("Subcomando de raid desconhecido. Use /raid help.");
        }
    }

    private void siege(Player player, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            for (String line : sieges.statusLines(player)) {
                player.sendMessage(line);
            }
            return;
        }
        if (ChatHelpFormatter.isHelpArg(args[0])) {
            sendSiegeHelp(player);
            return;
        }
        throw new IllegalArgumentException("Use /cerco status ou /cerco help.");
    }

    private void sendMenuHelp(Player player) {
        ChatHelpFormatter.send(player,
                "Painel & Atalhos do Nemeton (/menu)",
                "Todos os sistemas funcionam por interface visual ou comando digitado.",
                List.of(
                        ChatHelpFormatter.Entry.of("/menu", "Abre o painel principal (45 slots / Bedrock Form)"),
                        ChatHelpFormatter.Entry.of("/clan", "Painel de Clãs (ou /clan help para comandos)"),
                        ChatHelpFormatter.Entry.of("/santuario", "Painel do Santuário pessoal (ou /santuario help)"),
                        ChatHelpFormatter.Entry.of("/ponto", "Seus 5 checkpoints (ou /ponto help)"),
                        ChatHelpFormatter.Entry.of("/tpa <jogador>", "Teleporte entre jogadores (ou /tpa help)", "/tpa "),
                        ChatHelpFormatter.Entry.of("/cerco status", "Status dos Cercos 24/7 (ou /cerco help)"),
                        ChatHelpFormatter.Entry.of("/mercado", "Mercado Offline da Mara (ou /mercado help)"),
                        ChatHelpFormatter.Entry.of("/troca <jogador>", "Troca presencial segura (ou /troca help)", "/troca "),
                        ChatHelpFormatter.Entry.of("/coroa", "Placar mensal da Coroa da Clareira"),
                        ChatHelpFormatter.Entry.of("/apoiador", "Painel de Apoiador (0% Pay-to-Win)"),
                        ChatHelpFormatter.Entry.of("/tutorial", "Jornada do Nemeton com Dioramas 3D")
                ),
                "Clique em qualquer comando acima para preenchê-lo no chat.");
    }

    private void sendClanHelp(Player player) {
        ChatHelpFormatter.send(player,
                "Clãs (/clan)",
                "PvP 24/7, Cerco TNT, Diplomacia e Coroa da Clareira.",
                List.of(
                        ChatHelpFormatter.Entry.of("/clan", "Abre a interface interativa de Clãs"),
                        ChatHelpFormatter.Entry.of("/clan criar <nome> <tag>", "Funda um novo clã", "/clan criar "),
                        ChatHelpFormatter.Entry.of("/clan info [tag]", "Mostra detalhes do seu clã ou de outra tag", "/clan info "),
                        ChatHelpFormatter.Entry.of("/clan lista", "Lista os clãs do servidor no chat (ou /clan explorar)"),
                        ChatHelpFormatter.Entry.of("/clan renomear <nome>", "Renomeia o clã (líder)", "/clan renomear "),
                        ChatHelpFormatter.Entry.of("/clan tag <nova_tag>", "Altera a tag do clã e sincroniza Discord (líder)", "/clan tag "),
                        ChatHelpFormatter.Entry.of("/clan cor [cor]", "Escolhe a cor da tag (Apoiador líder/vice)", "/clan cor "),
                        ChatHelpFormatter.Entry.of("/clan transferir <jogador>", "Transfere a liderança para outro membro", "/clan transferir "),
                        ChatHelpFormatter.Entry.of("/clan dissolver confirmar", "Dissolve o clã e devolve o cofre ao líder", "/clan dissolver"),
                        ChatHelpFormatter.Entry.of("/clan convidar <jogador>", "Convida jogador com botão [ACEITAR] clicável", "/clan convidar "),
                        ChatHelpFormatter.Entry.of("/clan aceitar", "Aceita um convite de clã pendente"),
                        ChatHelpFormatter.Entry.of("/clan membros", "Lista membros e cargos do seu clã"),
                        ChatHelpFormatter.Entry.of("/clan promover <jogador>", "Promove/alterna cargo de vice-líder (líder)", "/clan promover "),
                        ChatHelpFormatter.Entry.of("/clan rebaixar <jogador>", "Rebaixa vice-líder para membro (líder)", "/clan rebaixar "),
                        ChatHelpFormatter.Entry.of("/clan expulsar <jogador>", "Remove um membro do clã", "/clan expulsar "),
                        ChatHelpFormatter.Entry.of("/clan sair", "Deixa seu clã atual"),
                        ChatHelpFormatter.Entry.of("/clan claim", "Entrega Enxada de Demarcação (mão vazia)"),
                        ChatHelpFormatter.Entry.of("/clan confirmar", "Confirma a área demarcada com a Enxada"),
                        ChatHelpFormatter.Entry.of("/clan cancelar", "Cancela a demarcação em andamento"),
                        ChatHelpFormatter.Entry.of("/clan borda", "Liga/desliga a borda em poeira do clã"),
                        ChatHelpFormatter.Entry.of("/clan unclaim", "Remove a área do clã onde você está"),
                        ChatHelpFormatter.Entry.of("/clan confiar <jogador>", "Autoriza jogador no território (ou desconfiar)", "/clan confiar "),
                        ChatHelpFormatter.Entry.of("/clan cofre definir", "Define magnetita olhada como cofre"),
                        ChatHelpFormatter.Entry.of("/clan cofre depositar <qtd|tudo>", "Deposita diamantes no cofre", "/clan cofre depositar "),
                        ChatHelpFormatter.Entry.of("/clan aliar <tag>", "Pede ou aceita aliança com outro clã", "/clan aliar "),
                        ChatHelpFormatter.Entry.of("/clan romper <tag>", "Rompe aliança e inicia trégua de 72h", "/clan romper "),
                        ChatHelpFormatter.Entry.of("/clan acesso <tag> <ativar|desativar>", "Controla acesso de aliados ao território", "/clan acesso "),
                        ChatHelpFormatter.Entry.of("/clan inimigo <tag>", "Declara rivalidade contra outro clã", "/clan inimigo "),
                        ChatHelpFormatter.Entry.of("/clan paz <tag>", "Encerra rivalidade com outro clã", "/clan paz "),
                        ChatHelpFormatter.Entry.of("/clan chat <mensagem>", "Envia mensagem no chat privado + Discord", "/clan chat ")
                ),
                "Ao entrar em um clã você participa de PvP/Cerco. Santuários pessoais continuam invioláveis.");
    }

    private void sendSanctuaryHelp(Player player) {
        ChatHelpFormatter.send(player,
                "Santuário Pessoal (/santuario)",
                "Proteção inviolável (ENTRY=DENY, sem PvP, sem TNT · até " + claims.sanctuaryMaxBlocks() + " blocos²).",
                List.of(
                        ChatHelpFormatter.Entry.of("/santuario", "Abre o painel interativo do Santuário"),
                        ChatHelpFormatter.Entry.of("/santuario marcar", "Recebe Enxada de Demarcação (mão vazia)"),
                        ChatHelpFormatter.Entry.of("/santuario expandir", "Recebe Enxada para adicionar zona conectada"),
                        ChatHelpFormatter.Entry.of("/santuario confirmar", "Confirma e protege os cantos marcados"),
                        ChatHelpFormatter.Entry.of("/santuario cancelar", "Cancela a seleção e recolhe a Enxada"),
                        ChatHelpFormatter.Entry.of("/santuario borda", "Liga/desliga a borda em poeira"),
                        ChatHelpFormatter.Entry.of("/santuario info", "Mostra áreas, dimensões e confiáveis"),
                        ChatHelpFormatter.Entry.of("/santuario remover", "Remove a área onde você está pisando"),
                        ChatHelpFormatter.Entry.of("/santuario confiar <jogador>", "Autoriza alguém a entrar e construir", "/santuario confiar "),
                        ChatHelpFormatter.Entry.of("/santuario desconfiar <jogador>", "Remove acesso de um confiável", "/santuario desconfiar "),
                        ChatHelpFormatter.Entry.of("/santuario confiaveis", "Lista os confiáveis atuais no chat")
                ),
                "Clique em qualquer comando acima para preenchê-lo no chat.");
    }

    private void sendSiegeHelp(Player player) {
        long prepMin = settings.siege().prepDuration().getSeconds() / 60;
        long activeMin = settings.siege().activeDuration().toMinutes();
        long shieldHours = settings.siege().shieldDuration().toHours();
        ChatHelpFormatter.send(player,
                "Cerco 24/7 (/cerco)",
                "Carga de Cerco a até " + settings.siege().activationRadiusBlocks() + " blocos de um Clã inimigo (Obsidiana = " + settings.siege().obsidianHits() + " TNTs).",
                List.of(
                        ChatHelpFormatter.Entry.of("/cerco status", "Mostra cercos em andamento e escudo do seu clã"),
                        ChatHelpFormatter.Entry.of("/mods itens", "Abre receita 3×3 da Carga de Cerco"),
                        ChatHelpFormatter.Entry.of("/coroa", "Vê pontuação de Cercos, Defesas e Troféus"),
                        ChatHelpFormatter.Entry.of("/clan diplomacia", "Consulta aliados, tréguas e rivais")
                ),
                "Fluxo: DM Discord → " + prepMin + "m preparo → " + activeMin + "m saque/Troféus → " + shieldHours + "h escudo.");
    }

    private void sendRaidHelp(Player player) {
        String subtitle = settings.war().raidsEnabled()
                ? "Raids agendadas · formato de data: 2026-07-08T20:00 (horário de Belém)."
                : "Raids agendadas estão temporariamente pausadas (use Cerco 24/7 em /cerco help).";
        ChatHelpFormatter.send(player,
                "Raids Agendadas (/raid)",
                subtitle,
                List.of(
                        ChatHelpFormatter.Entry.of("/raid declarar <tag> <diamantes> <d1> <d2> <d3>", "Propõe 3 horários para raid oficial", "/raid declarar "),
                        ChatHelpFormatter.Entry.of("/raid agendar <id> <1|2|3>", "Escolhe um dos 3 horários como defensor", "/raid agendar "),
                        ChatHelpFormatter.Entry.of("/raid status [id]", "Consulta estado e captura da raid", "/raid status"),
                        ChatHelpFormatter.Entry.of("/raid premio", "Explica entrega de prêmios no cofre do vencedor")
                ),
                "Clique em qualquer comando acima para preenchê-lo no chat.");
    }

    private void sendClanInfo(Player player, Clan clan) {
        String colorCode = supporters == null ? "§b" : supporters.resolveClanTagColor(clan).legacyCode();
        String leaderName = resolveName(clan.owner());
        long online = clan.members().keySet().stream().map(Bukkit::getPlayer).filter(p -> p != null && p.isOnline()).count();
        List<String> allies = state.activeAllyIds(clan.id()).stream()
                .map(state::clan).flatMap(Optional::stream).map(c -> "[" + c.tag() + "]").sorted().toList();
        List<String> enemies = state.enemyIds(clan.id()).stream()
                .map(state::clan).flatMap(Optional::stream).map(c -> "[" + c.tag() + "]").sorted().toList();
        int trophies = state.trophiesOfClan(clan.id()).size();
        String shield = state.hasSiegeShield(clan.id(), Instant.now()) ? "§aAtivo" : "§cVulnerável";

        player.sendMessage("§8────────────────────────────────────────");
        player.sendMessage(colorCode + "§l[" + clan.tag() + "] §f§l" + clan.name());
        player.sendMessage("§7Líder: §e" + leaderName + " §8· §7Membros: §a" + online + "§7/§f" + clan.members().size() + " online");
        player.sendMessage("§7Área: §b" + clan.claimedBlocks() + "/" + claims.clanMaxBlocks(clan) + " blocos² §8(" + clan.claimAreas().size() + " zona(s))");
        player.sendMessage("§7Aliados: " + (allies.isEmpty() ? "§8nenhum" : "§a" + String.join(", ", allies)));
        player.sendMessage("§7Inimigos: " + (enemies.isEmpty() ? "§8nenhum" : "§c" + String.join(", ", enemies)));
        player.sendMessage("§7Cofre: §b" + clan.cofferDiamonds() + "♦ §8· §7Troféus: §6" + trophies + " §8· §7Escudo: " + shield);
        player.sendMessage("§8────────────────────────────────────────");
    }

    private void sendClanMembersList(Player player, Clan clan) {
        player.sendMessage("§6✦ Membros de §f[" + clan.tag() + "] " + clan.name() + " §7(" + clan.members().size() + "):");
        clan.members().entrySet().stream()
                .sorted(Comparator
                        .comparingInt((Map.Entry<UUID, ClanRole> e) -> e.getValue().ordinal())
                        .thenComparing(e -> resolveName(e.getKey()), String.CASE_INSENSITIVE_ORDER))
                .forEach(entry -> {
                    boolean online = Bukkit.getPlayer(entry.getKey()) != null;
                    String dot = online ? "§a●" : "§8○";
                    player.sendMessage("  " + dot + " §f" + resolveName(entry.getKey()) + " §7— §e" + clans.roleLabel(entry.getValue()));
                });
    }

    private void sendClanServerList(Player player) {
        List<Clan> all = state.clans().stream()
                .sorted(Comparator.comparingInt((Clan c) -> c.members().size()).reversed()
                        .thenComparing(Clan::tag, String.CASE_INSENSITIVE_ORDER))
                .toList();
        if (all.isEmpty()) {
            player.sendMessage("§7Nenhum clã fundado ainda. Use §f/clan criar <nome> <tag>§7.");
            return;
        }
        player.sendMessage("§6✦ Clãs do Servidor §7(" + all.size() + ") — clique em uma tag para ver info:");
        for (Clan clan : all) {
            int rgb = supporters == null ? 0x55FFFF : supporters.resolveClanTagColor(clan).rgb();
            Component line = Component.text("  ▸ ", NamedTextColor.GOLD)
                    .append(Component.text("[" + clan.tag() + "]", TextColor.color(rgb), TextDecoration.BOLD))
                    .append(Component.text(" " + clan.name(), NamedTextColor.WHITE))
                    .append(Component.text(" — " + clan.members().size() + " membros · " + clan.claimedBlocks() + " blocos²", NamedTextColor.GRAY))
                    .clickEvent(ClickEvent.runCommand("/clan info " + clan.tag()))
                    .hoverEvent(HoverEvent.showText(Component.text("Clique para abrir /clan info " + clan.tag(), NamedTextColor.GREEN)));
            player.sendMessage(line);
        }
    }

    private void sendClanTrustedList(Player player, Clan clan) {
        Set<UUID> trusted = state.clanTrustedPlayers(clan.id());
        if (trusted.isEmpty()) {
            player.sendMessage("§7Nenhum jogador externo confiável no território de [" + clan.tag() + "].");
            return;
        }
        String names = trusted.stream().map(this::resolveName).sorted(String.CASE_INSENSITIVE_ORDER).reduce((a, b) -> a + ", " + b).orElse("");
        player.sendMessage("§aConfiáveis de [" + clan.tag() + "] (" + trusted.size() + "): §f" + names);
    }

    private void sendSanctuaryTrustedList(Player player) {
        Set<UUID> trusted = state.sanctuaryTrustedPlayers(player.getUniqueId());
        if (trusted.isEmpty()) {
            player.sendMessage("§7Nenhum jogador confiável no seu Santuário. Use §f/santuario confiar <jogador> §7ou §f/santuario§7.");
            return;
        }
        String names = trusted.stream().map(this::resolveName).sorted(String.CASE_INSENSITIVE_ORDER).reduce((a, b) -> a + ", " + b).orElse("");
        player.sendMessage("§aConfiáveis do seu Santuário (" + trusted.size() + "): §f" + names);
    }

    private Clan ownClan(Player player) { return state.clanOf(player.getUniqueId()).orElseThrow(() -> new IllegalArgumentException("Você não pertence a um clã.")); }
    private ClaimWandService requireWand() { if (claimWand == null) throw new IllegalStateException("Serviço de demarcação indisponível."); return claimWand; }
    private NemetonGuiService requireGui() { if (gui == null) throw new IllegalStateException("Interface gráfica indisponível."); return gui; }
    private Clan clanTag(String tag) { return state.clanByTag(tag).orElseThrow(() -> new IllegalArgumentException("Clã '" + tag + "' não encontrado.")); }
    private Raid raidId(String id) { return raids.byShortId(id).orElseThrow(() -> new IllegalArgumentException("Raid não encontrada.")); }
    private Instant parseSlot(String text) { return LocalDateTime.parse(text, SLOT_FORMAT).atZone(ZONE).toInstant(); }
    private void requireRaidsEnabled() { if (!settings.war().raidsEnabled()) throw new IllegalArgumentException("Raids estão temporariamente pausadas pela administração."); }
    private void requireArgs(String[] args, int count) { if (args.length < count) throw new IllegalArgumentException("Argumentos insuficientes. Use o comando de ajuda."); }

    private OfflinePlayer resolveOffline(String name) {
        Player online = Bukkit.getPlayerExact(name);
        return online != null ? online : Bukkit.getOfflinePlayer(name);
    }

    private String resolveName(UUID id) {
        Player online = Bukkit.getPlayer(id);
        if (online != null) return online.getName();
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name == null || name.isBlank() ? id.toString().substring(0, 8) : name;
    }

    private int count(Player player, Material type) {
        return Arrays.stream(player.getInventory().getStorageContents())
                .filter(Objects::nonNull)
                .filter(i -> i.getType() == type)
                .mapToInt(ItemStack::getAmount)
                .sum();
    }

    private boolean bedrockGuide(Player player) {
        return BedrockForms.sendSimple(plugin, player, "Guia do Nemeton",
                "Clareira (Hub): zona 100% segura.\n\n"
                        + "Checkpoints & TPA (/ponto + /tpa): até 5 pontos iguais para todos (0% P2W) no Overworld, Nether e End + /tpa e /tpahere com 3s parado e 60s cooldown.\n\n"
                        + "Santuário (/santuario): até 1.024 blocos² impenetráveis — estranhos não entram, sem PvP e sem TNT.\n\n"
                        + "Clãs (/clan + /cerco + /coroa): PvP 24/7, Troféus colocáveis de Boss, Cerco com Carga de Cerco e Diplomacia (Alianças & Inimigos).\n\n"
                        + "Mercado da Mara (/mercado): compra e venda offline 100% em Esmeraldas e Diamantes.\n\n"
                        + "Apoiador (/apoiador): 100% cosmético (0% P2W).\n\n"
                        + "Nemeton+ (/mods itens): 4 Grandes Bosses, Relíquias, Rituais e receitas 3×3.",
                index -> {
                    switch (index) {
                        case 0 -> experience.giveGuide(player, false);
                        case 1 -> experience.claimStarterKit(player);
                        case 2 -> player.performCommand("mercado");
                        case 3 -> player.performCommand("coroa");
                        case 4 -> player.performCommand("apoiador");
                        case 5 -> player.performCommand("santuario");
                        case 6 -> player.performCommand("clan");
                        case 7 -> player.performCommand("cerco help");
                        case 8 -> player.performCommand("mods itens");
                        case 9 -> player.performCommand("mapa");
                        default -> { }
                    }
                },
                "Receber livro", "Pegar /kit", "Mercado da Mara", "Coroa da Clareira", "✨ Apoiador (0% P2W)", "Santuário (Paz)", "Clãs (Guerra)", "Cerco 24/7", "Receitas (/mods itens)", "Abrir mapa", "Fechar");
    }

    private boolean openRaidMenu(Player player) {
        String content = settings.war().raidsEnabled()
                ? "Raids estão habilitadas.\nUse declarar para propor três horários."
                : "Raids e modo de guerra estão desativados neste alpha.\nUse /cerco para cercos 24/7.";
        return BedrockForms.sendSimple(plugin, player, "Raids", content, index -> {
            if (index == 0) player.performCommand("raid status");
            else if (index == 1 && settings.war().raidsEnabled()) raidDeclareForm(player);
        }, settings.war().raidsEnabled()
                ? new String[]{"Status", "Declarar raid", "Fechar"}
                : new String[]{"Status", "Fechar"});
    }

    private void raidDeclareForm(Player player) {
        BedrockForms.sendInput(plugin, player, "Declarar raid",
                values -> {
                    try {
                        Clan attacker = ownClan(player);
                        Clan defender = clanTag(values.get(0).trim());
                        int stake = Integer.parseInt(values.get(1).trim());
                        List<Instant> slots = List.of(parseSlot(values.get(2).trim()), parseSlot(values.get(3).trim()), parseSlot(values.get(4).trim()));
                        Raid created = raids.declare(attacker, defender, player.getUniqueId(), stake, slots);
                        player.sendMessage("§aRaid declarada: " + RaidService.shortId(created.id()));
                    } catch (IllegalArgumentException | DateTimeException exception) {
                        player.sendMessage("§c" + exception.getMessage());
                    }
                },
                new BedrockForms.Input("Tag defensora", "TAG"),
                new BedrockForms.Input("Diamantes", "16"),
                new BedrockForms.Input("Horário 1", "2026-07-08T20:00"),
                new BedrockForms.Input("Horário 2", "2026-07-08T21:00"),
                new BedrockForms.Input("Horário 3", "2026-07-08T22:00"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            List<String> options = switch (cmd) {
                case "clan" -> List.of(
                        "help", "ajuda", "criar", "info", "lista", "explorar",
                        "renomear", "tag", "cor", "transferir", "dissolver",
                        "convidar", "aceitar", "sair", "membros", "promover", "rebaixar", "expulsar",
                        "claim", "confirmar", "cancelar", "unclaim", "borda",
                        "confiar", "desconfiar", "confiaveis", "cofre",
                        "diplomacia", "aliar", "romper", "acesso", "inimigo", "paz", "chat");
                case "santuario" -> List.of(
                        "help", "ajuda", "marcar", "expandir", "confirmar", "cancelar",
                        "borda", "info", "remover", "confiar", "desconfiar", "confiaveis");
                case "raid" -> List.of("help", "ajuda", "declarar", "agendar", "status", "premio");
                case "cerco" -> List.of("status", "help", "ajuda");
                case "menu", "painel" -> List.of("help", "ajuda");
                case "kit" -> List.of("lascado");
                default -> List.of();
            };
            return filterPrefix(options, prefix);
        }
        if (args.length == 2 && cmd.equals("clan")) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (List.of("info", "aliar", "romper", "acesso", "inimigo", "rival", "paz", "desinimigo", "neutro").contains(sub)) {
                return filterPrefix(state.clans().stream().map(Clan::tag).toList(), prefix);
            }
            if (List.of("convidar", "expulsar", "promover", "rebaixar", "transferir", "confiar", "desconfiar").contains(sub)) {
                return filterPrefix(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), prefix);
            }
            if (sub.equals("cofre")) {
                return filterPrefix(List.of("definir", "depositar"), prefix);
            }
            if (sub.equals("cor")) {
                return filterPrefix(List.of("padrao", "esmeralda", "ouro", "ametista", "rubi", "neve"), prefix);
            }
            if (sub.equals("dissolver")) {
                return filterPrefix(List.of("confirmar"), prefix);
            }
        }
        if (args.length == 3 && cmd.equals("clan") && args[0].equalsIgnoreCase("acesso")) {
            return filterPrefix(List.of("ativar", "desativar"), prefix);
        }
        if (args.length == 3 && cmd.equals("clan") && args[0].equalsIgnoreCase("cofre") && args[1].equalsIgnoreCase("depositar")) {
            return filterPrefix(List.of("1", "8", "16", "32", "tudo"), prefix);
        }
        if (args.length == 2 && cmd.equals("santuario") && (args[0].equalsIgnoreCase("confiar") || args[0].equalsIgnoreCase("desconfiar"))) {
            return filterPrefix(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), prefix);
        }
        return List.of();
    }

    private List<String> filterPrefix(List<String> options, String prefix) {
        return options.stream().filter(opt -> opt.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
