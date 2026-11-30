package com.chesslan.app;

import com.chesslan.application.port.AppPathsPort;
import com.chesslan.application.port.DiscoveryPort;
import com.chesslan.application.port.MatchClientTransportPort;
import com.chesslan.application.port.MatchHostTransportPort;
import com.chesslan.application.port.MatchRepository;
import com.chesslan.application.port.NetworkInterfacePort;
import com.chesslan.application.port.ProfileRepository;
import com.chesslan.application.usecase.ActiveMatchUseCase;
import com.chesslan.application.usecase.HistoryUseCase;
import com.chesslan.application.usecase.HostMatchUseCase;
import com.chesslan.application.usecase.JoinMatchUseCase;
import com.chesslan.application.usecase.ProfileUseCase;
import com.chesslan.domain.rules.ChessEnginePort;
import com.chesslan.infrastructure.chess.ChessLibEngineAdapter;
import com.chesslan.infrastructure.network.discovery.NetworkInterfaceResolver;
import com.chesslan.infrastructure.network.discovery.UdpDiscoveryService;
import com.chesslan.infrastructure.network.tcp.TcpClientConnection;
import com.chesslan.infrastructure.network.tcp.TcpHostServer;
import com.chesslan.infrastructure.persistence.SqliteConnectionFactory;
import com.chesslan.infrastructure.persistence.SqliteMatchRepository;
import com.chesslan.infrastructure.persistence.SqliteProfileRepository;
import com.chesslan.infrastructure.persistence.SqliteSchemaMigrator;
import com.chesslan.infrastructure.platform.OsAppPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Manual dependency injection composition root for ChessLAN.
 */
public final class AppContext {

    private static final Logger log = LoggerFactory.getLogger(AppContext.class);

    private final AppPathsPort appPaths;
    private final SqliteConnectionFactory connectionFactory;
    private final ChessEnginePort chessEngine;
    private final ProfileRepository profileRepository;
    private final MatchRepository matchRepository;
    private final NetworkInterfacePort networkInterfacePort;
    private final DiscoveryPort discoveryPort;
    private final MatchHostTransportPort hostTransport;
    private final MatchClientTransportPort clientTransport;

    private final ProfileUseCase profileUseCase;
    private final HostMatchUseCase hostMatchUseCase;
    private final JoinMatchUseCase joinMatchUseCase;
    private final HistoryUseCase historyUseCase;
    private final ActiveMatchUseCase activeMatchUseCase;

    private final List<Runnable> shutdownHooks = new CopyOnWriteArrayList<>();

    public AppContext() {
        OsAppPaths paths = new OsAppPaths();
        paths.ensureDirectoriesExist();
        this.appPaths = paths;

        this.connectionFactory = new SqliteConnectionFactory(paths);
        new SqliteSchemaMigrator(connectionFactory).migrate();

        this.chessEngine = new ChessLibEngineAdapter();
        this.profileRepository = new SqliteProfileRepository(connectionFactory);
        this.matchRepository = new SqliteMatchRepository(connectionFactory);
        this.networkInterfacePort = new NetworkInterfaceResolver();
        this.discoveryPort = new UdpDiscoveryService(networkInterfacePort);
        this.hostTransport = new TcpHostServer();
        this.clientTransport = new TcpClientConnection();

        this.profileUseCase = new ProfileUseCase(profileRepository);
        this.hostMatchUseCase = new HostMatchUseCase(hostTransport, discoveryPort, networkInterfacePort, chessEngine);
        this.joinMatchUseCase = new JoinMatchUseCase(clientTransport, discoveryPort);
        this.historyUseCase = new HistoryUseCase(matchRepository);
        this.activeMatchUseCase = new ActiveMatchUseCase(
                chessEngine, hostMatchUseCase, hostTransport, joinMatchUseCase, clientTransport, historyUseCase
        );

        registerShutdownHook(activeMatchUseCase::closeSession);
        registerShutdownHook(hostMatchUseCase::cancelLobby);
        registerShutdownHook(joinMatchUseCase::disconnect);

        log.info("ChessLAN initialized. Data dir: {}", appPaths.dataDirectory());
    }

    public void registerShutdownHook(Runnable hook) {
        shutdownHooks.add(hook);
    }

    public void shutdown() {
        for (Runnable hook : shutdownHooks) {
            try {
                hook.run();
            } catch (Exception e) {
                log.warn("Error running shutdown hook", e);
            }
        }
    }

    public AppPathsPort appPaths() { return appPaths; }
    public ProfileUseCase profileUseCase() { return profileUseCase; }
    public HostMatchUseCase hostMatchUseCase() { return hostMatchUseCase; }
    public JoinMatchUseCase joinMatchUseCase() { return joinMatchUseCase; }
    public HistoryUseCase historyUseCase() { return historyUseCase; }
    public ActiveMatchUseCase activeMatchUseCase() { return activeMatchUseCase; }
}
