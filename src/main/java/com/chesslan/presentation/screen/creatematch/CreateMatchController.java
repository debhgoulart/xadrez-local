package com.chesslan.presentation.screen.creatematch;

import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.DomainEnums.TimeControlCategory;
import com.chesslan.domain.model.NetworkAdapterInfo;
import com.chesslan.domain.model.TimeControl;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Objects;

/**
 * JavaFX controller for CreateMatchView.fxml.
 */
public final class CreateMatchController {

    private final CreateMatchViewModel viewModel;
    private final Runnable onBackHome;

    @FXML private VBox configCard;
    @FXML private VBox waitingCard;
    @FXML private TextField matchNameField;
    @FXML private TextField hostNameField;
    @FXML private ToggleGroup colorGroup;
    @FXML private ToggleButton whiteToggle;
    @FXML private ToggleButton randomToggle;
    @FXML private ToggleButton blackToggle;
    @FXML private FlowPane categoryFlow;
    @FXML private FlowPane presetsFlow;
    @FXML private HBox customTimeBox;
    @FXML private TextField customMinutesField;
    @FXML private TextField customIncrementField;
    @FXML private Label timeControlLabel;
    @FXML private ComboBox<NetworkAdapterInfo> adapterCombo;
    @FXML private TextField portField;
    @FXML private CheckBox discoverableCheck;
    @FXML private Label errorLabel;

    @FXML private Label lobbyTitleLabel;
    @FXML private Label lobbyTimeControlLabel;
    @FXML private Label lobbyMetaLabel;
    @FXML private Label endpointLabel;
    @FXML private Label primaryLanIpLabel;
    @FXML private Label statusBadgeLabel;
    @FXML private Label copyFeedbackLabel;

    private final ToggleGroup categoryGroup = new ToggleGroup();
    private final ToggleGroup presetGroup = new ToggleGroup();

    public CreateMatchController(CreateMatchViewModel viewModel, Runnable onBackHome) {
        this.viewModel = Objects.requireNonNull(viewModel);
        this.onBackHome = Objects.requireNonNull(onBackHome);
    }

    @FXML
    public void initialize() {
        matchNameField.textProperty().bindBidirectional(viewModel.matchNameProperty());
        hostNameField.textProperty().bindBidirectional(viewModel.hostNameProperty());
        timeControlLabel.textProperty().bind(viewModel.timeControlLabelProperty());
        customMinutesField.textProperty().bindBidirectional(viewModel.customMinutesTextProperty());
        customIncrementField.textProperty().bindBidirectional(viewModel.customIncrementTextProperty());
        portField.textProperty().bindBidirectional(viewModel.portTextProperty());
        discoverableCheck.selectedProperty().bindBidirectional(viewModel.discoverableOnLanProperty());

        errorLabel.textProperty().bind(viewModel.errorMessageProperty());
        errorLabel.visibleProperty().bind(viewModel.errorMessageProperty().isNotEmpty());
        errorLabel.managedProperty().bind(errorLabel.visibleProperty());

        initTimeControlControls();

        adapterCombo.setItems(viewModel.availableAdapters());
        adapterCombo.valueProperty().bindBidirectional(viewModel.selectedAdapterProperty());
        adapterCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(NetworkAdapterInfo adapter) {
                return adapter == null ? "" : adapter.formattedLabel();
            }

            @Override
            public NetworkAdapterInfo fromString(String s) {
                return null;
            }
        });

        randomToggle.setSelected(true);
        colorGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT == whiteToggle) {
                viewModel.colorPreferenceProperty().set(ColorPreference.WHITE);
            } else if (newT == blackToggle) {
                viewModel.colorPreferenceProperty().set(ColorPreference.BLACK);
            } else {
                viewModel.colorPreferenceProperty().set(ColorPreference.RANDOM);
            }
        });

        configCard.visibleProperty().bind(viewModel.waitingForPlayerProperty().not());
        configCard.managedProperty().bind(configCard.visibleProperty());
        waitingCard.visibleProperty().bind(viewModel.waitingForPlayerProperty());
        waitingCard.managedProperty().bind(waitingCard.visibleProperty());

        lobbyTitleLabel.textProperty().bind(viewModel.lobbySummaryTitleProperty());
        lobbyTimeControlLabel.textProperty().bind(viewModel.lobbyTimeControlBadgeProperty());
        lobbyMetaLabel.textProperty().bind(viewModel.lobbyHostAndColorProperty());
        endpointLabel.textProperty().bind(viewModel.advertisedEndpointProperty());
        primaryLanIpLabel.textProperty().bind(viewModel.primaryLanIpDisplayProperty());
        statusBadgeLabel.textProperty().bind(viewModel.lobbyStatusTextProperty());
        copyFeedbackLabel.setVisible(false);
    }

    private void initTimeControlControls() {
        categoryFlow.getChildren().clear();
        for (TimeControlCategory category : TimeControlCategory.values()) {
            ToggleButton btn = new ToggleButton(TimeControl.categoryDisplayName(category));
            btn.setToggleGroup(categoryGroup);
            btn.setUserData(category);
            btn.getStyleClass().add("time-category-btn");
            if (category == viewModel.selectedCategoryProperty().get()) {
                btn.setSelected(true);
            }
            categoryFlow.getChildren().add(btn);
        }

        categoryGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null) {
                if (oldToggle != null) {
                    oldToggle.setSelected(true);
                }
                return;
            }
            TimeControlCategory chosen = (TimeControlCategory) newToggle.getUserData();
            viewModel.selectedCategoryProperty().set(chosen);
            refreshPresetAndCustomSections(chosen);
        });

        presetGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null) {
                if (oldToggle != null && presetsFlow.isVisible()) {
                    oldToggle.setSelected(true);
                }
                return;
            }
            TimeControl preset = (TimeControl) newToggle.getUserData();
            viewModel.selectedPresetProperty().set(preset);
        });

        refreshPresetAndCustomSections(viewModel.selectedCategoryProperty().get());
    }

    private void refreshPresetAndCustomSections(TimeControlCategory category) {
        presetsFlow.getChildren().clear();
        List<TimeControl> presets = viewModel.presetsForSelectedCategory();
        boolean showPresets = !presets.isEmpty();
        presetsFlow.setVisible(showPresets);
        presetsFlow.setManaged(showPresets);

        if (showPresets) {
            TimeControl activePreset = viewModel.selectedPresetProperty().get();
            for (TimeControl preset : presets) {
                String shortName = (preset.initialTimeSeconds() / 60) + "+" + preset.incrementSeconds();
                ToggleButton btn = new ToggleButton(shortName);
                btn.setToggleGroup(presetGroup);
                btn.setUserData(preset);
                btn.getStyleClass().add("time-preset-btn");
                if (preset.equals(activePreset)) {
                    btn.setSelected(true);
                }
                presetsFlow.getChildren().add(btn);
            }
        }

        boolean showCustom = category == TimeControlCategory.CUSTOM;
        customTimeBox.setVisible(showCustom);
        customTimeBox.setManaged(showCustom);
    }

    @FXML
    private void handleRefreshAdapters() {
        viewModel.refreshAdapters();
    }

    @FXML
    private void handleCreateAndHost() {
        viewModel.startHosting();
    }

    @FXML
    private void handleCopyEndpoint() {
        ClipboardContent content = new ClipboardContent();
        content.putString(viewModel.advertisedEndpointProperty().get());
        Clipboard.getSystemClipboard().setContent(content);
        copyFeedbackLabel.setVisible(true);
    }

    @FXML
    private void handleCancelLobby() {
        viewModel.cancelHosting();
        copyFeedbackLabel.setVisible(false);
    }

    @FXML
    private void handleBackHome() {
        viewModel.cancelHosting();
        onBackHome.run();
    }
}
