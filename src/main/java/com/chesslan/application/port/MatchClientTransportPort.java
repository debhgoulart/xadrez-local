package com.chesslan.application.port;

import com.chesslan.application.port.TransportSignals.*;

/**
 * Client-side TCP transport port.
 */
public interface MatchClientTransportPort {

    void connect(String hostIp, int port, ClientHello hello, ClientEventListener listener);

    void sendMoveRequest(MoveRequestPacket request);

    void sendDrawOffer(DrawOfferPacket offer);

    void sendDrawResponse(DrawResponsePacket response);

    void sendResign(ResignPacket resign);

    void disconnect();

    interface ClientEventListener {
        void onWelcome(WelcomePacket welcome);

        void onJoinRejected(JoinRejectedPacket rejected);

        void onMoveAccepted(MoveAcceptedPacket accepted);

        void onClockSync(ClockSyncPacket clockSync);

        void onMoveRejected(MoveRejectedPacket rejected);

        void onDrawOffer(DrawOfferPacket offer);

        void onDrawResponse(DrawResponsePacket response);

        void onGameEnded(GameEndedPacket ended);

        void onConnectionFailed(String message);

        void onDisconnected(String reason);
    }
}
