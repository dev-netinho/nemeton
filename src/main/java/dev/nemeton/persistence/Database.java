package dev.nemeton.persistence;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import dev.nemeton.config.Settings;
import org.flywaydb.core.Flyway;

import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.function.Function;

public final class Database implements AutoCloseable {
    private final HikariDataSource dataSource;

    public Database(Settings.Database settings) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(settings.jdbcUrl());
        config.setDriverClassName("org.mariadb.jdbc.Driver");
        config.setUsername(settings.username());
        config.setPassword(settings.password());
        config.setMaximumPoolSize(settings.poolSize());
        config.setMinimumIdle(1);
        config.setPoolName("NemetonDB");
        config.setConnectionTimeout(10_000);
        this.dataSource = new HikariDataSource(config);
    }

    public void migrate() {
        var flywayConfig = Flyway.configure(Database.class.getClassLoader())
                .dataSource(dataSource)
                .locations("classpath:db/migration");
        if (tableExists("clans") && flywayHistoryCount() == 0) {
            if (tableExists("flyway_schema_history")) dropEmptyFlywayHistory();
            String baseline = tableExists("sanctuary_areas") ? "6"
                    : tableExists("supporters") ? "5"
                    : tableExists("clan_trophies") ? "4"
                    : tableExists("clan_sieges") ? "3"
                    : tableExists("clan_trust") ? "2" : "1";
            flywayConfig.baselineOnMigrate(true).baselineVersion(baseline);
        }
        flywayConfig.load().migrate();
        if (!tableExists("clans")) runInitialSchema();
        if (!tableExists("clan_trust")) runSqlResource("/db/migration/V2__clan_trust_and_permanent_war.sql");
        if (!tableExists("clan_sieges")) runSqlResource("/db/migration/V3__siege_system.sql");
        if (!tableExists("clan_trophies")) runSqlResource("/db/migration/V4__phase2_bosses_market_events.sql");
        if (!tableExists("supporters")) runSqlResource("/db/migration/V5__supporters_system.sql");
        if (!tableExists("sanctuary_areas")) runSqlResource("/db/migration/V6__block_exact_territories.sql");
    }

    public Connection connection() throws SQLException { return dataSource.getConnection(); }

    private int flywayHistoryCount() {
        if (!tableExists("flyway_schema_history")) return 0;
        try (Connection connection = connection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM flyway_schema_history")) {
            return result.next() ? result.getInt(1) : 0;
        } catch (SQLException exception) {
            throw new PersistenceException(exception);
        }
    }

    private void dropEmptyFlywayHistory() {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE flyway_schema_history");
        } catch (SQLException exception) {
            throw new PersistenceException(exception);
        }
    }

    private boolean tableExists(String table) {
        try (Connection connection = connection();
             ResultSet result = connection.getMetaData().getTables(connection.getCatalog(), null, table, new String[]{"TABLE"})) {
            return result.next();
        } catch (SQLException exception) {
            throw new PersistenceException(exception);
        }
    }

    private void runInitialSchema() {
        runSqlResource("/db/migration/V1__initial_schema.sql");
    }

    private void runSqlResource(String resource) {
        try (var input = Database.class.getResourceAsStream(resource)) {
            if (input == null) throw new IllegalStateException("Migration " + resource + " não encontrada no JAR.");
            String sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            try (Connection connection = connection(); Statement statement = connection.createStatement()) {
                for (String raw : sql.split(";")) {
                    String command = raw.strip();
                    if (!command.isBlank()) statement.execute(command);
                }
            }
        } catch (Exception exception) {
            throw new PersistenceException(exception);
        }
    }

    public <T> T transaction(SqlFunction<Connection, T> work) {
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.apply(connection);
                connection.commit();
                return result;
            } catch (Exception exception) {
                connection.rollback();
                throw new PersistenceException(exception);
            }
        } catch (SQLException exception) {
            throw new PersistenceException(exception);
        }
    }

    @Override public void close() { dataSource.close(); }

    @FunctionalInterface public interface SqlFunction<T, R> { R apply(T value) throws Exception; }
    public static final class PersistenceException extends RuntimeException { public PersistenceException(Throwable cause) { super(cause); } }
}
