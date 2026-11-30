package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.PieceColor;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ChessClockTest {

    @Test
    void clocksStayIdleUntilWhitesFirstMoveThenStartBlackClockWithoutWhiteIncrement() {
        AtomicLong nanos = new AtomicLong(1_000_000_000L);
        ChessClock clock = new ChessClock(TimeControl.blitz(3, 2), nanos::get);

        ChessClock.ClockSnapshot initial = clock.snapshot();
        assertTrue(initial.timed());
        assertNull(initial.runningColor());
        assertFalse(initial.whiteClockStarted());
        assertFalse(initial.blackClockStarted());
        assertEquals(180_000L, initial.whiteRemainingMs());
        assertEquals(180_000L, initial.blackRemainingMs());

        // Time passes before White plays 1.e4 -> neither clock counts down
        nanos.addAndGet(15_000_000_000L);
        assertNull(clock.advanceAndCheckTimeout());
        assertEquals(180_000L, clock.snapshot().whiteRemainingMs());
        assertEquals(180_000L, clock.snapshot().blackRemainingMs());

        // White plays 1.e4 -> Black's clock starts, White receives 0 increment
        assertNull(clock.onMoveCommitted(PieceColor.WHITE));
        ChessClock.ClockSnapshot afterPly1 = clock.snapshot();
        assertEquals(PieceColor.BLACK, afterPly1.runningColor());
        assertFalse(afterPly1.whiteClockStarted());
        assertTrue(afterPly1.blackClockStarted());
        assertEquals(180_000L, afterPly1.whiteRemainingMs());
        assertEquals(180_000L, afterPly1.blackRemainingMs());

        // Black thinks 4.5s then plays 1...e5 -> deducts 4500ms and adds 2000ms increment; White starts
        nanos.addAndGet(4_500_000_000L);
        assertNull(clock.onMoveCommitted(PieceColor.BLACK));
        ChessClock.ClockSnapshot afterPly2 = clock.snapshot();
        assertEquals(PieceColor.WHITE, afterPly2.runningColor());
        assertTrue(afterPly2.whiteClockStarted());
        assertTrue(afterPly2.blackClockStarted());
        assertEquals(180_000L, afterPly2.whiteRemainingMs());
        assertEquals(177_500L, afterPly2.blackRemainingMs());

        // White thinks 10s then plays 2.Nf3 -> deducts 10000ms and adds 2000ms increment
        nanos.addAndGet(10_000_000_000L);
        assertNull(clock.onMoveCommitted(PieceColor.WHITE));
        ChessClock.ClockSnapshot afterPly3 = clock.snapshot();
        assertEquals(PieceColor.BLACK, afterPly3.runningColor());
        assertEquals(172_000L, afterPly3.whiteRemainingMs());
    }

    @Test
    void detectsExactTimeoutAndDoesNotAddIncrementAfterZero() {
        AtomicLong nanos = new AtomicLong(0L);
        ChessClock clock = new ChessClock(TimeControl.bullet(1, 2), nanos::get);

        clock.onMoveCommitted(PieceColor.WHITE); // starts Black with 60_000 ms
        nanos.addAndGet(60_000_000_000L);

        PieceColor flagged = clock.advanceAndCheckTimeout();
        assertEquals(PieceColor.BLACK, flagged);
        ChessClock.ClockSnapshot snapshot = clock.snapshot();
        assertEquals(0L, snapshot.blackRemainingMs());
        assertNull(snapshot.runningColor());
    }

    @Test
    void lateMoveAfterZeroTimeoutReturnsFlaggedColorWithoutIncrement() {
        AtomicLong nanos = new AtomicLong(0L);
        ChessClock clock = new ChessClock(TimeControl.bullet(1, 5), nanos::get);

        clock.onMoveCommitted(PieceColor.WHITE);
        nanos.addAndGet(60_500_000_000L);

        PieceColor flagged = clock.onMoveCommitted(PieceColor.BLACK);
        assertEquals(PieceColor.BLACK, flagged);
        assertEquals(0L, clock.snapshot().blackRemainingMs());
        assertNull(clock.snapshot().runningColor());
    }

    @Test
    void applyAuthoritativeSyncResetsClientSnapshot() {
        AtomicLong nanos = new AtomicLong(0L);
        ChessClock clock = new ChessClock(TimeControl.blitz(5, 0), nanos::get);

        clock.applyAuthoritativeSync(245_000L, 290_000L, PieceColor.WHITE, true, true);
        ChessClock.ClockSnapshot snap = clock.snapshot();
        assertEquals(245_000L, snap.whiteRemainingMs());
        assertEquals(290_000L, snap.blackRemainingMs());
        assertEquals(PieceColor.WHITE, snap.runningColor());
        assertTrue(snap.whiteClockStarted());
        assertTrue(snap.blackClockStarted());
    }
}
