package dev.nemeton.domain;

import org.bukkit.World;

import java.util.Locale;
import java.util.regex.Pattern;

public final class CheckpointRules {
    public static final int MIN_NAME_LENGTH = 1;
    public static final int MAX_NAME_LENGTH = 20;
    public static final int MAX_GUI_TITLE_LENGTH = 26;
    public static final int DEFAULT_MAX_CHECKPOINTS = 5;
    public static final String DEFAULT_CHECKPOINT_NAME = "casa";
    public static final double MOVE_CANCEL_DISTANCE = 0.5;
    public static final double MOVE_CANCEL_DISTANCE_SQUARED = MOVE_CANCEL_DISTANCE * MOVE_CANCEL_DISTANCE;

    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,20}$");

    private CheckpointRules() {}

    public static String validateAndNormalizeName(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Informe um nome válido para o checkpoint (1–20 caracteres: letras, números, _ ou -).");
        }
        String trimmed = raw.trim();
        if (trimmed.length() < MIN_NAME_LENGTH || trimmed.length() > MAX_NAME_LENGTH || !VALID_NAME.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Nome inválido. Use de 1 a 20 caracteres (apenas letras, números, _ ou -).");
        }
        return trimmed;
    }

    public static String normalizeKey(String raw) {
        return validateAndNormalizeName(raw).toLowerCase(Locale.ROOT);
    }

    public static boolean canSaveCheckpoint(int currentCount, boolean alreadyExists, int maxCheckpoints) {
        if (maxCheckpoints <= 0) return false;
        return alreadyExists || currentCount < maxCheckpoints;
    }

    public static void ensureCanSaveCheckpoint(int currentCount, boolean alreadyExists, int maxCheckpoints) {
        if (!canSaveCheckpoint(currentCount, alreadyExists, maxCheckpoints)) {
            throw new IllegalArgumentException("Limite de " + maxCheckpoints + " checkpoints atingido (igual para todos). Remova um com /ponto remover <nome> ou sobrescreva um existente.");
        }
    }

    public static boolean isAllowedEnvironment(World.Environment environment) {
        return environment == World.Environment.NORMAL
                || environment == World.Environment.NETHER
                || environment == World.Environment.THE_END;
    }

    public static String dimensionLabel(World.Environment environment) {
        if (environment == null) return "Mundo";
        return switch (environment) {
            case NORMAL -> "Overworld";
            case NETHER -> "Nether";
            case THE_END -> "The End";
            default -> "Desconhecida";
        };
    }

    public static boolean canMarkCheckpoint(boolean inCombat, boolean inActiveSiegeOrRaid,
                                            boolean allowedDimension, boolean hasTerritoryAccess) {
        return !inCombat && !inActiveSiegeOrRaid && allowedDimension && hasTerritoryAccess;
    }

    public static boolean canTeleportToCheckpoint(boolean inCombat, boolean inActiveSiegeOrRaid,
                                                  boolean destinationInSiegeOrRaid, boolean allowedDimension,
                                                  boolean hasDestinationAccess, boolean safeDestination) {
        return !inCombat && !inActiveSiegeOrRaid && !destinationInSiegeOrRaid
                && allowedDimension && hasDestinationAccess && safeDestination;
    }

    public static boolean canUseTpa(boolean senderInCombat, boolean senderInSiegeOrRaid,
                                    boolean targetInCombat, boolean targetInSiegeOrRaid,
                                    boolean destinationAllowedDimension, boolean moverHasDestinationAccess,
                                    boolean safeDestination) {
        return !senderInCombat && !senderInSiegeOrRaid
                && !targetInCombat && !targetInSiegeOrRaid
                && destinationAllowedDimension && moverHasDestinationAccess && safeDestination;
    }
}
