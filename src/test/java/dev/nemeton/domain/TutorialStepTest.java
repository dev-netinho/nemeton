package dev.nemeton.domain;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TutorialStepTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void chainsAllSevenStepsInOrderWithValidPaper263AdvancementJson() throws Exception {
        JsonNode root = JSON.readTree(TutorialStep.rootAdvancementJson());
        assertThat(root.path("display").path("icon").path("id").asText()).startsWith("minecraft:");
        assertThat(root.path("display").path("show_toast").asBoolean()).isFalse();

        TutorialStep[] steps = TutorialStep.values();
        assertThat(steps).hasSize(7);

        for (int i = 0; i < steps.length; i++) {
            TutorialStep step = steps[i];
            assertThat(step.index()).isEqualTo(i);
            assertThat(step.displayNumber()).isEqualTo(i + 1);
            assertThat(TutorialStep.byIndex(i)).contains(step);
            if (i + 1 < steps.length) {
                assertThat(step.next()).contains(steps[i + 1]);
            } else {
                assertThat(step.next()).isEmpty();
            }

            JsonNode node = JSON.readTree(step.toAdvancementJson());
            assertThat(node.path("parent").asText()).isEqualTo(step.rootParentKey());
            assertThat(node.path("display").path("icon").path("id").asText()).startsWith("minecraft:");
            assertThat(node.path("display").path("show_toast").asBoolean()).isTrue();
            assertThat(node.path("display").path("announce_to_chat").asBoolean()).isFalse();
            assertThat(node.path("display").path("frame").asText()).isIn(List.of("task", "goal", "challenge"));
            assertThat(node.path("criteria").path("done").path("trigger").asText()).isEqualTo("minecraft:impossible");
            assertThat(step.calloutAction().length()).isLessThanOrEqualTo(52);
            assertThat(step.calloutDetail().length()).isLessThanOrEqualTo(56);
        }
    }

    @Test
    void mapsNpcRolesAndCommandsToExpectedSteps() {
        assertThat(TutorialStep.forNpcRole("guide")).contains(TutorialStep.EIRA);
        assertThat(TutorialStep.forNpcRole("wilds")).contains(TutorialStep.TARIN);
        assertThat(TutorialStep.forNpcRole("trade")).contains(TutorialStep.MARA);
        assertThat(TutorialStep.forNpcRole("clans")).contains(TutorialStep.BORIN);
        assertThat(TutorialStep.forNpcRole("mods")).contains(TutorialStep.NARA);
        assertThat(TutorialStep.forNpcRole("unknown")).isEmpty();

        assertThat(TutorialStep.forCommand("kit")).contains(TutorialStep.EIRA);
        assertThat(TutorialStep.forCommand("santuario")).contains(TutorialStep.TARIN);
        assertThat(TutorialStep.forCommand("mercado")).contains(TutorialStep.MARA);
        assertThat(TutorialStep.forCommand("cerco")).contains(TutorialStep.BORIN);
        assertThat(TutorialStep.forCommand("mods")).contains(TutorialStep.NARA);
        assertThat(TutorialStep.forCommand("coroa")).contains(TutorialStep.CROWN);
        assertThat(TutorialStep.forCommand("apoiador")).contains(TutorialStep.SUPPORTER);
        assertThat(TutorialStep.forCommand("vip")).contains(TutorialStep.SUPPORTER);
        assertThat(TutorialStep.forCommand("help")).isEmpty();
    }
}
