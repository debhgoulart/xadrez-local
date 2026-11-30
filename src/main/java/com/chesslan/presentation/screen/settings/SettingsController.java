package com.chesslan.presentation.screen.settings;

import com.chesslan.domain.model.DomainEnums.ThemeMode;
import com.chesslan.domain.model.NetworkAdapterInfo;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

import java.util.Objects;

/**
 * JavaFX controller for SettingsView.fxml.
 */
public final class SettingsController {

    private final SettingsViewModel viewModel;
    private final Runnable onBackHome;

    @FXML private TextField displayNameField;
    @FXML private ToggleGroup themeGroup;
    @FXML private ToggleButton darkToggle;
    @FXML private ToggleButton lightToggle;
    @FXML private CheckBox coordinatesCheck;
    @FXML private ComboBox<NetworkAdapterInfo> adapterCombo;
    @FXML private Label feedbackLabel;
    @FXML private Label errorLabel;

    public SettingsController(SettingsViewModel viewModel, Runnable onBackHome) {
        this.viewModel = Objects.requireNonNull(viewModel);
        this.onBackHome = Objects.requireNonNull(onBackHome);
    }

    @FXML
    public void initialize() {
        displayNameField.textProperty().bindBidirectional(viewModel.displayNameProperty());
        coordinatesCheck.selectedProperty().bindBidirectional(viewModel.showCoordinatesProperty());

        if (viewModel.themeModeProperty().get() == ThemeMode.LIGHT) {
            lightToggle.setSelected(true);
        } else {
            darkToggle.setSelected(true);
        }
        themeGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT == lightToggle) {
                viewModel.previewTheme(ThemeMode.LIGHT);
            } else if (newT == darkToggle) {
                viewModel.previewTheme(ThemeMode.DARK);
            }
        });

        adapterCombo.setItems(viewModel.adapters());
        adapterCombo.valueProperty().bindBidirectional(viewModel.preferredAdapterProperty());
        adapterCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(NetworkAdapterInfo adapter) {
                return adapter == null ? "Automático (padrão do sistema)" : adapter.formattedLabel();
            }

            @Override
            public NetworkAdapterInfo fromString(String s) {
                return null;
            }
        });

        feedbackLabel.textProperty().bind(viewModel.feedbackMessageProperty());
        feedbackLabel.visibleProperty().bind(viewModel.feedbackMessageProperty().isNotEmpty());
        feedbackLabel.managedProperty().bind(feedbackLabel.visibleProperty());

        errorLabel.textProperty().bind(viewModel.errorMessageProperty());
        errorLabel.visibleProperty().bind(viewModel.errorMessageProperty().isNotEmpty());
        errorLabel.managedProperty().bind(errorLabel.visibleProperty());
    }

    @FXML
    private void handleSave() {
        viewModel.save();
    }

    @FXML
    private void handleBackHome() {
        onBackHome.run();
    }
}
