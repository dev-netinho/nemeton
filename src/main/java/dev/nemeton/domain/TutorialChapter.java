package dev.nemeton.domain;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public enum TutorialChapter {
    INTRO(
            0,
            "intro",
            "O Despertar da Clareira",
            "Voo panorâmico pela Árvore Ancestral e Portões",
            "OAK_SAPLING",
            "minecraft:oak_sapling",
            0x4ADE80,
            10,
            "Assistir Voo (15s)",
            "Voltar à Clareira (/nemeton)",
            "nemeton",
            List.of(
                    "Voo cinematográfico de 15s pela Clareira.",
                    "Sem prender no Hub: Shift cancela na hora.",
                    "Re-assista sempre que estiver na Clareira."
            ),
            JourneyMilestone.INTRO_WATCHED
    ),
    SANCTUARY(
            1,
            "santuario",
            "Santuário & Enxada",
            "Base pessoal 100% impenetrável bloco a bloco",
            "NETHERITE_HOE",
            "minecraft:netherite_hoe",
            0x22C55E,
            11,
            "Ver Diorama 3D (6s)",
            "Usar /santuario",
            "santuario ajuda",
            List.of(
                    "Mão vazia + /santuario marcar -> Enxada.",
                    "Até 1.024 blocos² sem entrada, PvP ou TNT.",
                    "Veja as bordas em poeira com /santuario borda."
            ),
            JourneyMilestone.FIRST_SANCTUARY
    ),
    MARKET(
            2,
            "mercado",
            "Mercado Físico da Mara",
            "Compra e venda offline 100% em Esmeraldas/Diamantes",
            "EMERALD",
            "minecraft:emerald",
            0xF5B349,
            12,
            "Ver Diorama 3D (6s)",
            "Abrir /mercado",
            "mercado",
            List.of(
                    "Zero moeda virtual: só Esmeraldas e Diamantes.",
                    "Venda offline e colete com /mercado coletar.",
                    "Prefere presencial? Use /troca <jogador>."
            ),
            JourneyMilestone.FIRST_CURRENCY
    ),
    CLANS_SIEGE(
            3,
            "cerco",
            "Clãs, Cerco 24/7 & Troféus",
            "Guerra real com Carga de Cerco e canhões TNT",
            "TNT",
            "minecraft:tnt",
            0xEF4444,
            14,
            "Ver Diorama 3D (9s)",
            "Ver regras (/cerco ajuda)",
            "cerco ajuda",
            List.of(
                    "PvP 24/7 até 12.800 blocos² + DM urgente Discord.",
                    "3m preparo -> 30m explosões (Obsidiana = 5 TNTs).",
                    "Saque baús, Cofre e roube Troféus de Boss!"
            ),
            JourneyMilestone.WAR_AND_CROWN
    ),
    BOSSES_PLUS(
            4,
            "bosses",
            "Nemeton+ & 4 Grandes Bosses",
            "Relíquias Vanilla+, Rituais e grade 3×3 sem modpack",
            "TRIDENT",
            "minecraft:trident",
            0xC084FC,
            15,
            "Ver 4 Relíquias 3D (7s)",
            "Abrir receitas 3×3 (/mods itens)",
            "mods itens",
            List.of(
                    "Wither, Dragão, Elder Guardian e Warden.",
                    "Minere Essências e forje Relíquias autorais.",
                    "Rituais re-invocam Elder Guardian e Warden."
            ),
            JourneyMilestone.FIRST_ESSENCE
    ),
    CROWN_SUPPORTER(
            5,
            "coroa",
            "Coroa & Apoiador 0% P2W",
            "Disputa mensal de Clãs e cosméticos seguros",
            "NETHER_STAR",
            "minecraft:nether_star",
            0xFACC15,
            16,
            "Preview 3D Poeira (6s)",
            "Abrir /apoiador e /coroa",
            "apoiador",
            List.of(
                    "Coroa mensal: Clã #1 ganha Estátuas na Clareira.",
                    "Apoiador 0% P2W: /fly seguro, /hat, /craft e cor.",
                    "Supply Drops diários disputáveis no mundo."
            ),
            JourneyMilestone.MASTER_OF_CLEARING
    );

    public static final String GUI_TITLE = "✦ Jornada do Nemeton";
    public static final int GUI_SIZE = 27;
    public static final int PROGRESS_SLOT = 13;
    public static final int MUTE_SLOT = 20;
    public static final int CLOSE_SLOT = 22;
    public static final int RESET_SLOT = 24;

    private final int index;
    private final String key;
    private final String title;
    private final String subtitle;
    private final String materialName;
    private final String iconId;
    private final int accentHex;
    private final int guiSlot;
    private final String demoLabel;
    private final String actionLabel;
    private final String actionCommand;
    private final List<String> loreLines;
    private final JourneyMilestone linkedMilestone;

    TutorialChapter(int index, String key, String title, String subtitle, String materialName, String iconId,
                    int accentHex, int guiSlot, String demoLabel, String actionLabel, String actionCommand,
                    List<String> loreLines, JourneyMilestone linkedMilestone) {
        this.index = index;
        this.key = key;
        this.title = title;
        this.subtitle = subtitle;
        this.materialName = materialName;
        this.iconId = iconId;
        this.accentHex = accentHex;
        this.guiSlot = guiSlot;
        this.demoLabel = demoLabel;
        this.actionLabel = actionLabel;
        this.actionCommand = actionCommand;
        this.loreLines = List.copyOf(loreLines);
        this.linkedMilestone = linkedMilestone;
    }

    public int index() { return index; }
    public String key() { return key; }
    public String title() { return title; }
    public String subtitle() { return subtitle; }
    public String materialName() { return materialName; }
    public String iconId() { return iconId; }
    public int accentHex() { return accentHex; }
    public int guiSlot() { return guiSlot; }
    public String demoLabel() { return demoLabel; }
    public String actionLabel() { return actionLabel; }
    public String actionCommand() { return actionCommand; }
    public List<String> loreLines() { return loreLines; }
    public JourneyMilestone linkedMilestone() { return linkedMilestone; }

    public static Optional<TutorialChapter> byKey(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        for (TutorialChapter chapter : values()) {
            if (chapter.key.equals(norm) || chapter.name().toLowerCase(Locale.ROOT).equals(norm)) {
                return Optional.of(chapter);
            }
        }
        return switch (norm) {
            case "clans", "clan", "guerra", "trofeus" -> Optional.of(CLANS_SIEGE);
            case "mods", "reliquias", "nemetonplus" -> Optional.of(BOSSES_PLUS);
            case "apoiador", "vip", "ranking" -> Optional.of(CROWN_SUPPORTER);
            case "voo", "cinematica", "clareira" -> Optional.of(INTRO);
            default -> Optional.empty();
        };
    }

    public static Optional<TutorialChapter> byGuiSlot(int slot) {
        for (TutorialChapter chapter : values()) {
            if (chapter.guiSlot == slot) return Optional.of(chapter);
        }
        return Optional.empty();
    }
}
