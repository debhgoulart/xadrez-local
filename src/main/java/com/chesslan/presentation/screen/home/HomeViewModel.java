package com.chesslan.presentation.screen.home;

import com.chesslan.application.usecase.ProfileUseCase;
import com.chesslan.domain.model.PlayerProfile;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.Objects;

/**
 * MVVM ViewModel for the Home & First-Run Onboarding screen.
 */
public final class HomeViewModel {

    private final ProfileUseCase profileUseCase;

    private final BooleanProperty onboardingRequired = new SimpleBooleanProperty();
    private final StringProperty playerName = new SimpleStringProperty("");
    private final StringProperty onboardingInput = new SimpleStringProperty("");
    private final StringProperty validationError = new SimpleStringProperty("");

    public HomeViewModel(ProfileUseCase profileUseCase) {
        this.profileUseCase = Objects.requireNonNull(profileUseCase, "profileUseCase must not be null");
        refresh();
    }

    public void refresh() {
        boolean firstRun = profileUseCase.isFirstRunOnboardingRequired();
        onboardingRequired.set(firstRun);
        validationError.set("");
        if (!firstRun) {
            PlayerProfile profile = profileUseCase.loadProfile();
            playerName.set(profile.displayName());
        } else {
            playerName.set("");
        }
    }

    public boolean submitOnboarding() {
        try {
            PlayerProfile saved = profileUseCase.completeOnboarding(onboardingInput.get());
            playerName.set(saved.displayName());
            onboardingRequired.set(false);
            validationError.set("");
            return true;
        } catch (IllegalArgumentException e) {
            validationError.set(e.getMessage());
            return false;
        }
    }

    public BooleanProperty onboardingRequiredProperty() {
        return onboardingRequired;
    }

    public StringProperty playerNameProperty() {
        return playerName;
    }

    public StringProperty onboardingInputProperty() {
        return onboardingInput;
    }

    public StringProperty validationErrorProperty() {
        return validationError;
    }
}
