package com.chesslan.application.usecase;

import com.chesslan.application.port.ProfileRepository;
import com.chesslan.domain.model.DomainEnums.ThemeMode;
import com.chesslan.domain.model.PlayerProfile;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Manages local player profile onboarding, updates, and theme/board preferences.
 */
public final class ProfileUseCase {

    private final ProfileRepository profileRepository;

    public ProfileUseCase(ProfileRepository profileRepository) {
        this.profileRepository = Objects.requireNonNull(profileRepository, "profileRepository must not be null");
    }

    public boolean isFirstRunOnboardingRequired() {
        return profileRepository.findExisting().isEmpty();
    }

    public PlayerProfile loadProfile() {
        return profileRepository.loadOrCreateDefault();
    }

    public PlayerProfile completeOnboarding(String displayName) {
        String validName = PlayerProfile.validateAndNormalizeDisplayName(displayName);
        PlayerProfile existing = profileRepository.findExisting()
                .map(p -> p.withDisplayName(validName))
                .orElseGet(() -> new PlayerProfile(
                        UUID.randomUUID(),
                        validName,
                        ThemeMode.DARK,
                        true,
                        null,
                        Instant.now()
                ));
        profileRepository.save(existing);
        return existing;
    }

    public PlayerProfile updateDisplayName(String newDisplayName) {
        String validName = PlayerProfile.validateAndNormalizeDisplayName(newDisplayName);
        PlayerProfile current = profileRepository.loadOrCreateDefault();
        PlayerProfile updated = current.withDisplayName(validName);
        profileRepository.save(updated);
        return updated;
    }

    public PlayerProfile updateSettings(
            String newDisplayName,
            ThemeMode themeMode,
            boolean showCoordinates,
            String preferredNetworkInterface
    ) {
        String validName = PlayerProfile.validateAndNormalizeDisplayName(newDisplayName);
        PlayerProfile current = profileRepository.loadOrCreateDefault();
        PlayerProfile updated = current
                .withDisplayName(validName)
                .withPreferences(themeMode, showCoordinates, preferredNetworkInterface);
        profileRepository.save(updated);
        return updated;
    }
}
