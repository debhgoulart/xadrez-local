package com.chesslan.application.usecase;

import com.chesslan.application.port.DiscoveryPort;
import com.chesslan.application.port.MatchHostTransportPort;
import com.chesslan.application.port.NetworkInterfacePort;
import com.chesslan.domain.model.DomainEnums.AdapterKind;
import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.DomainEnums.LobbyStatus;
import com.chesslan.domain.model.MatchConfig;
import com.chesslan.domain.model.MatchLobby;
import com.chesslan.domain.model.NetworkAdapterInfo;
import com.chesslan.domain.model.TimeControl;
import com.chesslan.domain.rules.ChessEnginePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HostMatchUseCaseTest {

    @Mock private MatchHostTransportPort hostTransport;
    @Mock private DiscoveryPort discoveryPort;
    @Mock private NetworkInterfacePort networkInterfacePort;
    @Mock private ChessEnginePort chessEngine;

    private HostMatchUseCase useCase;
    private NetworkAdapterInfo vpnAdapter;

    @BeforeEach
    void setUp() {
        useCase = new HostMatchUseCase(hostTransport, discoveryPort, networkInterfacePort, chessEngine);
        vpnAdapter = new NetworkAdapterInfo("radmin0", "Radmin VPN", "26.10.20.30", "26.255.255.255", AdapterKind.VIRTUAL_VPN);
    }

    @Test
    void validatesMatchNameAndPortBounds() {
        assertThrows(IllegalArgumentException.class,
                () -> new MatchConfig("   ", "Carlos", ColorPreference.WHITE, TimeControl.noClock(), true, vpnAdapter, 44555));
        assertThrows(IllegalArgumentException.class,
                () -> new MatchConfig("Sala", "Carlos", ColorPreference.WHITE, TimeControl.noClock(), true, vpnAdapter, 80));
    }

    @Test
    void startsTcpServerAndDiscoveryAndCancelsCleanly() {
        when(networkInterfacePort.listActiveIpv4Adapters()).thenReturn(List.of(
                new NetworkAdapterInfo("wlan0", "Wi-Fi", "192.168.1.50", "192.168.1.255", AdapterKind.PHYSICAL_LAN),
                vpnAdapter
        ));
        when(hostTransport.startServer(eq(44555), any())).thenReturn(44555);

        TimeControl blitz = TimeControl.blitz(3, 2);
        MatchConfig config = new MatchConfig("Amistoso VPN", "Carlos", ColorPreference.RANDOM, blitz, true, vpnAdapter, 44555);
        MatchLobby lobby = useCase.createLobby(UUID.randomUUID(), config, ignored -> {});

        assertEquals(LobbyStatus.WAITING_FOR_PLAYER, lobby.status());
        assertEquals(blitz, lobby.timeControl());
        assertEquals("Blitz 3+2", lobby.timeControlLabel());
        assertEquals("26.10.20.30", lobby.advertisedIp());
        assertEquals("192.168.1.50", lobby.primaryLanIp());
        assertEquals(44555, lobby.tcpPort());
        verify(discoveryPort).startAdvertising(argThat(adv -> blitz.equals(adv.timeControl())));

        useCase.cancelLobby();
        verify(discoveryPort, atLeastOnce()).stopAdvertising();
        verify(hostTransport, atLeastOnce()).stop();
    }
}
