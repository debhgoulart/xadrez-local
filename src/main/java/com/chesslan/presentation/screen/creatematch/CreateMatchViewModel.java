package com.chesslan.presentation.screen.creatematch;

import com.chesslan.application.usecase.HostMatchUseCase;
import com.chesslan.application.usecase.PairedMatchContext;
import com.chesslan.application.usecase.ProfileUseCase;
import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.DomainEnums.TimeControlCategory;
import com.chesslan.domain.model.MatchConfig;
import com.chesslan.domain.model.MatchLobby;
import com.chesslan.domain.model.NetworkAdapterInfo;
import com.chesslan.domain.model.PlayerProfile;
import com.chesslan.domain.model.TimeControl;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * MVVM ViewModel for creating and hosting a match lobby.
 */
public final class CreateMatchViewModel {

    private final HostMatchUseCase hostMatchUseCase;
    private final ProfileUseCase profileUseCase;
    private final Consumer<PairedMatchContext> onMatchStarted;

    private final StringProperty matchName = new SimpleStringProperty();
    private final StringProperty hostName = new SimpleStringProperty();
    private final ObjectProperty<ColorPreference> colorPreference = new SimpleObjectProperty<>(ColorPreference.RANDOM);
    private final ObjectProperty<TimeControlCategory> selectedCategory = new SimpleObjectProperty<>(TimeControlCategory.NO_CLOCK);
    private final ObjectProperty<TimeControl> selectedPreset = new SimpleObjectProperty<>(TimeControl.noClock());
    private final StringProperty customMinutesText = new SimpleStringProperty("10");
    private final StringProperty customIncrementText = new SimpleStringProperty("5");
    private final StringProperty timeControlLabel = new SimpleStringProperty(TimeControl.NO_CLOCK_LABEL);
    private final BooleanProperty discoverableOnLan = new SimpleBooleanProperty(true);
    private final ObservableList<NetworkAdapterInfo> availableAdapters = FXCollections.observableArrayList();
    private final ObjectProperty<NetworkAdapterInfo> selectedAdapter = new SimpleObjectProperty<>();
    private final StringProperty portText = new SimpleStringProperty(String.valueOf(MatchConfig.DEFAULT_TCP_PORT));
    private final StringProperty errorMessage = new SimpleStringProperty("");

    private final BooleanProperty waitingForPlayer = new SimpleBooleanProperty(false);
    private final StringProperty lobbySummaryTitle = new SimpleStringProperty("");
    private final StringProperty lobbyTimeControlBadge = new SimpleStringProperty(TimeControl.NO_CLOCK_LABEL);
    private final StringProperty lobbyHostAndColor = new SimpleStringProperty("");
    private final StringProperty advertisedEndpoint = new SimpleStringProperty("");
    private final StringProperty primaryLanIpDisplay = new SimpleStringProperty("");
    private final StringProperty lobbyStatusText = new SimpleStringProperty("");

    private PlayerProfile currentProfile;

    public CreateMatchViewModel(
            HostMatchUseCase hostMatchUseCase,
            ProfileUseCase profileUseCase,
            Consumer<PairedMatchContext> onMatchStarted
    ) {
        this.hostMatchUseCase = Objects.requireNonNull(hostMatchUseCase);
        this.profileUseCase = Objects.requireNonNull(profileUseCase);
        this.onMatchStarted = Objects.requireNonNull(onMatchStarted);

        selectedCategory.addListener((obs, oldCat, newCat) -> onCategoryChanged(newCat));
        selectedPreset.addListener((obs, oldP, newP) -> refreshTimeControlPreview());
        customMinutesText.addListener((obs, o, n) -> refreshTimeControlPreview());
        customIncrementText.addListener((obs, o, n) -> refreshTimeControlPreview());

        loadInitialData();
    }

    public void loadInitialData() {
        this.currentProfile = profileUseCase.loadProfile();
        hostName.set(currentProfile.displayName());
        matchName.set("Partida de " + currentProfile.displayName());
        refreshAdapters();
        refreshTimeControlPreview();
    }

    public void refreshAdapters() {
        List<NetworkAdapterInfo> adapters = hostMatchUseCase.listAvailableAdapters();
        availableAdapters.setAll(adapters);
        if (adapters.isEmpty()) {
            selectedAdapter.set(null);
            return;
        }
        String preferred = currentProfile != null ? currentProfile.preferredNetworkInterface() : null;
        NetworkAdapterInfo chosen = adapters.stream()
                .filter(a -> preferred != null && preferred.equals(a.interfaceName()))
                .findFirst()
                .orElse(adapters.getFirst());
        selectedAdapter.set(chosen);
    }

    public List<TimeControl> presetsForSelectedCategory() {
        TimeControlCategory cat = selectedCategory.get();
        if (cat == null || cat == TimeControlCategory.NO_CLOCK || cat == TimeControlCategory.CUSTOM) {
            return List.of();
        }
        return TimeControl.presetsFor(cat);
    }

    private void onCategoryChanged(TimeControlCategory newCategory) {
        if (newCategory == null || newCategory == TimeControlCategory.NO_CLOCK) {
            selectedPreset.set(TimeControl.noClock());
        } else if (newCategory == TimeControlCategory.CUSTOM) {
            selectedPreset.set(null);
        } else {
            List<TimeControl> presets = TimeControl.presetsFor(newCategory);
            if (!presets.isEmpty()) {
                selectedPreset.set(presets.getFirst());
            }
        }
        refreshTimeControlPreview();
    }

    private void refreshTimeControlPreview() {
        try {
            TimeControl tc = buildSelectedTimeControl();
            timeControlLabel.set(tc.label());
        } catch (IllegalArgumentException e) {
            timeControlLabel.set("Personalizado inválido (1–180 min, 0–60 s)");
        }
    }

    public TimeControl buildSelectedTimeControl() {
        TimeControlCategory category = selectedCategory.get();
        if (category == null || category == TimeControlCategory.NO_CLOCK) {
            return TimeControl.noClock();
        }
        if (category == TimeControlCategory.CUSTOM) {
            int minutes;
            int increment;
            try {
                minutes = Integer.parseInt(safeTrim(customMinutesText.get()));
                increment = Integer.parseInt(safeTrim(customIncrementText.get()));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Tempo personalizado deve conter números inteiros (1–180 min, 0–60 s).");
            }
            if (minutes < 1 || minutes > 180) {
                throw new IllegalArgumentException("Os minutos iniciais devem estar entre 1 e 180.");
            }
            if (increment < 0 || increment > 60) {
                throw new IllegalArgumentException("O incremento deve estar entre 0 e 60 segundos.");
            }
            return TimeControl.custom(minutes, increment);
        }
        TimeControl preset = selectedPreset.get();
        if (preset == null || preset.category() != category) {
            List<TimeControl> presets = TimeControl.presetsFor(category);
            return presets.isEmpty() ? TimeControl.noClock() : presets.getFirst();
        }
        return preset;
    }

    public void startHosting() {
        errorMessage.set("");
        NetworkAdapterInfo adapter = selectedAdapter.get();
        if (adapter == null) {
            errorMessage.set("Selecione uma interface de rede.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(safeTrim(portText.get()));
        } catch (NumberFormatException e) {
            errorMessage.set("Informe uma porta TCP válida entre 1024 e 65535.");
            return;
        }

        try {
            TimeControl timeControl = buildSelectedTimeControl();
            PlayerProfile updated = profileUseCase.updateDisplayName(hostName.get());
            this.currentProfile = updated;
            MatchConfig config = new MatchConfig(
                    matchName.get(),
                    updated.displayName(),
                    colorPreference.get(),
                    timeControl,
                    discoverableOnLan.get(),
                    adapter,
                    port
            );

            MatchLobby lobby = hostMatchUseCase.createLobby(updated.playerId(), config, pairedContext ->
                    Platform.runLater(() -> {
                        waitingForPlayer.set(false);
                        lobbyStatusText.set("Em andamento");
                        onMatchStarted.accept(pairedContext);
                    }));

            waitingForPlayer.set(true);
            lobbySummaryTitle.set(lobby.matchName());
            lobbyTimeControlBadge.set(lobby.timeControlLabel());
            lobbyHostAndColor.set("Anfitrião: " + lobby.hostDisplayName() + "  •  Cor: " + formatColor(lobby.colorPreference()));
            advertisedEndpoint.set(lobby.advertisedIp() + ":" + lobby.tcpPort());
            primaryLanIpDisplay.set(lobby.primaryLanIp() != null && !lobby.primaryLanIp().equals(lobby.advertisedIp())
                    ? "IP local LAN detectado: " + lobby.primaryLanIp() + ":" + lobby.tcpPort()
                    : "IP local: " + lobby.advertisedIp());
            lobbyStatusText.set("Aguardando jogador...");
        } catch (Exception e) {
            errorMessage.set(e.getMessage());
        }
    }

    public void cancelHosting() {
        hostMatchUseCase.cancelLobby();
        waitingForPlayer.set(false);
        lobbyStatusText.set("");
    }

    private static String safeTrim(String text) {
        return text == null ? "" : text.trim();
    }

    private static String formatColor(ColorPreference pref) {
        return switch (pref) {
            case WHITE -> "Brancas";
            case BLACK -> "Pretas";
            case RANDOM -> "Aleatória";
        };
    }

    public StringProperty matchNameProperty() { return matchName; }
    public StringProperty hostNameProperty() { return hostName; }
    public ObjectProperty<ColorPreference> colorPreferenceProperty() { return colorPreference; }
    public ObjectProperty<TimeControlCategory> selectedCategoryProperty() { return selectedCategory; }
    public ObjectProperty<TimeControl> selectedPresetProperty() { return selectedPreset; }
    public StringProperty customMinutesTextProperty() { return customMinutesText; }
    public StringProperty customIncrementTextProperty() { return customIncrementText; }
    public StringProperty timeControlLabelProperty() { return timeControlLabel; }
    public BooleanProperty discoverableOnLanProperty() { return discoverableOnLan; }
    public ObservableList<NetworkAdapterInfo> availableAdapters() { return availableAdapters; }
    public ObjectProperty<NetworkAdapterInfo> selectedAdapterProperty() { return selectedAdapter; }
    public StringProperty portTextProperty() { return portText; }
    public StringProperty errorMessageProperty() { return errorMessage; }
    public BooleanProperty waitingForPlayerProperty() { return waitingForPlayer; }
    public StringProperty lobbySummaryTitleProperty() { return lobbySummaryTitle; }
    public StringProperty lobbyTimeControlBadgeProperty() { return lobbyTimeControlBadge; }
    public StringProperty lobbyHostAndColorProperty() { return lobbyHostAndColor; }
    public StringProperty advertisedEndpointProperty() { return advertisedEndpoint; }
    public StringProperty primaryLanIpDisplayProperty() { return primaryLanIpDisplay; }
    public StringProperty lobbyStatusTextProperty() { return lobbyStatusText; }
}
