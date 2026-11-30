package com.chesslan.infrastructure.network.protocol;

/**
 * Version 2 protocol message types for TCP gameplay and UDP discovery.
 */
public enum MessageType {
    HELLO,
    WELCOME,
    JOIN_REJECTED,
    MOVE_REQUEST,
    MOVE_ACCEPTED,
    MOVE_REJECTED,
    CLOCK_SYNC,
    DRAW_OFFER,
    DRAW_RESPONSE,
    RESIGN,
    GAME_ENDED,
    PING,
    PONG,
    ERROR,
    LOBBY_BEACON
}
