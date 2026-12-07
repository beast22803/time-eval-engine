package timeeval.model;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/** One stretch of attendance within a single day. */
public record Interval(LocalDate date, LocalTime start, LocalTime end) {

    public Interval {
        Objects.requireNonNull(date, "interval date");
        Objects.requireNonNull(start, "interval start");
        Objects.requireNonNull(end, "interval end");
        if (end.isBefore(start)) {
            throw new InputException("Attendance interval on " + date + " (" + start + "-" + end
                    + ") ends before it starts");
        }
    }

    public long minutes() {
        return Duration.between(start, end).toMinutes();
    }

    /** Minutes of this interval that fall inside the window; zero when there is no window. */
    public long minutesInside(TimeWindow window) {
        if (window == null) {
            return 0;
        }
        LocalTime from = start.isAfter(window.start()) ? start : window.start();
        LocalTime to = end.isBefore(window.end()) ? end : window.end();
        return to.isAfter(from) ? Duration.between(from, to).toMinutes() : 0;
    }

    public long minutesOutside(TimeWindow window) {
        return minutes() - minutesInside(window);
    }
}
