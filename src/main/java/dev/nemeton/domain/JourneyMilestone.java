package dev.nemeton.domain;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public enum JourneyMilestone {
    INTRO_WATCHED(
            "despertar",
            "nemeton:tutorial/root",
            "O Despertar",
            "Contemplou a Árvore Ancestral e os portões da Clareira",
            "minecraft:oak_sapling",
            "task",
            ""
    ),
    ENTERED_WILDS(
            "portoes",
            "nemeton:tutorial/despertar",
            "Além dos Portões",
            "Cruzou a muralha rumo às terras selvagens",
            "minecraft:compass",
            "task",
            "§6⚔ Terras selvagens: §7PvP ativo aqui. Quando achar seu lugar, use §f/santuario marcar §7(mão vazia)."
    ),
    BASE_EXPOSED_HINT(
            "abrigo",
            "nemeton:tutorial/portoes",
            "Hora do Abrigo",
            "Descobriu como selar a base com a Enxada de Demarcação",
            "minecraft:chest",
            "task",
            "§e⚠ Bloco desprotegido! §7Deixe a mão vazia e use §f/santuario marcar §7para selar até 1.024 blocos²."
    ),
    FIRST_SANCTUARY(
            "santuario",
            "nemeton:tutorial/abrigo",
            "Santuário Selado",
            "Protegeu sua primeira área bloco a bloco",
            "minecraft:netherite_hoe",
            "goal",
            "§a✦ Santuário protegido! §7Use §f/santuario borda §7para ver a poeira e §f/santuario confiar <nick> §7para amigos."
    ),
    FIRST_CURRENCY(
            "mercado",
            "nemeton:tutorial/portoes",
            "Moeda Viva",
            "Conheceu a economia 100% física do Nemeton",
            "minecraft:emerald",
            "task",
            "§6✦ Economia física: §7compre e venda mesmo offline em Esmeraldas/Diamantes com §f/mercado§7."
    ),
    FIRST_ESSENCE(
            "reliquias",
            "nemeton:tutorial/portoes",
            "Relíquia Despertada",
            "Encontrou uma Essência do Nemeton ou explorou o Nemeton+",
            "minecraft:amethyst_shard",
            "goal",
            "§d✦ Nemeton+: §7veja receitas 3×3 visuais e os 4 Grandes Bosses em §f/mods itens§7."
    ),
    WAR_AND_CROWN(
            "guerra",
            "nemeton:tutorial/portoes",
            "Clãs & Coroa",
            "Descobriu Clãs, Cerco 24/7 e a Coroa da Clareira",
            "minecraft:tnt",
            "task",
            "§c✦ Guerra & Coroa: §7assista ao Diorama 3D de Cerco em §f/tutorial §7ou veja o placar em §f/coroa§7."
    ),
    MASTER_OF_CLEARING(
            "mestre",
            "nemeton:tutorial/santuario",
            "Mestre da Clareira",
            "Dominou os pilares da Jornada do Nemeton!",
            "minecraft:nether_star",
            "challenge",
            "§6§l✦ Jornada do Nemeton concluída! §7Os Capítulos e Dioramas 3D continuam livres em §f/tutorial§7."
    );

    private static final Set<JourneyMilestone> CORE_REQUIREMENTS = EnumSet.of(
            ENTERED_WILDS, FIRST_SANCTUARY, FIRST_CURRENCY, FIRST_ESSENCE, WAR_AND_CROWN
    );

    private final String key;
    private final String parentKey;
    private final String toastTitle;
    private final String toastDescription;
    private final String iconId;
    private final String frame;
    private final String chatTip;

    JourneyMilestone(String key, String parentKey, String toastTitle, String toastDescription,
                     String iconId, String frame, String chatTip) {
        this.key = key;
        this.parentKey = parentKey;
        this.toastTitle = toastTitle;
        this.toastDescription = toastDescription;
        this.iconId = iconId;
        this.frame = frame;
        this.chatTip = chatTip;
    }

    public String key() { return key; }
    public String advancementPath() { return "tutorial/" + key; }
    public String parentKey() { return parentKey; }
    public String toastTitle() { return toastTitle; }
    public String toastDescription() { return toastDescription; }
    public String iconId() { return iconId; }
    public String frame() { return frame; }
    public String chatTip() { return chatTip; }
    public String pdcFlagKey() { return "journey_m_" + key; }

    public static Set<JourneyMilestone> coreRequirements() {
        return Set.copyOf(CORE_REQUIREMENTS);
    }

    public static boolean qualifiesForMastery(Set<JourneyMilestone> completed) {
        return completed != null && completed.containsAll(CORE_REQUIREMENTS);
    }

    public static Optional<JourneyMilestone> forCommand(String commandName) {
        if (commandName == null) return Optional.empty();
        return switch (commandName.toLowerCase(Locale.ROOT)) {
            case "mercado", "ah", "loja", "troca", "comercio" -> Optional.of(FIRST_CURRENCY);
            case "mods", "vanillaplus", "nemetonplus", "reliquias" -> Optional.of(FIRST_ESSENCE);
            case "clan", "cerco", "raid", "coroa", "ranking", "temporada" -> Optional.of(WAR_AND_CROWN);
            default -> Optional.empty();
        };
    }

    public String toAdvancementJson() {
        String color = switch (frame) {
            case "challenge" -> "gold";
            case "goal" -> "yellow";
            default -> "green";
        };
        return """
                {
                  "parent": "%s",
                  "display": {
                    "icon": { "id": "%s" },
                    "title": { "text": "%s", "color": "%s" },
                    "description": { "text": "%s" },
                    "frame": "%s",
                    "show_toast": true,
                    "announce_to_chat": false,
                    "hidden": false
                  },
                  "criteria": {
                    "done": { "trigger": "minecraft:impossible" }
                  },
                  "requirements": [["done"]],
                  "sends_telemetry_event": false
                }
                """.formatted(
                parentKey,
                iconId,
                escape(toastTitle),
                color,
                escape(toastDescription),
                frame
        );
    }

    public static String rootAdvancementJson() {
        return """
                {
                  "display": {
                    "icon": { "id": "minecraft:flowering_azalea" },
                    "title": { "text": "Nemeton", "color": "green" },
                    "description": { "text": "Jornada Viva da Clareira" },
                    "background": "minecraft:gui/advancements/backgrounds/stone",
                    "frame": "task",
                    "show_toast": false,
                    "announce_to_chat": false,
                    "hidden": false
                  },
                  "criteria": {
                    "done": { "trigger": "minecraft:impossible" }
                  },
                  "requirements": [["done"]],
                  "sends_telemetry_event": false
                }
                """;
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
