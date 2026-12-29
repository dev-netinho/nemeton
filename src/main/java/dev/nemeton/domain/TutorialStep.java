package dev.nemeton.domain;

import java.util.Optional;

public enum TutorialStep {
    EIRA(
            0,
            "eira",
            "Clareira Segura",
            "Conheceu a Eira e o começo rápido",
            "minecraft:oak_sapling",
            "task",
            -13, 21, 3.85,
            false,
            "Fale com a Eira (ou use /kit)",
            "Clique na Eira ou pegue /kit",
            "Zona 100% segura · Sem PvP · Sem grife"
    ),
    TARIN(
            1,
            "tarin",
            "Santuário & Enxada",
            "Aprendeu a demarcar bloco a bloco e ver bordas",
            "minecraft:netherite_hoe",
            "task",
            20, 10, 3.85,
            false,
            "Fale com Tarin (ou use /santuario)",
            "Clique no Tarin · Mão vazia + /santuario marcar",
            "Enxada até 1.024 blocos² · /santuario borda (poeira)"
    ),
    MARA(
            2,
            "mara",
            "Mercado Offline",
            "Conheceu o Mercado da Mara em moeda física",
            "minecraft:emerald",
            "task",
            13, 21, 3.85,
            false,
            "Fale com a Mara (ou use /mercado)",
            "Clique na Mara (ou abra /mercado)",
            "100% Esmeraldas e Diamantes · Zero moeda virtual"
    ),
    BORIN(
            3,
            "borin",
            "Clãs & Cerco 24/7",
            "Descobriu Clãs, Enxada, Carga de Cerco e Troféus",
            "minecraft:tnt",
            "task",
            -20, 10, 3.85,
            false,
            "Fale com Borin (ou use /clan ou /cerco)",
            "Clique no Borin (ou use /clan · /cerco)",
            "PvP 24/7 · Até 12.800 blocos² · Carga de Cerco"
    ),
    NARA(
            4,
            "nara",
            "Nemeton+ & 4 Bosses",
            "Abriu o catálogo visual 3×3 sem modpack",
            "minecraft:trident",
            "task",
            18, -16, 3.85,
            false,
            "Fale com a Nara (ou use /mods itens)",
            "Clique na Nara (ou abra /mods itens)",
            "Receitas 3×3 visuais · Relíquias & 4 Grandes Bosses"
    ),
    CROWN(
            5,
            "coroa",
            "Coroa da Clareira",
            "Visitou o Monumento da disputa mensal",
            "minecraft:golden_helmet",
            "goal",
            -9, 26, 3.25,
            true,
            "Visite o Monumento Sul-Oeste (ou /coroa)",
            "Chegue perto do Monumento (ou use /coroa)",
            "Supply Drops diários · Clã #1 ganha Estátuas aqui!"
    ),
    SUPPORTER(
            6,
            "apoiador",
            "Explorador da Clareira",
            "Concluiu o tour e conheceu o Mural 0% P2W!",
            "minecraft:nether_star",
            "challenge",
            9, 26, 2.35,
            true,
            "Visite o Mural Sul-Leste (ou /apoiador)",
            "Chegue perto do Mural (ou use /apoiador)",
            "0% P2W · /fly seguro · cor da poeira · /hat · /craft"
    );

    private final int index;
    private final String key;
    private final String toastTitle;
    private final String toastDescription;
    private final String iconId;
    private final String frame;
    private final int dx;
    private final int dz;
    private final double calloutHeightOffset;
    private final boolean proximityTrigger;
    private final String bossBarGoal;
    private final String calloutAction;
    private final String calloutDetail;

    TutorialStep(int index, String key, String toastTitle, String toastDescription, String iconId, String frame,
                 int dx, int dz, double calloutHeightOffset, boolean proximityTrigger,
                 String bossBarGoal, String calloutAction, String calloutDetail) {
        this.index = index;
        this.key = key;
        this.toastTitle = toastTitle;
        this.toastDescription = toastDescription;
        this.iconId = iconId;
        this.frame = frame;
        this.dx = dx;
        this.dz = dz;
        this.calloutHeightOffset = calloutHeightOffset;
        this.proximityTrigger = proximityTrigger;
        this.bossBarGoal = bossBarGoal;
        this.calloutAction = calloutAction;
        this.calloutDetail = calloutDetail;
    }

    public int index() { return index; }
    public int displayNumber() { return index + 1; }
    public static int totalSteps() { return values().length; }
    public String key() { return key; }
    public String advancementPath() { return "tutorial/" + key; }
    public String toastTitle() { return toastTitle; }
    public String toastDescription() { return toastDescription; }
    public String iconId() { return iconId; }
    public String frame() { return frame; }
    public int dx() { return dx; }
    public int dz() { return dz; }
    public double calloutHeightOffset() { return calloutHeightOffset; }
    public boolean proximityTrigger() { return proximityTrigger; }
    public String bossBarGoal() { return bossBarGoal; }
    public String calloutAction() { return calloutAction; }
    public String calloutDetail() { return calloutDetail; }

    public Optional<TutorialStep> next() {
        TutorialStep[] all = values();
        return index + 1 < all.length ? Optional.of(all[index + 1]) : Optional.empty();
    }

    public static Optional<TutorialStep> byIndex(int idx) {
        TutorialStep[] all = values();
        return idx >= 0 && idx < all.length ? Optional.of(all[idx]) : Optional.empty();
    }

    public static Optional<TutorialStep> forNpcRole(String role) {
        if (role == null) return Optional.empty();
        return switch (role) {
            case "guide" -> Optional.of(EIRA);
            case "wilds" -> Optional.of(TARIN);
            case "trade" -> Optional.of(MARA);
            case "clans" -> Optional.of(BORIN);
            case "mods" -> Optional.of(NARA);
            default -> Optional.empty();
        };
    }

    public static Optional<TutorialStep> forCommand(String commandName) {
        if (commandName == null) return Optional.empty();
        return switch (commandName.toLowerCase(java.util.Locale.ROOT)) {
            case "kit", "guia", "menu", "painel" -> Optional.of(EIRA);
            case "santuario", "mochila", "backpack" -> Optional.of(TARIN);
            case "mercado", "ah", "loja", "troca", "comercio" -> Optional.of(MARA);
            case "clan", "cerco", "raid" -> Optional.of(BORIN);
            case "mods", "vanillaplus", "nemetonplus", "reliquias" -> Optional.of(NARA);
            case "coroa", "ranking", "temporada" -> Optional.of(CROWN);
            case "apoiador", "vip", "apoiar" -> Optional.of(SUPPORTER);
            default -> Optional.empty();
        };
    }

    public String rootParentKey() {
        if (index == 0) return "nemeton:tutorial/root";
        return "nemeton:" + values()[index - 1].advancementPath();
    }

    public String toAdvancementJson() {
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
                rootParentKey(),
                iconId,
                escape(toastTitle),
                frame.equals("challenge") ? "gold" : frame.equals("goal") ? "yellow" : "green",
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
                    "description": { "text": "Guia interativo da Clareira" },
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
