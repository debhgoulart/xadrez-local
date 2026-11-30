package com.chesslan.application.usecase;

import com.chesslan.application.port.ProfileRepository;
import com.chesslan.domain.model.DomainEnums.ThemeMode;
import com.chesslan.domain.model.PlayerProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileUseCaseTest {

    @Mock
    private ProfileRepository profileRepository;

    private ProfileUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ProfileUseCase(profileRepository);
    }

    @Test
    void loadsExistingOrDefaultProfile() {
        PlayerProfile profile = new PlayerProfile(UUID.randomUUID(), "Jogador", ThemeMode.DARK, true, null, Instant.now());
        when(profileRepository.loadOrCreateDefault()).thenReturn(profile);

        PlayerProfile loaded = useCase.loadProfile();
        assertEquals("Jogador", loaded.displayName());
        verify(profileRepository).loadOrCreateDefault();
    }

    @Test
    void rejectsBlankOrOverlongDisplayName() {
        assertThrows(IllegalArgumentException.class, () -> useCase.updateDisplayName("   "));
        assertThrows(IllegalArgumentException.class, () -> useCase.updateDisplayName(null));
        assertThrows(IllegalArgumentException.class, () -> useCase.updateDisplayName("a".repeat(33)));
        verify(profileRepository, never()).save(any());
    }

    @Test
    void trimsAndSavesValidDisplayName() {
        PlayerProfile existing = new PlayerProfile(UUID.randomUUID(), "Antigo", ThemeMode.DARK, true, null, Instant.now());
        when(profileRepository.loadOrCreateDefault()).thenReturn(existing);

        PlayerProfile updated = useCase.updateDisplayName("  Maria Clara  ");
        assertEquals("Maria Clara", updated.displayName());
        assertEquals(existing.playerId(), updated.playerId());
        verify(profileRepository).save(updated);
    }
}
