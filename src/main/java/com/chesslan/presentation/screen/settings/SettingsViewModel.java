package com.chesslan.presentation.screen.settings;

import com.chesslan.application.usecase.HostMatchUseCase;
import com.chesslan.application.usecase.ProfileUseCase;
import com.chesslan.domain.model.DomainEnums.ThemeMode;
import com.chesslan.domain.model.NetworkAdapterInfo;
import com.chesslan.domain.model.PlayerProfile;
import com.chesslan.presentation.theme.ThemeManager;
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

/**
 * MVVM ViewModel for profile, Light/Dark theme, coordinates, and preferred network interface settings.
 */
public final class SettingsViewModel {

    private final ProfileUseCase profileUseCase;
    private final HostMatchUseCase hostMatchUseCase;
    private final ThemeManager themeManager;

    private final StringProperty displayName = new SimpleStringProperty();
    private final ObjectProperty<ThemeMode> themeMode = new SimpleObjectProperty<>(ThemeMode.DARK);
    private final BooleanProperty showCoordinates = new SimpleBooleanProperty(true);
    private final ObservableList<NetworkAdapterInfo> adapters = FXCollections.observableArrayList();
    private final ObjectProperty<NetworkAdapterInfo> preferredAdapter = new SimpleObjectProperty<>();
    private final StringProperty feedbackMessage = new SimpleStringProperty("");
    private final StringProperty errorMessage = new SimpleStringProperty("");

    public SettingsViewModel(
            ProfileUseCase profileUseCase,
            HostMatchUseCase hostMatchUseCase,
            ThemeManager themeManager
    ) {
        this.profileUseCase = Objects.requireNonNull(profileUseCase);
        this.hostMatchUseCase = Objects.requireNonNull(hostMatchUseCase);
        this.themeManager = Objects.requireNonNull(themeManager);
        load();
    }

    public void load() {
        PlayerProfile profile = profileUseCase.loadProfile();
        displayName.set(profile.displayName());
        themeMode.set(profile.themeMode());
        showCoordinates.set(profile.showCoordinates());

        List<NetworkAdapterInfo> available = hostMatchUseCase.listAvailableAdapters();
        adapters.setAll(available);
        if (profile.preferredNetworkInterface() != null) {
            available.stream()
                    .filter(a -> profile.preferredNetworkInterface().equals(a.interfaceName()))
                    .findFirst()
                    .ifPresent(preferredAdapter::set);
        }
    }

    public void previewTheme(ThemeMode mode) {
        themeMode.set(mode);
        themeManager.applyTheme(mode);
    }

    public boolean save() {
        errorMessage.set("");
        feedbackMessage.set("");
        try {
            String ifaceName = preferredAdapter.get() != null ? preferredAdapter.get().interfaceName() : null;
            PlayerProfile saved = profileUseCase.updateSettings(
                    displayName.get(),
                    themeMode.get(),
                    showCoordinates.get(),
                    ifaceName
            );
            themeManager.applyTheme(saved.themeMode());
            feedbackMessage.set("Configurações salvas com sucesso!");
            return true;
        } catch (IllegalArgumentException e) {
            errorMessage.set(e.getMessage());
            return false;
        }
    }

    public StringProperty displayNameProperty() { return displayName; }
    public ObjectProperty<ThemeMode> themeModeProperty() { return themeMode; }
    public BooleanProperty showCoordinatesProperty() { return showCoordinates; }
    public ObservableList<NetworkAdapterInfo> adapters() { return adapters; }
    public ObjectProperty<NetworkAdapterInfo> preferredAdapterProperty() { return preferredAdapter; }
    public StringProperty feedbackMessageProperty() { return feedbackMessage; }
    public StringProperty errorMessageProperty() { return errorMessage; }
}
