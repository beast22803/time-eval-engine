package timeeval.model;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Objects;

/**
 * What is known about one calendar day. The expected window may be null for a day
 * without one (for example a weekend); all attendance on such a day counts as outside the window.
 */
public record DayInfo(LocalDate date, boolean publicHoliday, Duration expectedDuration, TimeWindow expectedWindow) {

    public DayInfo {
        Objects.requireNonNull(date, "day date");
        Objects.requireNonNull(expectedDuration, "expected duration");
        if (expectedDuration.isNegative()) {
            throw new InputException("Expected duration on " + date + " must not be negative");
        }
    }

    public DayOfWeek weekday() {
        return date.getDayOfWeek();
    }
}
