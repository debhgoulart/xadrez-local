package com.chesslan.application.port;

import com.chesslan.domain.model.PlayerProfile;

import java.util.Optional;

/**
 * Persistence boundary for the local player profile and preferences.
 */
public interface ProfileRepository {
    Optional<PlayerProfile> findExisting();

    PlayerProfile loadOrCreateDefault();

    void save(PlayerProfile profile);
}
