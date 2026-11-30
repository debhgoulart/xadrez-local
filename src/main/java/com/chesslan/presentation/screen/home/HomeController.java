package com.chesslan.presentation.screen.home;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.Objects;

/**
 * JavaFX controller for HomeView.fxml.
 */
public final class HomeController {

    private final HomeViewModel viewModel;
    private final Runnable onCreateMatch;
    private final Runnable onFindMatch;
    private final Runnable onHistory;
    private final Runnable onSettings;
    private final Runnable onExit;

    @FXML private VBox onboardingCard;
    @FXML private VBox menuCard;
    @FXML private TextField onboardingNameField;
    @FXML private Label onboardingErrorLabel;
    @FXML private Label playerBadgeLabel;
    @FXML private Button createMatchButton;

    public HomeController(
            HomeViewModel viewModel,
            Runnable onCreateMatch,
            Runnable onFindMatch,
            Runnable onHistory,
            Runnable onSettings,
            Runnable onExit
    ) {
        this.viewModel = Objects.requireNonNull(viewModel);
        this.onCreateMatch = Objects.requireNonNull(onCreateMatch);
        this.onFindMatch = Objects.requireNonNull(onFindMatch);
        this.onHistory = Objects.requireNonNull(onHistory);
        this.onSettings = Objects.requireNonNull(onSettings);
        this.onExit = Objects.requireNonNull(onExit);
    }

    @FXML
    public void initialize() {
        onboardingNameField.textProperty().bindBidirectional(viewModel.onboardingInputProperty());
        onboardingErrorLabel.textProperty().bind(viewModel.validationErrorProperty());
        onboardingErrorLabel.visibleProperty().bind(viewModel.validationErrorProperty().isNotEmpty());
        onboardingErrorLabel.managedProperty().bind(onboardingErrorLabel.visibleProperty());

        playerBadgeLabel.textProperty().bind(viewModel.playerNameProperty());

        onboardingCard.visibleProperty().bind(viewModel.onboardingRequiredProperty());
        onboardingCard.managedProperty().bind(onboardingCard.visibleProperty());

        menuCard.visibleProperty().bind(viewModel.onboardingRequiredProperty().not());
        menuCard.managedProperty().bind(menuCard.visibleProperty());
    }

    @FXML
    private void handleSaveOnboarding() {
        viewModel.submitOnboarding();
    }

    @FXML
    private void handleCreateMatch() {
        onCreateMatch.run();
    }

    @FXML
    private void handleFindMatch() {
        onFindMatch.run();
    }

    @FXML
    private void handleHistory() {
        onHistory.run();
    }

    @FXML
    private void handleSettings() {
        onSettings.run();
    }

    @FXML
    private void handleExit() {
        onExit.run();
    }
}
