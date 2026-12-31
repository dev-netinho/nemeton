package dev.nemeton.domain;

import java.util.Locale;
import java.util.regex.Pattern;

public final class ClanRules {
    public static final int MAX_GUI_TITLE_LENGTH = 26;
    private static final Pattern NAME_PATTERN = Pattern.compile("[\\p{L}0-9 _-]{3,32}");
    private static final Pattern TAG_PATTERN = Pattern.compile("[A-Za-z0-9]{2,8}");

    private ClanRules() {}

    public static String validateName(String rawName) {
        if (rawName == null) {
            throw new IllegalArgumentException("Nome do clã inválido (3 a 32 caracteres).");
        }
        String clean = rawName.trim().replaceAll("\\s+", " ");
        if (!NAME_PATTERN.matcher(clean).matches()) {
            throw new IllegalArgumentException("Nome inválido. Use de 3 a 32 caracteres (letras, números, espaços, _ ou -).");
        }
        return clean;
    }

    public static String validateTag(String rawTag) {
        if (rawTag == null) {
            throw new IllegalArgumentException("Tag do clã inválida (2 a 8 letras ou números).");
        }
        String clean = rawTag.trim().toUpperCase(Locale.ROOT);
        if (!TAG_PATTERN.matcher(clean).matches()) {
            throw new IllegalArgumentException("Tag inválida. Use de 2 a 8 letras ou números sem espaços.");
        }
        return clean;
    }

    public static void ensureCanDissolve(boolean hasOpenSiege, boolean hasActiveRaid, int placedTrophies) {
        if (hasOpenSiege) {
            throw new IllegalArgumentException("Não é possível dissolver o clã durante um Cerco em preparo ou ativo.");
        }
        if (hasActiveRaid) {
            throw new IllegalArgumentException("Não é possível dissolver o clã durante uma Raid ativa ou agendada.");
        }
        if (placedTrophies > 0) {
            throw new IllegalArgumentException("Recolha todos os Troféus colocados no território antes de dissolver o clã.");
        }
    }

    public static void ensureCanRequestAlliance(boolean areEnemies) {
        if (areEnemies) {
            throw new IllegalArgumentException("Não é possível formar aliança enquanto houver rivalidade ativa. Encerre a rivalidade primeiro.");
        }
    }

    public static void ensureCanDeclareEnemy(boolean sameClan, boolean alreadyEnemies, boolean hasActiveAlliance) {
        if (sameClan) {
            throw new IllegalArgumentException("Um clã não pode declarar rivalidade contra si mesmo.");
        }
        if (alreadyEnemies) {
            throw new IllegalArgumentException("Esses clãs já são inimigos/rivais.");
        }
        if (hasActiveAlliance) {
            throw new IllegalArgumentException("Rompa a aliança ativa antes de declarar rivalidade.");
        }
    }
}
