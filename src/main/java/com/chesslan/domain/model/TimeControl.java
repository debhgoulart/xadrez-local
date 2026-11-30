package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.TimeControlCategory;

import java.util.List;
import java.util.Objects;

/**
 * Immutable value object describing a match time control configuration.
 */
public record TimeControl(
        TimeControlCategory category,
        int initialTimeSeconds,
        int incrementSeconds,
        String label
) {

    public static final int MIN_INITIAL_SECONDS = 60;
    public static final int MAX_INITIAL_SECONDS = 10_800;
    public static final int MIN_INCREMENT_SECONDS = 0;
    public static final int MAX_INCREMENT_SECONDS = 60;
    public static final String NO_CLOCK_LABEL = "Sem relógio";

    private static final List<TimeControl> PRESETS = List.of(
            noClock(),
            bullet(1, 0),
            bullet(1, 1),
            bullet(2, 1),
            blitz(3, 0),
            blitz(3, 2),
            blitz(5, 0),
            blitz(5, 3),
            rapid(10, 0),
            rapid(10, 5),
            rapid(15, 10),
            classical(30, 0),
            classical(30, 20),
            classical(60, 30)
    );

    public TimeControl {
        Objects.requireNonNull(category, "category");
        if (category == TimeControlCategory.NO_CLOCK) {
            if (initialTimeSeconds != 0 || incrementSeconds != 0) {
                throw new IllegalArgumentException("NO_CLOCK must have 0 initialTimeSeconds and 0 incrementSeconds");
            }
        } else {
            if (initialTimeSeconds < MIN_INITIAL_SECONDS || initialTimeSeconds > MAX_INITIAL_SECONDS) {
                throw new IllegalArgumentException(
                        "initialTimeSeconds must be between " + MIN_INITIAL_SECONDS + " and " + MAX_INITIAL_SECONDS);
            }
            if (incrementSeconds < MIN_INCREMENT_SECONDS || incrementSeconds > MAX_INCREMENT_SECONDS) {
                throw new IllegalArgumentException(
                        "incrementSeconds must be between " + MIN_INCREMENT_SECONDS + " and " + MAX_INCREMENT_SECONDS);
            }
        }
        label = (label == null || label.isBlank())
                ? formatLabel(category, initialTimeSeconds, incrementSeconds)
                : label.trim();
    }

    public static TimeControl noClock() {
        return new TimeControl(TimeControlCategory.NO_CLOCK, 0, 0, NO_CLOCK_LABEL);
    }

    public static TimeControl bullet(int initialMinutes, int incrementSeconds) {
        return fromMinutes(TimeControlCategory.BULLET, initialMinutes, incrementSeconds);
    }

    public static TimeControl blitz(int initialMinutes, int incrementSeconds) {
        return fromMinutes(TimeControlCategory.BLITZ, initialMinutes, incrementSeconds);
    }

    public static TimeControl rapid(int initialMinutes, int incrementSeconds) {
        return fromMinutes(TimeControlCategory.RAPID, initialMinutes, incrementSeconds);
    }

    public static TimeControl classical(int initialMinutes, int incrementSeconds) {
        return fromMinutes(TimeControlCategory.CLASSICAL, initialMinutes, incrementSeconds);
    }

    public static TimeControl custom(int initialMinutes, int incrementSeconds) {
        return fromMinutes(TimeControlCategory.CUSTOM, initialMinutes, incrementSeconds);
    }

    public static TimeControl fromMinutes(TimeControlCategory category, int initialMinutes, int incrementSeconds) {
        Objects.requireNonNull(category, "category");
        if (category == TimeControlCategory.NO_CLOCK) {
            return noClock();
        }
        if (initialMinutes < 1 || initialMinutes > 180) {
            throw new IllegalArgumentException("initialMinutes must be between 1 and 180");
        }
        return of(category, initialMinutes * 60, incrementSeconds);
    }

    public static TimeControl of(TimeControlCategory category, int initialTimeSeconds, int incrementSeconds) {
        Objects.requireNonNull(category, "category");
        if (category == TimeControlCategory.NO_CLOCK) {
            return noClock();
        }
        return new TimeControl(
                category,
                initialTimeSeconds,
                incrementSeconds,
                formatLabel(category, initialTimeSeconds, incrementSeconds));
    }

    public static List<TimeControl> presets() {
        return PRESETS;
    }

    public static List<TimeControl> presetsFor(TimeControlCategory category) {
        Objects.requireNonNull(category, "category");
        return PRESETS.stream()
                .filter(tc -> tc.category() == category)
                .toList();
    }

    public static String categoryDisplayName(TimeControlCategory category) {
        Objects.requireNonNull(category, "category");
        return switch (category) {
            case NO_CLOCK -> NO_CLOCK_LABEL;
            case BULLET -> "Bullet";
            case BLITZ -> "Blitz";
            case RAPID -> "Rapid";
            case CLASSICAL -> "Clássico";
            case CUSTOM -> "Personalizado";
        };
    }

    public boolean isTimed() {
        return category != TimeControlCategory.NO_CLOCK;
    }

    public long initialTimeMillis() {
        return initialTimeSeconds * 1_000L;
    }

    public long incrementMillis() {
        return incrementSeconds * 1_000L;
    }

    public String toPgnTagValue() {
        if (!isTimed()) {
            return "-";
        }
        return initialTimeSeconds + "+" + incrementSeconds;
    }

    private static String formatLabel(TimeControlCategory category, int initialTimeSeconds, int incrementSeconds) {
        if (category == TimeControlCategory.NO_CLOCK) {
            return NO_CLOCK_LABEL;
        }
        String minutesText = (initialTimeSeconds % 60 == 0)
                ? Integer.toString(initialTimeSeconds / 60)
                : String.format("%.1f", initialTimeSeconds / 60.0);
        return categoryDisplayName(category) + " " + minutesText + "+" + incrementSeconds;
    }
}
