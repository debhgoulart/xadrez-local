package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.PieceColor;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Deterministic monotonic chess clock state managed authoritatively by the host.
 *
 * <p>Per FIDE / ChessLAN rules, both clocks remain idle at the start of the game.
 * White's 1st move starts Black's clock (White receives no increment on ply 1).
 * Black's 1st move consumes Black's elapsed time, adds increment, and starts White's clock.
 * From ply 3 onward, each committed move consumes the mover's elapsed time, adds increment,
 * and activates the opponent's clock.
 */
public final class ChessClock {

    private final TimeControl timeControl;
    private final LongSupplier nanoTimeSource;

    private long whiteRemainingMs;
    private long blackRemainingMs;
    private boolean whiteClockStarted;
    private boolean blackClockStarted;
    private PieceColor runningColor;
    private long lastTickNanos;
    private boolean stopped;

    public ChessClock(TimeControl timeControl) {
        this(timeControl, System::nanoTime);
    }

    public ChessClock(TimeControl timeControl, LongSupplier nanoTimeSource) {
        this.timeControl = Objects.requireNonNull(timeControl, "timeControl");
        this.nanoTimeSource = Objects.requireNonNull(nanoTimeSource, "nanoTimeSource");
        long initialMs = timeControl.isTimed() ? timeControl.initialTimeMillis() : 0L;
        this.whiteRemainingMs = initialMs;
        this.blackRemainingMs = initialMs;
        this.whiteClockStarted = false;
        this.blackClockStarted = false;
        this.runningColor = null;
        this.lastTickNanos = nanoTimeSource.getAsLong();
        this.stopped = !timeControl.isTimed();
    }

    public TimeControl timeControl() {
        return timeControl;
    }

    public boolean isTimed() {
        return timeControl.isTimed();
    }

    /**
     * Advances the currently running clock using monotonic time and returns the color
     * that flagged, or {@code null} if neither clock has reached zero.
     */
    public PieceColor advanceAndCheckTimeout() {
        if (!timeControl.isTimed() || stopped || runningColor == null) {
            return null;
        }
        long now = nanoTimeSource.getAsLong();
        settleElapsed(now);
        if (remainingMs(runningColor) <= 0L) {
            PieceColor flagged = runningColor;
            runningColor = null;
            stopped = true;
            return flagged;
        }
        return null;
    }

    /**
     * Updates clock state when a legal move is committed by {@code mover}.
     *
     * @return {@code mover} if the mover's clock had already hit zero before the move could
     *         receive increment, or {@code null} when the move succeeded within time.
     */
    public PieceColor onMoveCommitted(PieceColor mover) {
        Objects.requireNonNull(mover, "mover");
        if (!timeControl.isTimed() || stopped) {
            return null;
        }

        long now = nanoTimeSource.getAsLong();
        if (runningColor == mover) {
            settleElapsed(now);
            if (remainingMs(mover) <= 0L) {
                runningColor = null;
                stopped = true;
                return mover;
            }
            if (isClockStarted(mover)) {
                addRemainingMs(mover, timeControl.incrementMillis());
            }
        }

        PieceColor next = mover.opposite();
        markClockStarted(next);
        runningColor = next;
        lastTickNanos = now;
        return null;
    }

    /**
     * Stops both clocks permanently when the match concludes, settling any running elapsed time.
     */
    public void stop() {
        if (!timeControl.isTimed() || stopped) {
            runningColor = null;
            stopped = true;
            return;
        }
        if (runningColor != null) {
            settleElapsed(nanoTimeSource.getAsLong());
        }
        runningColor = null;
        stopped = true;
    }

    /**
     * Applies an authoritative snapshot sent by the host (client synchronization path).
     */
    public void applyAuthoritativeSync(
            long whiteRemainingMs,
            long blackRemainingMs,
            PieceColor runningColor,
            boolean whiteClockStarted,
            boolean blackClockStarted
    ) {
        if (!timeControl.isTimed()) {
            this.whiteRemainingMs = 0L;
            this.blackRemainingMs = 0L;
            this.whiteClockStarted = false;
            this.blackClockStarted = false;
            this.runningColor = null;
            this.stopped = true;
            return;
        }
        this.whiteRemainingMs = Math.max(0L, whiteRemainingMs);
        this.blackRemainingMs = Math.max(0L, blackRemainingMs);
        this.whiteClockStarted = whiteClockStarted;
        this.blackClockStarted = blackClockStarted;
        this.runningColor = runningColor;
        this.lastTickNanos = nanoTimeSource.getAsLong();
        this.stopped = (this.whiteRemainingMs == 0L || this.blackRemainingMs == 0L) && runningColor == null;
    }

    public ClockSnapshot snapshot() {
        return new ClockSnapshot(
                timeControl.isTimed(),
                whiteRemainingMs,
                blackRemainingMs,
                runningColor,
                whiteClockStarted,
                blackClockStarted
        );
    }

    private void settleElapsed(long now) {
        if (runningColor == null) {
            lastTickNanos = now;
            return;
        }
        long elapsedNanos = Math.max(0L, now - lastTickNanos);
        long elapsedMs = elapsedNanos / 1_000_000L;
        if (elapsedMs > 0L) {
            long updated = Math.max(0L, remainingMs(runningColor) - elapsedMs);
            setRemainingMs(runningColor, updated);
            lastTickNanos += elapsedMs * 1_000_000L;
        }
    }

    private long remainingMs(PieceColor color) {
        return color == PieceColor.WHITE ? whiteRemainingMs : blackRemainingMs;
    }

    private void setRemainingMs(PieceColor color, long valueMs) {
        if (color == PieceColor.WHITE) {
            whiteRemainingMs = valueMs;
        } else {
            blackRemainingMs = valueMs;
        }
    }

    private void addRemainingMs(PieceColor color, long deltaMs) {
        if (deltaMs <= 0L) {
            return;
        }
        setRemainingMs(color, remainingMs(color) + deltaMs);
    }

    private boolean isClockStarted(PieceColor color) {
        return color == PieceColor.WHITE ? whiteClockStarted : blackClockStarted;
    }

    private void markClockStarted(PieceColor color) {
        if (color == PieceColor.WHITE) {
            whiteClockStarted = true;
        } else {
            blackClockStarted = true;
        }
    }

    /**
     * Immutable view of current clock balances and running side.
     */
    public record ClockSnapshot(
            boolean timed,
            long whiteRemainingMs,
            long blackRemainingMs,
            PieceColor runningColor,
            boolean whiteClockStarted,
            boolean blackClockStarted
    ) {
        public static ClockSnapshot noClock() {
            return new ClockSnapshot(false, 0L, 0L, null, false, false);
        }

        public long remainingFor(PieceColor color) {
            Objects.requireNonNull(color, "color");
            return color == PieceColor.WHITE ? whiteRemainingMs : blackRemainingMs;
        }
    }
}
