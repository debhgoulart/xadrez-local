package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.TimeControlCategory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TimeControlTest {

    @Test
    void noClockHasZeroInitialAndIncrementAndDashPgnValue() {
        TimeControl noClock = TimeControl.noClock();

        assertEquals(TimeControlCategory.NO_CLOCK, noClock.category());
        assertEquals(0, noClock.initialTimeSeconds());
        assertEquals(0, noClock.incrementSeconds());
        assertEquals("Sem relógio", noClock.label());
        assertFalse(noClock.isTimed());
        assertEquals("-", noClock.toPgnTagValue());
    }

    @Test
    void presetsCoverBulletBlitzRapidAndClassical() {
        List<TimeControl> all = TimeControl.presets();
        assertTrue(all.contains(TimeControl.noClock()));
        assertEquals(3, TimeControl.presetsFor(TimeControlCategory.BULLET).size());
        assertEquals(4, TimeControl.presetsFor(TimeControlCategory.BLITZ).size());
        assertEquals(3, TimeControl.presetsFor(TimeControlCategory.RAPID).size());
        assertEquals(3, TimeControl.presetsFor(TimeControlCategory.CLASSICAL).size());

        TimeControl blitz32 = TimeControl.blitz(3, 2);
        assertEquals(180, blitz32.initialTimeSeconds());
        assertEquals(2, blitz32.incrementSeconds());
        assertEquals("Blitz 3+2", blitz32.label());
        assertEquals("180+2", blitz32.toPgnTagValue());
        assertTrue(blitz32.isTimed());
    }

    @Test
    void customValidatesBoundsAndRejectsInvalidValues() {
        TimeControl minCustom = TimeControl.custom(1, 0);
        assertEquals(60, minCustom.initialTimeSeconds());
        assertEquals("Personalizado 1+0", minCustom.label());

        TimeControl maxCustom = TimeControl.custom(180, 60);
        assertEquals(10_800, maxCustom.initialTimeSeconds());
        assertEquals(60, maxCustom.incrementSeconds());
        assertEquals("Personalizado 180+60", maxCustom.label());

        assertThrows(IllegalArgumentException.class, () -> TimeControl.custom(0, 0));
        assertThrows(IllegalArgumentException.class, () -> TimeControl.custom(181, 0));
        assertThrows(IllegalArgumentException.class, () -> TimeControl.custom(5, -1));
        assertThrows(IllegalArgumentException.class, () -> TimeControl.custom(5, 61));
        assertThrows(IllegalArgumentException.class,
                () -> new TimeControl(TimeControlCategory.NO_CLOCK, 60, 0, "Invalid"));
    }
}
