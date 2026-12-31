package dev.nemeton.domain;

import dev.nemeton.command.ChatHelpFormatter;
import dev.nemeton.service.NemetonGuiService;
import dev.nemeton.service.SupporterService;
import dev.nemeton.state.ServerState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class T14UxAndClanRulesTest {

    @Test
    void enforcesAllGuiTitlesWithinTwentySixCharsIncludingDynamicAndPaginatedTitles() {
        List<String> staticTitles = NemetonGuiService.allStaticTitles();
        assertThat(staticTitles).isNotEmpty();
        assertThat(staticTitles).allSatisfy(title -> assertThat(title.length())
                .as("Static GUI title '%s' must fit within %d chars", title, ClanRules.MAX_GUI_TITLE_LENGTH)
                .isLessThanOrEqualTo(ClanRules.MAX_GUI_TITLE_LENGTH));

        assertThat(NemetonGuiService.clanMainTitle("ABCDEFGH"))
                .isEqualTo("Clã • [ABCDEFGH]")
                .hasSizeLessThanOrEqualTo(ClanRules.MAX_GUI_TITLE_LENGTH);
        assertThat(NemetonGuiService.clanMainTitle("GN")).isEqualTo("Clã • [GN]");
        assertThat(NemetonGuiService.clanMainTitle("")).isEqualTo(NemetonGuiService.TITLE_CLAN_MAIN);

        for (String base : staticTitles) {
            String paged = NemetonGuiService.pagedTitle(base, 11, 25);
            assertThat(paged.length())
                    .as("Paged GUI title '%s' from '%s' must fit within %d chars", paged, base, ClanRules.MAX_GUI_TITLE_LENGTH)
                    .isLessThanOrEqualTo(ClanRules.MAX_GUI_TITLE_LENGTH);
        }
    }

    @Test
    void formatsClickableHelpOneCommandPerLineWithoutPipeWalls() {
        List<ChatHelpFormatter.Entry> entries = List.of(
                ChatHelpFormatter.Entry.of("/clan", "Abre o painel de clãs"),
                ChatHelpFormatter.Entry.of("/clan criar <nome> <tag>", "Cria um novo clã", "/clan criar "),
                ChatHelpFormatter.Entry.of("/clan info [tag]", "Mostra informações do clã", "/clan info ")
        );

        List<Component> lines = ChatHelpFormatter.format("Clãs (/clan)", "Subtítulo limpo", entries, "Rodapé");
        assertThat(lines).hasSize(entries.size() + 5);

        List<Component> commandLines = lines.subList(3, 3 + entries.size());
        for (int i = 0; i < entries.size(); i++) {
            Component line = commandLines.get(i);
            String plain = PlainTextComponentSerializer.plainText().serialize(line);
            assertThat(plain).contains(entries.get(i).command());
            assertThat(plain).doesNotContain(" | ");
            assertThat(line.hoverEvent()).isNotNull();
            assertThat(line.clickEvent()).isEqualTo(ClickEvent.suggestCommand(entries.get(i).suggest()));
        }

        assertThat(ChatHelpFormatter.isHelpArg("help")).isTrue();
        assertThat(ChatHelpFormatter.isHelpArg("AJUDA")).isTrue();
        assertThat(ChatHelpFormatter.isHelpArg("?")).isTrue();
        assertThat(ChatHelpFormatter.isHelpArg("criar")).isFalse();
    }

    @Test
    void composesClanTagWithRichHoverClickSupporterAndChampionVisuals() {
        Component hover = SupporterService.buildClanHover(
                "Guardiões", "GN", 0x4ADE80, "oLuaLascado",
                2, 5, 1024, 12800,
                List.of("SOL"), List.of("CAOS"), 42);
        String hoverPlain = PlainTextComponentSerializer.plainText().serialize(hover);
        assertThat(hoverPlain)
                .contains("Guardiões")
                .contains("[GN]")
                .contains("oLuaLascado")
                .contains("2/5 online")
                .contains("1024/12800 blocos²")
                .contains("SOL")
                .contains("CAOS")
                .contains("42♦")
                .contains("/clan info GN");

        SupporterService.ClanVisual clanVisual = new SupporterService.ClanVisual("GN", 0x4ADE80, hover, "/clan info GN");

        Component regularMember = SupporterService.buildDisplayComponent("Lucas", null, false, clanVisual);
        assertThat(regularMember).isNotNull();
        assertThat(PlainTextComponentSerializer.plainText().serialize(regularMember)).isEqualTo("[GN] Lucas");
        Component tagChild = regularMember.children().getFirst();
        assertThat(tagChild.hoverEvent()).isNotNull();
        assertThat(tagChild.clickEvent()).isEqualTo(ClickEvent.runCommand("/clan info GN"));

        Supporter supporter = SupporterRules.computeGrant(
                null, UUID.randomUUID(), "oLuaLascado", null, SupporterTier.LIFETIME,
                PaymentProvider.MANUAL, null, 30, Instant.parse("2026-12-31T12:00:00Z"))
                .withTitleText(SupporterCosmetics.TitlePreset.GUARDIAO.name(), Instant.parse("2026-12-31T12:00:00Z"));
        Component fullComposed = SupporterService.buildDisplayComponent("oLuaLascado", supporter, true, clanVisual);
        assertThat(PlainTextComponentSerializer.plainText().serialize(fullComposed))
                .contains("[GN]")
                .contains("👑")
                .contains("oLuaLascado")
                .contains("Guardião")
                .contains("[Campeão]");

        assertThat(SupporterService.buildDisplayComponent("Solo", null, false, null)).isNull();
    }

    @Test
    void validatesClanEditingDissolveGuardsAndSymmetricEnemyDiplomacy() {
        assertThat(ClanRules.validateName("  Guardiões  do  Nemeton  ")).isEqualTo("Guardiões do Nemeton");
        assertThat(ClanRules.validateTag("  gn01 ")).isEqualTo("GN01");
        assertThatThrownBy(() -> ClanRules.validateName("ab")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ClanRules.validateTag("A")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ClanRules.validateTag("TOO_LONG_9")).isInstanceOf(IllegalArgumentException.class);

        ClanRules.ensureCanDissolve(false, false, 0);
        assertThatThrownBy(() -> ClanRules.ensureCanDissolve(true, false, 0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Cerco");
        assertThatThrownBy(() -> ClanRules.ensureCanDissolve(false, true, 0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Raid");
        assertThatThrownBy(() -> ClanRules.ensureCanDissolve(false, false, 1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Troféus");

        assertThatThrownBy(() -> ClanRules.ensureCanRequestAlliance(true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("rivalidade");
        assertThatThrownBy(() -> ClanRules.ensureCanDeclareEnemy(false, false, true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("aliança");
        assertThatThrownBy(() -> ClanRules.ensureCanDeclareEnemy(false, true, false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ClanRules.ensureCanDeclareEnemy(true, false, false))
                .isInstanceOf(IllegalArgumentException.class);

        UUID leader = UUID.randomUUID();
        UUID officer = UUID.randomUUID();
        Clan clanA = new Clan(UUID.randomUUID(), "Guardiões", "GN", leader);
        clanA.addMember(officer, ClanRole.MEMBER);
        clanA.rename("Sentinela");
        clanA.retag("snt");
        clanA.transferOwner(officer);
        assertThat(clanA.name()).isEqualTo("Sentinela");
        assertThat(clanA.tag()).isEqualTo("SNT");
        assertThat(clanA.owner()).isEqualTo(officer);
        assertThat(clanA.roleOf(officer)).isEqualTo(ClanRole.LEADER);
        assertThat(clanA.roleOf(leader)).isEqualTo(ClanRole.OFFICER);

        Clan clanB = new Clan(UUID.randomUUID(), "Caos", "CAOS", UUID.randomUUID());
        ServerState state = new ServerState();
        state.addClan(clanA);
        state.addClan(clanB);

        ClanEnemy enemy = ClanEnemy.of(clanB.id(), clanA.id(), clanB.id(), Instant.now());
        assertThat(enemy.clanA().compareTo(enemy.clanB())).isLessThan(0);
        state.putClanEnemy(enemy);
        assertThat(state.areEnemies(clanA.id(), clanB.id())).isTrue();
        assertThat(state.areEnemies(clanB.id(), clanA.id())).isTrue();
        assertThat(state.enemyIds(clanA.id())).containsExactly(clanB.id());

        state.trustClan(clanA.id(), UUID.randomUUID());
        state.setSiegeShield(clanA.id(), Instant.now().plusSeconds(3600));
        state.removeClan(clanA.id());
        assertThat(state.clan(clanA.id())).isEmpty();
        assertThat(state.areEnemies(clanA.id(), clanB.id())).isFalse();
        assertThat(state.clanTrustedPlayers(clanA.id())).isEmpty();
        assertThat(state.siegeShieldUntil(clanA.id())).isEmpty();
    }
}
