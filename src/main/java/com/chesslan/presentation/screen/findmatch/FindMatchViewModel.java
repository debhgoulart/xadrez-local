package com.chesslan.presentation.screen.findmatch;

import com.chesslan.application.usecase.JoinMatchUseCase;
import com.chesslan.application.usecase.PairedMatchContext;
import com.chesslan.application.usecase.ProfileUseCase;
import com.chesslan.domain.model.DiscoveredLobby;
import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.MatchConfig;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * MVVM ViewModel for discovering LAN lobbies and connecting manually via IP:Port (Radmin VPN compatible).
 */
public final class FindMatchViewModel {

    private final JoinMatchUseCase joinMatchUseCase;
    private final ProfileUseCase profileUseCase;
    private final Consumer<PairedMatchContext> onJoinedMatch;

    private final ObservableList<DiscoveredLobby> discoveredLobbies = FXCollections.observableArrayList();
    private final ObjectProperty<DiscoveredLobby> selectedLobby = new SimpleObjectProperty<>();
    private final StringProperty manualIp = new SimpleStringProperty("");
    private final StringProperty manualPort = new SimpleStringProperty(String.valueOf(MatchConfig.DEFAULT_TCP_PORT));
    private final BooleanProperty connecting = new SimpleBooleanProperty(false);
    private final StringProperty statusMessage = new SimpleStringProperty("");
    private final StringProperty errorMessage = new SimpleStringProperty("");

    public FindMatchViewModel(
            JoinMatchUseCase joinMatchUseCase,
            ProfileUseCase profileUseCase,
            Consumer<PairedMatchContext> onJoinedMatch
    ) {
        this.joinMatchUseCase = Objects.requireNonNull(joinMatchUseCase);
        this.profileUseCase = Objects.requireNonNull(profileUseCase);
        this.onJoinedMatch = Objects.requireNonNull(onJoinedMatch);
    }

    public void startDiscovery() {
        errorMessage.set("");
        statusMessage.set("Procurando partidas na rede local...");
        joinMatchUseCase.startDiscovery(lobbies -> Platform.runLater(() -> discoveredLobbies.setAll(lobbies)));
    }

    public void stopDiscovery() {
        joinMatchUseCase.stopDiscovery();
    }

    public void connectToSelectedLobby() {
        DiscoveredLobby lobby = selectedLobby.get();
        if (lobby == null) {
            errorMessage.set("Selecione uma partida da lista ou informe IP e porta manualmente.");
            return;
        }
        connectDirect(lobby.hostIp(), lobby.tcpPort());
    }

    public void connectManual() {
        String ip = manualIp.get();
        int port;
        try {
            port = Integer.parseInt(manualPort.get().trim());
        } catch (NumberFormatException e) {
            errorMessage.set("Porta inválida. Informe um número entre 1024 e 65535.");
            return;
        }
        connectDirect(ip, port);
    }

    private void connectDirect(String ip, int port) {
        errorMessage.set("");
        connecting.set(true);
        statusMessage.set("Conectando em " + ip + ":" + port + "...");
        joinMatchUseCase.joinMatch(
                ip,
                port,
                profileUseCase.loadProfile(),
                context -> Platform.runLater(() -> {
                    connecting.set(false);
                    statusMessage.set("Conectado!");
                    onJoinedMatch.accept(context);
                }),
                err -> Platform.runLater(() -> {
                    connecting.set(false);
                    statusMessage.set("");
                    errorMessage.set(err);
                })
        );
    }

    public static String describeLobby(DiscoveredLobby lobby) {
        String availableColor = switch (lobby.hostColorPreference()) {
            case WHITE -> "Você joga de Pretas";
            case BLACK -> "Você joga de Brancas";
            case RANDOM -> "Cor aleatória";
        };
        return "%s  •  Anfitrião: %s  •  %s  •  %s  •  %s:%d".formatted(
                lobby.matchName(),
                lobby.hostName(),
                lobby.timeControlLabel(),
                availableColor,
                lobby.hostIp(),
                lobby.tcpPort()
        );
    }

    public ObservableList<DiscoveredLobby> discoveredLobbies() { return discoveredLobbies; }
    public ObjectProperty<DiscoveredLobby> selectedLobbyProperty() { return selectedLobby; }
    public StringProperty manualIpProperty() { return manualIp; }
    public StringProperty manualPortProperty() { return manualPort; }
    public BooleanProperty connectingProperty() { return connecting; }
    public StringProperty statusMessageProperty() { return statusMessage; }
    public StringProperty errorMessageProperty() { return errorMessage; }
}
