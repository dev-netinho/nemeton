package dev.nemeton;

import dev.nemeton.command.NemetonCommands;
import dev.nemeton.config.Settings;
import dev.nemeton.domain.Clan;
import dev.nemeton.integration.*;
import dev.nemeton.listener.*;
import dev.nemeton.persistence.*;
import dev.nemeton.service.*;
import dev.nemeton.state.ServerState;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.plugin.java.JavaPlugin;

public final class NemetonPlugin extends JavaPlugin {
    private Database database;
    private RaidService raidService;
    private TradeService tradeService;
    private BackpackService backpackService;
    private SupplyDropService supplyDropService;
    private ClaimWandService claimWandService;
    private TutorialService tutorialService;
    private DiscordBridge discordBridge;

    @Override public void onEnable() {
        saveDefaultConfig(); Settings settings = Settings.load(getConfig());
        try {
            if (settings.database().password().equals("change-me") || settings.database().password().isBlank()) {
                throw new IllegalStateException("Defina DB_PASSWORD antes de iniciar; a senha padrão é recusada.");
            }
            database = new Database(settings.database()); database.migrate(); NemetonRepository repository = new NemetonRepository(database); ServerState state = repository.load();
            RegionGateway regions = new RegionGateway(settings); DiscordBridge discord = new DiscordBridge(settings.discord()); this.discordBridge = discord;
            regions.ensureNemeton();
            regions.cleanupLegacyChunkRegions();
            for (Clan clan : state.clans()) clan.claimAreas().forEach(area -> {
                java.util.Set<java.util.UUID> access = new java.util.HashSet<>(clan.members().keySet()); access.addAll(state.clanTrustedPlayers(clan.id())); regions.createClanArea(area, access);
            });
            state.allSanctuaryAreas().forEach((area, owner) -> regions.createSanctuaryArea(area, owner, state.sanctuaryTrustedPlayers(owner)));
            ClanService clans = new ClanService(state, repository, regions, discord, settings); clans.setPlugin(this); ClaimService claims = new ClaimService(state, repository, regions, clans, settings);
            AllianceService alliances = new AllianceService(state, repository, clans, settings, regions, discord); clans.setMemberChangeHook(alliances::reconcileClan); claims.setAllianceService(alliances); alliances.reconcileAll(); RaidService raids = new RaidService(this, state, repository, regions, discord, settings); this.raidService = raids; raids.setAllianceService(alliances);
            CrownService crown = new CrownService(this, settings, state, repository, discord);
            SiegeService sieges = new SiegeService(state, repository, regions, claims, discord, settings); sieges.setAllianceService(alliances); sieges.setCrownService(crown);
            TeleportService teleports = new TeleportService(this, settings, state); ExperienceService experience = new ExperienceService(this, settings); NemetonCommands commands = new NemetonCommands(this, settings, state, clans, claims, alliances, raids, sieges, teleports, experience, repository);
            CheckpointService checkpoints = new CheckpointService(this, settings, state, repository, teleports);
            GraveService graves = new GraveService(this); TradeService trades = new TradeService(this); this.tradeService = trades;
            MarketService market = new MarketService(this, settings, repository);
            LobbyService lobby = new LobbyService(this, settings); MapService maps = new MapService(this, settings);
            BackpackService backpacks = new BackpackService(this); this.backpackService = backpacks;
            NemetonPlusService plus = new NemetonPlusService(this);
            TrophyService trophies = new TrophyService(this, settings, state, repository, plus, crown, discord);
            BossEventService bossEvents = new BossEventService(this, settings, state, repository, claims, plus, crown, discord);
            SupplyDropService supplyDrops = new SupplyDropService(this, settings, state, claims, plus, discord); this.supplyDropService = supplyDrops;
            SupporterService supporters = new SupporterService(this, settings, state, repository, claims, teleports, crown, plus, discord);
            ClaimWandService claimWand = new ClaimWandService(this, state, claims, clans, teleports, supporters);
            this.claimWandService = claimWand;
            NemetonGuiService gui = new NemetonGuiService(this, settings, state, clans, claims, alliances, supporters, claimWand, repository);
            commands.setClaimWandService(claimWand);
            commands.setSupporterService(supporters);
            commands.setGuiService(gui);
            clans.setVisualRefreshHook(supporters::refreshMembersVisuals);
            alliances.setVisualRefreshHook(supporters::refreshMembersVisuals);
            claims.setClanVisualRefreshHook(supporters::refreshClanVisuals);
            sieges.setClanVisualRefreshHook(supporters::refreshClanVisuals);
            TutorialService tutorial = new TutorialService(this, settings, state, claims, teleports, market, plus, crown, supporters);
            this.tutorialService = tutorial;
            tutorial.registerAdvancements();
            experience.setTutorialService(tutorial);
            claimWand.setSanctuaryClaimedHook(tutorial::onSanctuaryClaimed);
            plus.setEssenceFoundHook(tutorial::onEssenceFound);
            ArmorStandPoseService armorStands = new ArmorStandPoseService(this, state, claims, supporters);
            clans.setTagColorProvider(supporters::clanTagColorCode);
            crown.setVisualRefreshHook(supporters::refreshVisual);
            lobby.setPhase2Services(market, supplyDrops, crown);
            lobby.setSupporterService(supporters);
            lobby.setTutorialService(tutorial);
            ResourcePackService resourcePacks = new ResourcePackService(this);
            registerCommand("clan", commands); registerCommand("santuario", commands); registerCommand("raid", commands); registerCommand("cerco", commands); registerCommand("menu", commands); registerCommand("nemeton", commands); registerCommand("guia", commands); registerCommand("kit", commands);
            registerCommand("lapide", graves); registerCommand("troca", trades);
            registerCommand("mercado", market); registerCommand("coroa", crown);
            registerCommand("mapa", maps); registerCommand("mochila", backpacks);
            registerCommand("mods", plus);
            registerCommand("apoiador", supporters); registerCommand("fly", supporters); registerCommand("hat", supporters);
            registerCommand("craft", supporters); registerCommand("loom", supporters); registerCommand("stonecutter", supporters);
            registerCommand("armorstand", armorStands);
            registerCommand("tutorial", tutorial);
            registerCommand("ponto", checkpoints); registerCommand("sethome", checkpoints); registerCommand("delhome", checkpoints);
            registerCommand("tpa", checkpoints); registerCommand("tpahere", checkpoints); registerCommand("tpaccept", checkpoints); registerCommand("tpadeny", checkpoints);
            PluginCommand adminCommand = getCommand("nemetonadmin"); if (adminCommand == null) throw new IllegalStateException("Comando ausente: nemetonadmin"); adminCommand.setExecutor(lobby);
            Bukkit.getPluginManager().registerEvents(new ProtectionListener(state, claims, raids, sieges, trophies, plus, discord, settings), this);
            Bukkit.getPluginManager().registerEvents(new PlayerListener(this, settings, raids, experience), this);
            Bukkit.getPluginManager().registerEvents(graves, this);
            Bukkit.getPluginManager().registerEvents(trades, this);
            Bukkit.getPluginManager().registerEvents(market, this);
            Bukkit.getPluginManager().registerEvents(crown, this);
            Bukkit.getPluginManager().registerEvents(bossEvents, this);
            Bukkit.getPluginManager().registerEvents(supplyDrops, this);
            Bukkit.getPluginManager().registerEvents(supporters, this);
            Bukkit.getPluginManager().registerEvents(claimWand, this);
            Bukkit.getPluginManager().registerEvents(gui, this);
            Bukkit.getPluginManager().registerEvents(tutorial, this);
            Bukkit.getPluginManager().registerEvents(checkpoints, this);
            Bukkit.getPluginManager().registerEvents(armorStands, this);
            Bukkit.getPluginManager().registerEvents(lobby, this);
            Bukkit.getPluginManager().registerEvents(backpacks, this);
            Bukkit.getPluginManager().registerEvents(plus, this);
            Bukkit.getPluginManager().registerEvents(resourcePacks, this);
            Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
                @org.bukkit.event.EventHandler public void move(org.bukkit.event.player.PlayerMoveEvent event) { if (event.getTo() != null) teleports.moved(event.getPlayer()); }
                @org.bukkit.event.EventHandler(ignoreCancelled = true) public void damage(org.bukkit.event.entity.EntityDamageEvent event) {
                    if (event.getEntity() instanceof org.bukkit.entity.Player victim && event.getFinalDamage() > 0) teleports.onDamage(victim);
                }
                @org.bukkit.event.EventHandler(ignoreCancelled = true) public void combat(org.bukkit.event.entity.EntityDamageByEntityEvent event) {
                    if (event.getEntity() instanceof org.bukkit.entity.Player victim) teleports.tagCombat(victim.getUniqueId());
                    if (event.getDamager() instanceof org.bukkit.entity.Player attacker) teleports.tagCombat(attacker.getUniqueId());
                    else if (event.getDamager() instanceof org.bukkit.entity.Projectile proj && proj.getShooter() instanceof org.bukkit.entity.Player shooter) teleports.tagCombat(shooter.getUniqueId());
                }
                @org.bukkit.event.EventHandler public void quit(org.bukkit.event.player.PlayerQuitEvent event) { teleports.onQuit(event.getPlayer().getUniqueId()); }
            }, this);
            Bukkit.getScheduler().runTaskTimer(this, raids::tick, 20L, 20L);
            Bukkit.getScheduler().runTaskTimer(this, sieges::tick, 20L, 20L);
            Bukkit.getScheduler().runTaskTimer(this, supplyDrops::tick, 20L, 20L);
            Bukkit.getScheduler().runTaskTimer(this, supporters::tickFlightGuard, 10L, 10L);
            Bukkit.getScheduler().runTaskTimer(this, claimWand::tickBorders, 10L, 10L);
            Bukkit.getScheduler().runTaskTimer(this, tutorial::tick, 1L, 1L);
            Bukkit.getScheduler().runTaskTimer(this, supporters::tickParticles, settings.supporter().particleIntervalTicks(), settings.supporter().particleIntervalTicks());
            Bukkit.getScheduler().runTaskTimer(this, trophies::tickScoring, 1200L, 1200L);
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, crown::checkMonthlyRollover, 600L, 6000L);
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, supporters::tickExpirations, 200L, 1200L);
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, supporters::pollApprovedOrders, 120L, 200L);
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, supporters::syncDiscordRoles, 400L, 1200L);
            Bukkit.getScheduler().runTaskAsynchronously(this, supporters::syncKnownPlayersOnStartup);
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, clans::tickWarStates, 1200L, 1200L);
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> discord.pollClanChannels(state.clans(), message ->
                    Bukkit.getScheduler().runTask(this, () -> clans.chatFromDiscord(message.clan(), message.displayName(), message.content()))), 60L, 60L);
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, discord::pollSuggestionVotes, 80L, 60L);
            DiscordCommands discordCommands = new DiscordCommands(this, discord, state, clans, raids, crown);
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, discordCommands::registerWhenReady, 200L, 200L);
            Bukkit.getScheduler().runTaskTimerAsynchronously(this, clans::syncDiscordRoles, 1200L, 1200L);
            Bukkit.getScheduler().runTask(this, raids::recoverOrphans);
            Bukkit.getScheduler().runTask(this, sieges::recoverOnStartup);
            Bukkit.getScheduler().runTaskLater(this, trophies::syncHologramsOnStartup, 60L);
            Bukkit.getScheduler().runTaskLater(this, crown::spawnChampionMonument, 220L);
            Bukkit.getScheduler().runTaskLater(this, supporters::spawnMural, 225L);
            discord.startDirectMessageForwarder(this);
            getLogger().info("NemetonCore ativo: " + state.clans().size() + " clãs, " + state.trophies().size() + " troféus, "
                    + state.totalCheckpoints() + " checkpoints e "
                    + state.activeSupporters(java.time.Instant.now()).size() + " apoiadores carregados.");
        } catch (Exception exception) {
            getLogger().severe("Não foi possível iniciar o NemetonCore: " + exception.getMessage()); exception.printStackTrace(); Bukkit.getPluginManager().disablePlugin(this);
        }
    }
    private void registerCommand(String name, TabExecutor executor) { PluginCommand command = getCommand(name); if (command == null) throw new IllegalStateException("Comando ausente: " + name); command.setExecutor(executor); command.setTabCompleter(executor); }
    @Override public void onDisable() { if (tutorialService != null) tutorialService.shutdown(); if (claimWandService != null) claimWandService.shutdown(); if (supplyDropService != null) supplyDropService.shutdown(); if (discordBridge != null) discordBridge.stopDirectMessageForwarder(); if (backpackService != null) backpackService.shutdown(); if (tradeService != null) tradeService.shutdown(); if (raidService != null) raidService.shutdown(); if (database != null) database.close(); }
}
