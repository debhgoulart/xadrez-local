package com.chesslan.application.port;

import com.chesslan.application.port.TransportSignals.*;

/**
 * Host-side TCP transport port.
 */
public interface MatchHostTransportPort {

    int startServer(int preferredPort, HostEventListener listener);

    void sendWelcome(WelcomePacket packet);

    void sendMoveAccepted(MoveAcceptedPacket packet);

    void sendClockSync(ClockSyncPacket packet);

    void sendMoveRejected(MoveRejectedPacket packet);

    void sendDrawOffer(DrawOfferPacket packet);

    void sendDrawResponse(DrawResponsePacket packet);

    void sendGameEnded(GameEndedPacket packet);

    void stop();

    interface HostEventListener {
        /**
         * Called when a client sends HELLO. Returns WelcomePacket to accept, or JoinRejectedPacket to refuse.
         */
        Object onClientHello(ClientHello hello);

        void onMoveRequest(MoveRequestPacket request);

        void onDrawOffer(DrawOfferPacket offer);

        void onDrawResponse(DrawResponsePacket response);

        void onResign(ResignPacket resign);

        void onClientDisconnected(String reason);
    }
}
