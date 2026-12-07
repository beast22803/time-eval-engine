package timeeval.engine;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** The span of time a wage belongs to. Weeks run Monday to Sunday. */
public enum Period {
    DAY, WEEK, MONTH;

    /** The first day of the period that contains the given date; this is how a period is identified. */
    public LocalDate startOf(LocalDate date) {
        return switch (this) {
            case DAY -> date;
            case WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> date.withDayOfMonth(1);
        };
    }
}
