package dev.nemeton.config;

import org.bukkit.configuration.file.FileConfiguration;

import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Settings {
    private static final Pattern ENV = Pattern.compile("^\\$\\{([A-Z0-9_]+):([^}]*)}$");
    private final Database database;
    private volatile Hub hub;
    private final Claims claims;
    private final War war;
    private final SiegeConfig siege;
    private final Discord discord;
    private final BossConfig bosses;
    private final TrophyConfig trophies;
    private final MarketConfig market;
    private final EventsConfig events;
    private final SupporterConfig supporter;
    private final TeleportConfig teleports;

    public Settings(Database database, Hub hub, Claims claims, War war, SiegeConfig siege, Discord discord,
                    BossConfig bosses, TrophyConfig trophies, MarketConfig market, EventsConfig events,
                    SupporterConfig supporter, TeleportConfig teleports) {
        this.database = database;
        this.hub = hub;
        this.claims = claims;
        this.war = war;
        this.siege = siege;
        this.discord = discord;
        this.bosses = bosses;
        this.trophies = trophies;
        this.market = market;
        this.events = events;
        this.supporter = supporter;
        this.teleports = teleports;
    }

    public Settings(Database database, Hub hub, Claims claims, War war, SiegeConfig siege, Discord discord,
                    BossConfig bosses, TrophyConfig trophies, MarketConfig market, EventsConfig events,
                    SupporterConfig supporter) {
        this(database, hub, claims, war, siege, discord, bosses, trophies, market, events, supporter, TeleportConfig.defaults());
    }

    public Settings(Database database, Hub hub, Claims claims, War war, SiegeConfig siege, Discord discord,
                    BossConfig bosses, TrophyConfig trophies, MarketConfig market, EventsConfig events) {
        this(database, hub, claims, war, siege, discord, bosses, trophies, market, events, SupporterConfig.defaults());
    }

    public Settings(Database database, Hub hub, Claims claims, War war, SiegeConfig siege, Discord discord) {
        this(database, hub, claims, war, siege, discord, BossConfig.defaults(), TrophyConfig.defaults(),
                MarketConfig.defaults(), EventsConfig.defaults());
    }

    public Settings(Database database, Hub hub, Claims claims, War war, Discord discord) {
        this(database, hub, claims, war, SiegeConfig.defaults(), discord);
    }

    public static Settings load(FileConfiguration config) {
        Database database = new Database(
                env(config.getString("database.host", "database")),
                config.getInt("database.port", 3306),
                env(config.getString("database.name", "nemeton")),
                env(config.getString("database.username", "nemeton")),
                env(config.getString("database.password", "change-me")),
                config.getInt("database.pool-size", 6));
        Hub hub = new Hub(config.getString("nemeton.world", "world"), config.getDouble("nemeton.x", .5),
                config.getDouble("nemeton.y", 80), config.getDouble("nemeton.z", .5),
                (float) config.getDouble("nemeton.yaw", 0), (float) config.getDouble("nemeton.pitch", 0),
                config.getDouble("nemeton.center-x", config.getDouble("nemeton.x", .5)),
                config.getDouble("nemeton.center-z", config.getDouble("nemeton.z", .5)),
                config.getInt("nemeton.radius", 128),
                Duration.ofSeconds(config.getLong("nemeton.teleport-warmup-seconds", 3)),
                Duration.ofMinutes(config.getLong("nemeton.teleport-cooldown-minutes", 5)));
        Claims claims = new Claims(config.getInt("claims.sanctuary-limit", 4), config.getInt("claims.clan-base", 6),
                config.getInt("claims.clan-per-member", 4), config.getInt("claims.clan-maximum", 50),
                config.getInt("claims.war-bonus-percent", 25));
        War war = new War(config.getBoolean("war.raids-enabled", false),
                Duration.ofHours(config.getLong("war.activation-hours", 72)),
                Duration.ofDays(config.getLong("war.minimum-active-days", 7)),
                Duration.ofHours(config.getLong("war.truce-hours", 72)),
                Duration.ofHours(config.getLong("war.declaration-minimum-hours", 24)),
                Duration.ofHours(config.getLong("war.declaration-maximum-hours", 72)),
                Duration.ofHours(config.getLong("war.defender-choice-hours", 12)),
                Duration.ofMinutes(config.getLong("war.duration-minutes", 60)),
                config.getInt("war.capture-seconds", 180), config.getInt("war.death-lock-seconds", 60),
                config.getInt("war.minimum-team-size", 2), config.getInt("war.maximum-team-size", 6),
                config.getInt("war.minimum-stake", 16), config.getInt("war.maximum-stake", 64));
        SiegeConfig siege = new SiegeConfig(
                config.getBoolean("siege.enabled", true),
                Duration.ofSeconds(config.getLong("siege.prep-seconds", 180)),
                Duration.ofMinutes(config.getLong("siege.duration-minutes", 30)),
                Duration.ofHours(config.getLong("siege.shield-hours", 12)),
                config.getInt("siege.activation-radius-blocks", 64),
                config.getInt("siege.obsidian-hits", 5),
                config.getInt("siege.crying-obsidian-hits", 6),
                config.getInt("siege.coffer-loot-percent", 50));
        Discord discord = new Discord(config.getBoolean("discord.enabled", false), env(config.getString("discord.guild-id", "")),
                firstNonBlank(System.getenv("DISCORD_BOT_TOKEN"), env(config.getString("discord.bot-token", ""))),
                env(config.getString("discord.clans-category-id", "")), env(config.getString("discord.alerts-channel-id", "")),
                env(config.getString("discord.approved-role-id", "")),
                env(config.getString("discord.clan-leader-role-id", "")),
                env(config.getString("discord.clan-officer-role-id", "")),
                env(config.getString("discord.clan-member-role-id", "")),
                env(config.getString("discord.supporter-role-id", "")),
                env(config.getString("discord.leaders-channel-id", "")),
                env(config.getString("discord.recruitment-channel-id", "")),
                env(config.getString("discord.suggestions-channel-id", "")),
                env(config.getString("discord.dm-log-channel-id", "")),
                env(config.getString("discord.bot-user-id", "")),
                Duration.ofMinutes(config.getLong("discord.intrusion-cooldown-minutes", 10)));
        BossConfig bosses = new BossConfig(
                config.getDouble("bosses.elder-guardian-health-multiplier", 1.6),
                config.getDouble("bosses.warden-health-multiplier", 1.25),
                Duration.ofMinutes(config.getLong("bosses.ritual-cooldown-minutes", 30)));
        TrophyConfig trophies = new TrophyConfig(
                config.getInt("trophies.points-per-tick", 10),
                Duration.ofMinutes(config.getLong("trophies.tick-interval-minutes", 60)));
        MarketConfig market = new MarketConfig(
                config.getInt("market.max-listings-per-player", 12),
                config.getInt("market.max-price", 2304));
        List<String> dropTimes = config.getStringList("events.supply-drop.times");
        if (dropTimes.isEmpty()) dropTimes = List.of("14:00", "20:00", "23:00");
        SupplyDropConfig supplyDrop = new SupplyDropConfig(
                config.getBoolean("events.supply-drop.enabled", true),
                List.copyOf(dropTimes),
                Duration.ofSeconds(config.getLong("events.supply-drop.countdown-seconds", 180)),
                config.getInt("events.supply-drop.min-radius", 350),
                config.getInt("events.supply-drop.max-radius", 1600),
                Duration.ofMinutes(config.getLong("events.supply-drop.despawn-minutes", 20)));
        CrownConfig crown = new CrownConfig(
                config.getInt("events.crown.trophy-points-per-hour", 10),
                config.getInt("events.crown.boss-kill-points", 100),
                config.getInt("events.crown.weekly-boss-bonus-points", 150),
                config.getInt("events.crown.siege-win-points", 75),
                config.getInt("events.crown.siege-defense-points", 60),
                config.getInt("events.crown.trophy-steal-points", 50));
        SupporterConfig supporter = new SupporterConfig(
                config.getBoolean("supporter.enabled", true),
                config.getString("supporter.luckperms-group", "apoiador"),
                Math.max(1, config.getInt("supporter.monthly-days", 30)),
                Math.max(4, config.getInt("supporter.particle-interval-ticks", 10)),
                Math.max(2, config.getInt("supporter.fall-protection-seconds", 8)),
                Math.max(4, config.getInt("supporter.mural-max-entries", 14)));
        TeleportConfig teleports = new TeleportConfig(
                Math.max(1, config.getInt("teleports.max-checkpoints", 5)),
                Duration.ofSeconds(Math.max(0, config.getLong("teleports.warmup-seconds", 3))),
                Duration.ofSeconds(Math.max(0, config.getLong("teleports.cooldown-seconds", 60))),
                Duration.ofSeconds(Math.max(10, config.getLong("teleports.tpa-expire-seconds", 60))));
        return new Settings(database, hub, claims, war, siege, discord, bosses, trophies, market,
                new EventsConfig(supplyDrop, crown), supporter, teleports);
    }

    private static String env(String value) {
        if (value == null) return "";
        Matcher matcher = ENV.matcher(value);
        if (!matcher.matches()) return value;
        return System.getenv().getOrDefault(matcher.group(1), matcher.group(2));
    }
    private static String firstNonBlank(String first, String second) { return first != null && !first.isBlank() ? first : second; }

    public Database database() { return database; }
    public Hub hub() { return hub; }
    public Claims claims() { return claims; }
    public War war() { return war; }
    public SiegeConfig siege() { return siege; }
    public Discord discord() { return discord; }
    public BossConfig bosses() { return bosses; }
    public TrophyConfig trophies() { return trophies; }
    public MarketConfig market() { return market; }
    public EventsConfig events() { return events; }
    public SupporterConfig supporter() { return supporter; }
    public TeleportConfig teleports() { return teleports; }
    public void updateHub(Hub hub) { this.hub = hub; }

    public record Database(String host, int port, String name, String username, String password, int poolSize) {
        public String jdbcUrl() { return "jdbc:mariadb://" + host + ":" + port + "/" + name + "?useUnicode=true&characterEncoding=utf8"; }
    }
    public record Hub(String world, double x, double y, double z, float yaw, float pitch,
                      double centerX, double centerZ, int radius,
                      Duration warmup, Duration cooldown) {}
    public record Claims(int sanctuaryLimit, int clanBase, int clanPerMember, int clanMaximum, int warBonusPercent) {}
    public record War(boolean raidsEnabled, Duration activation, Duration minimumActive, Duration truce, Duration declarationMinimum,
                      Duration declarationMaximum, Duration choiceWindow, Duration duration, int captureSeconds,
                      int deathLockSeconds, int minimumTeam, int maximumTeam, int minimumStake, int maximumStake) {}
    public record SiegeConfig(boolean enabled, Duration prepDuration, Duration activeDuration, Duration shieldDuration,
                              int activationRadiusBlocks, int obsidianHits, int cryingObsidianHits, int cofferLootPercent) {
        public static SiegeConfig defaults() {
            return new SiegeConfig(true, Duration.ofSeconds(180), Duration.ofMinutes(30), Duration.ofHours(12), 64, 5, 6, 50);
        }
    }
    public record Discord(boolean enabled, String guildId, String botToken, String clansCategoryId,
                          String alertsChannelId, String approvedRoleId,
                          String clanLeaderRoleId, String clanOfficerRoleId, String clanMemberRoleId,
                          String supporterRoleId,
                          String leadersChannelId, String recruitmentChannelId, String suggestionsChannelId,
                          String dmLogChannelId, String botUserId,
                          Duration intrusionCooldown) {
        public Discord(boolean enabled, String guildId, String botToken, String clansCategoryId,
                       String alertsChannelId, String approvedRoleId,
                       String clanLeaderRoleId, String clanOfficerRoleId, String clanMemberRoleId,
                       String leadersChannelId, String recruitmentChannelId, String suggestionsChannelId,
                       String dmLogChannelId, String botUserId, Duration intrusionCooldown) {
            this(enabled, guildId, botToken, clansCategoryId, alertsChannelId, approvedRoleId,
                    clanLeaderRoleId, clanOfficerRoleId, clanMemberRoleId, "",
                    leadersChannelId, recruitmentChannelId, suggestionsChannelId, dmLogChannelId, botUserId, intrusionCooldown);
        }
    }

    public record SupporterConfig(boolean enabled, String luckPermsGroup, int monthlyDays,
                                  int particleIntervalTicks, int fallProtectionSeconds, int muralMaxEntries) {
        public static SupporterConfig defaults() {
            return new SupporterConfig(true, "apoiador", 30, 10, 8, 14);
        }
    }

    public record TeleportConfig(int maxCheckpoints, Duration warmup, Duration cooldown, Duration tpaExpire) {
        public static TeleportConfig defaults() {
            return new TeleportConfig(5, Duration.ofSeconds(3), Duration.ofSeconds(60), Duration.ofSeconds(60));
        }
    }

    public record BossConfig(double elderGuardianHealthMultiplier, double wardenHealthMultiplier,
                             Duration ritualCooldown) {
        public static BossConfig defaults() {
            return new BossConfig(1.6, 1.25, Duration.ofMinutes(30));
        }
    }

    public record TrophyConfig(int pointsPerTick, Duration tickInterval) {
        public static TrophyConfig defaults() {
            return new TrophyConfig(10, Duration.ofMinutes(60));
        }
    }

    public record MarketConfig(int maxListingsPerPlayer, int maxPrice) {
        public static MarketConfig defaults() {
            return new MarketConfig(12, 2304);
        }
    }

    public record SupplyDropConfig(boolean enabled, List<String> times, Duration countdown,
                                   int minRadius, int maxRadius, Duration despawn) {
        public static SupplyDropConfig defaults() {
            return new SupplyDropConfig(true, List.of("14:00", "20:00", "23:00"),
                    Duration.ofSeconds(180), 350, 1600, Duration.ofMinutes(20));
        }
    }

    public record CrownConfig(int trophyPointsPerHour, int bossKillPoints, int weeklyBossBonusPoints,
                              int siegeWinPoints, int siegeDefensePoints, int trophyStealPoints) {
        public static CrownConfig defaults() {
            return new CrownConfig(10, 100, 150, 75, 60, 50);
        }
    }

    public record EventsConfig(SupplyDropConfig supplyDrop, CrownConfig crown) {
        public static EventsConfig defaults() {
            return new EventsConfig(SupplyDropConfig.defaults(), CrownConfig.defaults());
        }
    }
}
