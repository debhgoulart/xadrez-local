package com.chesslan.presentation.screen.creatematch;

import com.chesslan.application.usecase.HostMatchUseCase;
import com.chesslan.application.usecase.PairedMatchContext;
import com.chesslan.application.usecase.ProfileUseCase;
import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.MatchConfig;
import com.chesslan.domain.model.MatchLobby;
import com.chesslan.domain.model.NetworkAdapterInfo;
import com.chesslan.domain.model.PlayerProfile;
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
    private final StringProperty timeControlLabel = new SimpleStringProperty(MatchConfig.MVP_TIME_CONTROL_LABEL);
    private final BooleanProperty discoverableOnLan = new SimpleBooleanProperty(true);
    private final ObservableList<NetworkAdapterInfo> availableAdapters = FXCollections.observableArrayList();
    private final ObjectProperty<NetworkAdapterInfo> selectedAdapter = new SimpleObjectProperty<>();
    private final StringProperty portText = new SimpleStringProperty(String.valueOf(MatchConfig.DEFAULT_TCP_PORT));
    private final StringProperty errorMessage = new SimpleStringProperty("");

    private final BooleanProperty waitingForPlayer = new SimpleBooleanProperty(false);
    private final StringProperty lobbySummaryTitle = new SimpleStringProperty("");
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
        loadInitialData();
    }

    public void loadInitialData() {
        this.currentProfile = profileUseCase.loadProfile();
        hostName.set(currentProfile.displayName());
        matchName.set("Partida de " + currentProfile.displayName());
        refreshAdapters();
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

    public void startHosting() {
        errorMessage.set("");
        NetworkAdapterInfo adapter = selectedAdapter.get();
        if (adapter == null) {
            errorMessage.set("Selecione uma interface de rede.");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(portText.get().trim());
        } catch (NumberFormatException e) {
            errorMessage.set("Informe uma porta TCP válida entre 1024 e 65535.");
            return;
        }

        try {
            PlayerProfile updated = profileUseCase.updateDisplayName(hostName.get());
            this.currentProfile = updated;
            MatchConfig config = new MatchConfig(
                    matchName.get(),
                    updated.displayName(),
                    colorPreference.get(),
                    MatchConfig.MVP_TIME_CONTROL_LABEL,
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
            lobbySummaryTitle.set(lobby.matchName() + "  (" + lobby.timeControlLabel() + ")");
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
    public StringProperty timeControlLabelProperty() { return timeControlLabel; }
    public BooleanProperty discoverableOnLanProperty() { return discoverableOnLan; }
    public ObservableList<NetworkAdapterInfo> availableAdapters() { return availableAdapters; }
    public ObjectProperty<NetworkAdapterInfo> selectedAdapterProperty() { return selectedAdapter; }
    public StringProperty portTextProperty() { return portText; }
    public StringProperty errorMessageProperty() { return errorMessage; }
    public BooleanProperty waitingForPlayerProperty() { return waitingForPlayer; }
    public StringProperty lobbySummaryTitleProperty() { return lobbySummaryTitle; }
    public StringProperty lobbyHostAndColorProperty() { return lobbyHostAndColor; }
    public StringProperty advertisedEndpointProperty() { return advertisedEndpoint; }
    public StringProperty primaryLanIpDisplayProperty() { return primaryLanIpDisplay; }
    public StringProperty lobbyStatusTextProperty() { return lobbyStatusText; }
}
