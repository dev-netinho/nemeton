package dev.nemeton.domain;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.nemeton.service.LobbyBlueprint;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class TutorialV2Test {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void definesSixDistinctChaptersWithCompactGuiMetadata() {
        assertThat(TutorialChapter.GUI_TITLE.length()).isLessThanOrEqualTo(26);
        assertThat(TutorialChapter.GUI_SIZE).isEqualTo(27);

        TutorialChapter[] chapters = TutorialChapter.values();
        assertThat(chapters).hasSize(6);

        Set<Integer> reservedSlots = Set.of(
                TutorialChapter.PROGRESS_SLOT,
                TutorialChapter.MUTE_SLOT,
                TutorialChapter.CLOSE_SLOT,
                TutorialChapter.RESET_SLOT
        );
        Set<Integer> usedSlots = new HashSet<>();
        Set<String> keys = new HashSet<>();

        for (int i = 0; i < chapters.length; i++) {
            TutorialChapter chapter = chapters[i];
            assertThat(chapter.index()).isEqualTo(i);
            assertThat(keys.add(chapter.key())).isTrue();
            assertThat(chapter.guiSlot()).isBetween(0, TutorialChapter.GUI_SIZE - 1);
            assertThat(reservedSlots).doesNotContain(chapter.guiSlot());
            assertThat(usedSlots.add(chapter.guiSlot())).isTrue();
            assertThat(chapter.iconId()).startsWith("minecraft:");
            assertThat(chapter.loreLines()).hasSizeBetween(1, 3);
            for (String line : chapter.loreLines()) {
                assertThat(line.length()).isLessThanOrEqualTo(52);
            }
            assertThat(TutorialChapter.byKey(chapter.key())).contains(chapter);
            assertThat(TutorialChapter.byGuiSlot(chapter.guiSlot())).contains(chapter);
        }

        assertThat(TutorialChapter.byKey("clan")).contains(TutorialChapter.CLANS_SIEGE);
        assertThat(TutorialChapter.byKey("reliquias")).contains(TutorialChapter.BOSSES_PLUS);
        assertThat(TutorialChapter.byKey("apoiador")).contains(TutorialChapter.CROWN_SUPPORTER);
        assertThat(TutorialChapter.byKey("inexistente")).isEmpty();
    }

    @Test
    void buildsValidPaper263AdvancementTreeAndMasteryRules() throws Exception {
        JsonNode root = JSON.readTree(JourneyMilestone.rootAdvancementJson());
        assertThat(root.path("display").path("icon").path("id").asText()).startsWith("minecraft:");
        assertThat(root.path("display").path("show_toast").asBoolean()).isFalse();

        Set<String> validParents = new HashSet<>();
        validParents.add("nemeton:tutorial/root");
        for (JourneyMilestone milestone : JourneyMilestone.values()) {
            validParents.add("nemeton:" + milestone.advancementPath());
        }

        Set<String> keys = new HashSet<>();
        for (JourneyMilestone milestone : JourneyMilestone.values()) {
            assertThat(keys.add(milestone.key())).isTrue();
            assertThat(validParents).contains(milestone.parentKey());
            assertThat(milestone.parentKey()).isNotEqualTo("nemeton:" + milestone.advancementPath());

            JsonNode node = JSON.readTree(milestone.toAdvancementJson());
            assertThat(node.path("parent").asText()).isEqualTo(milestone.parentKey());
            assertThat(node.path("display").path("icon").path("id").asText()).startsWith("minecraft:");
            assertThat(node.path("display").path("show_toast").asBoolean()).isTrue();
            assertThat(node.path("display").path("announce_to_chat").asBoolean()).isFalse();
            assertThat(node.path("display").path("frame").asText()).isIn(List.of("task", "goal", "challenge"));
            assertThat(node.path("criteria").path("done").path("trigger").asText()).isEqualTo("minecraft:impossible");
            assertThat(milestone.toastTitle().length()).isLessThanOrEqualTo(32);
            assertThat(milestone.toastDescription().length()).isLessThanOrEqualTo(68);
        }

        Set<JourneyMilestone> partial = EnumSet.of(
                JourneyMilestone.ENTERED_WILDS,
                JourneyMilestone.FIRST_SANCTUARY,
                JourneyMilestone.FIRST_CURRENCY,
                JourneyMilestone.FIRST_ESSENCE
        );
        assertThat(JourneyMilestone.qualifiesForMastery(partial)).isFalse();

        partial.add(JourneyMilestone.WAR_AND_CROWN);
        assertThat(JourneyMilestone.qualifiesForMastery(partial)).isTrue();

        assertThat(JourneyMilestone.forCommand("mercado")).contains(JourneyMilestone.FIRST_CURRENCY);
        assertThat(JourneyMilestone.forCommand("mods")).contains(JourneyMilestone.FIRST_ESSENCE);
        assertThat(JourneyMilestone.forCommand("cerco")).contains(JourneyMilestone.WAR_AND_CROWN);
        assertThat(JourneyMilestone.forCommand("coroa")).contains(JourneyMilestone.WAR_AND_CROWN);
        assertThat(JourneyMilestone.forCommand("help")).isEmpty();
    }

    @Test
    void cinematicPathHasSmoothFiniteCameraPosesAndZeroCollisionsWithLobbyBlueprint() {
        Map<Long, String> blueprint = LobbyBlueprint.generate();
        assertThat(CinematicPath.acts()).hasSize(4);
        assertThat(CinematicPath.SEGMENT_TICKS).isBetween(15, 59);

        for (CinematicPath.Act act : CinematicPath.acts()) {
            assertThat(act.title().length())
                    .as("act %d title length (%s)", act.index(), act.title())
                    .isLessThanOrEqualTo(CinematicPath.MAX_TITLE_LENGTH);
            assertThat(act.subtitle().length())
                    .as("act %d subtitle length (%s)", act.index(), act.subtitle())
                    .isLessThanOrEqualTo(CinematicPath.MAX_SUBTITLE_LENGTH);
            assertThat(act.keyframes()).hasSize(3);

            float previousYaw = Float.NaN;
            for (int t = act.startTick(); t < act.endTick(); t++) {
                float yaw = CinematicPath.sampleJava(t).yaw();
                if (!Float.isNaN(previousYaw)) {
                    assertThat(Math.abs(yaw - previousYaw))
                            .as("act %d continuous yaw at tick %d", act.index(), t)
                            .isLessThan(15.0f);
                }
                previousYaw = yaw;
            }

            for (int k = 0; k < act.keyframes().size(); k++) {
                CinematicPath.Keyframe kf = act.keyframes().get(k);
                assertLineOfSightClear(kf.eye(), kf.look(), blueprint, "act " + act.index() + " kf " + k);
            }
            assertLineOfSightClear(act.bedrockShot().eye(), act.bedrockShot().look(), blueprint, "bedrock act " + act.index());
        }

        for (int tick = 0; tick < CinematicPath.TOTAL_TICKS; tick++) {
            CinematicPath.CameraPose pose = CinematicPath.sampleJava(tick);
            assertFiniteAndClear(pose, blueprint, "java tick " + tick);
        }

        for (int act = 0; act < CinematicPath.acts().size(); act++) {
            CinematicPath.CameraPose pose = CinematicPath.sampleBedrockAct(act);
            assertFiniteAndClear(pose, blueprint, "bedrock act " + act);
        }

        CinematicPath.CameraPose landing = CinematicPath.sampleJava(CinematicPath.TOTAL_TICKS - 1);
        assertThat(landing.dx()).isBetween(-0.5, 0.5);
        assertThat(landing.dy()).isBetween(2.2, 3.0);
        assertThat(landing.dz()).isBetween(15.5, 16.5);
    }

    private void assertLineOfSightClear(CinematicPath.Vec3 eye, CinematicPath.Vec3 target,
                                        Map<Long, String> blueprint, String label) {
        double dx = target.x() - eye.x();
        double dy = target.y() - eye.y();
        double dz = target.z() - eye.z();
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = (int) (dist * 4.0);
        for (int i = 0; i < steps; i++) {
            double d = i / 4.0;
            if (d > dist - 2.2) break;
            double u = d / dist;
            int bx = (int) Math.floor(eye.x() + dx * u);
            int by = (int) Math.floor(eye.y() + dy * u);
            int bz = (int) Math.floor(eye.z() + dz * u);
            String block = blueprint.getOrDefault(LobbyBlueprint.pack(bx, by, bz), "minecraft:air");
            assertThat(block)
                    .as(label + " sightline clear at (" + bx + "," + by + "," + bz + ")")
                    .isEqualTo("minecraft:air");
        }
    }

    private void assertFiniteAndClear(CinematicPath.CameraPose pose, Map<Long, String> blueprint, String label) {
        assertThat(Double.isFinite(pose.dx())).as(label + " dx").isTrue();
        assertThat(Double.isFinite(pose.dy())).as(label + " dy").isTrue();
        assertThat(Double.isFinite(pose.dz())).as(label + " dz").isTrue();
        assertThat(Float.isFinite(pose.yaw())).as(label + " yaw").isTrue();
        assertThat(Float.isFinite(pose.pitch())).as(label + " pitch").isTrue();
        assertThat(pose.pitch()).as(label + " pitch").isBetween(-85f, 85f);
        assertThat(pose.dy()).as(label + " above ground").isGreaterThanOrEqualTo(2.0);

        int bx = (int) Math.floor(pose.dx());
        int by = (int) Math.floor(pose.dy());
        int bz = (int) Math.floor(pose.dz());
        String eyeBlock = blueprint.getOrDefault(LobbyBlueprint.pack(bx, by, bz), "minecraft:air");
        assertThat(eyeBlock).as(label + " eye clear at (" + bx + "," + by + "," + bz + ")").isEqualTo("minecraft:air");
    }
}
