package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.ColorPreference;

import java.util.Objects;

/**
 * Configuration requested by the host when creating a match lobby.
 */
public record MatchConfig(
        String matchName,
        String hostDisplayName,
        ColorPreference colorPreference,
        String timeControlLabel,
        boolean discoverableOnLan,
        NetworkAdapterInfo selectedAdapter,
        int preferredTcpPort
) {
    public static final int MAX_MATCH_NAME_LENGTH = 48;
    public static final int DEFAULT_TCP_PORT = 44555;
    public static final String MVP_TIME_CONTROL_LABEL = "Sem relógio";

    public MatchConfig {
        matchName = validateMatchName(matchName);
        hostDisplayName = PlayerProfile.validateAndNormalizeDisplayName(hostDisplayName);
        colorPreference = colorPreference != null ? colorPreference : ColorPreference.RANDOM;
        timeControlLabel = (timeControlLabel == null || timeControlLabel.isBlank())
                ? MVP_TIME_CONTROL_LABEL
                : timeControlLabel.trim();
        Objects.requireNonNull(selectedAdapter, "selectedAdapter must not be null");
        if (preferredTcpPort < 1024 || preferredTcpPort > 65535) {
            throw new IllegalArgumentException("A porta TCP deve estar entre 1024 e 65535.");
        }
    }

    public static String validateMatchName(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("O nome da partida não pode ser vazio.");
        }
        String cleaned = raw.replaceAll("[\\p{Cntrl}]", "").trim();
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("O nome da partida não pode ser vazio.");
        }
        if (cleaned.length() > MAX_MATCH_NAME_LENGTH) {
            throw new IllegalArgumentException("O nome da partida deve ter no máximo " + MAX_MATCH_NAME_LENGTH + " caracteres.");
        }
        return cleaned;
    }
}
