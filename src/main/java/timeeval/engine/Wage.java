package timeeval.engine;

import java.time.Duration;
import java.time.LocalDate;

/** A named duration for one day, week or month. The period is identified by its first day. */
public record Wage(String name, Period period, LocalDate periodStart, Duration duration) {
}
