package dev.nemeton.persistence;

import dev.nemeton.config.Settings;
import dev.nemeton.domain.*;
import dev.nemeton.state.ServerState;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.ResultSet;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class DatabaseIntegrationTest {
    @Container static final MariaDBContainer<?> MARIA = new MariaDBContainer<>("mariadb:11.7");

    @Test void migratesTheCompleteSchemaAndPersistsClanEnemiesAndSafeClanDissolve() throws Exception {
        Settings.Database settings = new Settings.Database(MARIA.getHost(), MARIA.getMappedPort(3306), MARIA.getDatabaseName(), MARIA.getUsername(), MARIA.getPassword(), 2);
        try (Database database = new Database(settings)) {
            database.migrate();
            try (var connection = database.connection(); var statement = connection.prepareStatement("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=?")) {
                statement.setString(1, MARIA.getDatabaseName());
                try (ResultSet result = statement.executeQuery()) {
                    result.next();
                    assertThat(result.getInt(1)).isGreaterThanOrEqualTo(19);
                }
            }

            NemetonRepository repo = new NemetonRepository(database);
            UUID leaderA = UUID.randomUUID();
            UUID officerA = UUID.randomUUID();
            UUID leaderB = UUID.randomUUID();
            Clan clanA = new Clan(UUID.randomUUID(), "Guardiões", "GN", leaderA);
            Clan clanB = new Clan(UUID.randomUUID(), "Caos", "CAOS", leaderB);
            repo.insertClan(clanA);
            repo.insertClan(clanB);
            repo.addMember(clanA.id(), officerA, ClanRole.MEMBER);

            repo.updateClanIdentity(clanA.id(), "Sentinela", "SNT");
            repo.transferClanOwner(clanA.id(), leaderA, officerA);
            repo.insertClanEnemy(ClanEnemy.of(clanA.id(), clanB.id(), clanA.id(), Instant.now()));

            ServerState loaded = repo.load();
            Clan reloadedA = loaded.clan(clanA.id()).orElseThrow();
            assertThat(reloadedA.name()).isEqualTo("Sentinela");
            assertThat(reloadedA.tag()).isEqualTo("SNT");
            assertThat(reloadedA.owner()).isEqualTo(officerA);
            assertThat(reloadedA.roleOf(officerA)).isEqualTo(ClanRole.LEADER);
            assertThat(reloadedA.roleOf(leaderA)).isEqualTo(ClanRole.OFFICER);
            assertThat(loaded.areEnemies(clanA.id(), clanB.id())).isTrue();

            Instant now = Instant.now();
            Raid terminalRaid = new Raid(
                    UUID.randomUUID(), clanA.id(), clanB.id(), RaidState.COMPLETED, 8,
                    List.of(now.plusSeconds(3600), now.plusSeconds(7200), now.plusSeconds(10800)),
                    now.plusSeconds(1800), 1, now, now.plusSeconds(600), 120, clanA.id());
            repo.insertRaid(terminalRaid);

            repo.deleteClan(clanA.id());
            ServerState afterDelete = repo.load();
            assertThat(afterDelete.clan(clanA.id())).isEmpty();
            assertThat(afterDelete.areEnemies(clanA.id(), clanB.id())).isFalse();
        }
    }
}
