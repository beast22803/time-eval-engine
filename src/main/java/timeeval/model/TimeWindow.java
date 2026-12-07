package timeeval.model;

import java.time.LocalTime;
import java.util.Objects;

/** The expected working time window of a day, for example 09:00 to 17:00. */
public record TimeWindow(LocalTime start, LocalTime end) {

    public TimeWindow {
        Objects.requireNonNull(start, "window start");
        Objects.requireNonNull(end, "window end");
        if (end.isBefore(start)) {
            throw new InputException("Expected window " + start + "-" + end + " ends before it starts");
        }
    }
}
