package com.chesslan.presentation.screen.findmatch;

import com.chesslan.domain.model.DiscoveredLobby;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.util.Objects;

/**
 * JavaFX controller for FindMatchView.fxml.
 */
public final class FindMatchController {

    private final FindMatchViewModel viewModel;
    private final Runnable onBackHome;

    @FXML private ListView<DiscoveredLobby> lobbyListView;
    @FXML private Button joinSelectedButton;
    @FXML private TextField manualIpField;
    @FXML private TextField manualPortField;
    @FXML private Button connectManualButton;
    @FXML private Label statusLabel;
    @FXML private Label errorLabel;

    public FindMatchController(FindMatchViewModel viewModel, Runnable onBackHome) {
        this.viewModel = Objects.requireNonNull(viewModel);
        this.onBackHome = Objects.requireNonNull(onBackHome);
    }

    @FXML
    public void initialize() {
        lobbyListView.setItems(viewModel.discoveredLobbies());
        lobbyListView.setPlaceholder(new Label("Nenhuma partida encontrada via UDP ainda.\nUse a conexão manual ao lado para Radmin VPN / VPNs semelhantes."));
        lobbyListView.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(DiscoveredLobby item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : FindMatchViewModel.describeLobby(item));
            }
        });
        viewModel.selectedLobbyProperty().bind(lobbyListView.getSelectionModel().selectedItemProperty());
        lobbyListView.setOnMouseClicked(evt -> {
            if (evt.getClickCount() == 2 && viewModel.selectedLobbyProperty().get() != null) {
                viewModel.connectToSelectedLobby();
            }
        });

        manualIpField.textProperty().bindBidirectional(viewModel.manualIpProperty());
        manualPortField.textProperty().bindBidirectional(viewModel.manualPortProperty());

        joinSelectedButton.disableProperty().bind(
                viewModel.connectingProperty().or(viewModel.selectedLobbyProperty().isNull())
        );
        connectManualButton.disableProperty().bind(viewModel.connectingProperty());

        statusLabel.textProperty().bind(viewModel.statusMessageProperty());
        errorLabel.textProperty().bind(viewModel.errorMessageProperty());
        errorLabel.visibleProperty().bind(viewModel.errorMessageProperty().isNotEmpty());
        errorLabel.managedProperty().bind(errorLabel.visibleProperty());

        viewModel.startDiscovery();
    }

    @FXML
    private void handleJoinSelected() {
        viewModel.connectToSelectedLobby();
    }

    @FXML
    private void handleManualConnect() {
        viewModel.connectManual();
    }

    @FXML
    private void handleBackHome() {
        viewModel.stopDiscovery();
        onBackHome.run();
    }
}
