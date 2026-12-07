package timeeval.rules;

import java.time.LocalDate;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import timeeval.engine.EvaluationContext;
import timeeval.engine.Period;
import timeeval.engine.Series;
import timeeval.model.DayInfo;
import timeeval.model.Interval;

/**
 * Sums the attendance of each day, without the gaps between intervals. Can be narrowed to the part
 * inside or outside the expected window, and to certain days.
 */
public record AttendanceRule(String name, boolean output, Scope scope, DayCondition when) implements Rule {

    public enum Scope { ALL, INSIDE_WINDOW, OUTSIDE_WINDOW }

    @Override
    public List<String> dependencies() {
        return List.of();
    }

    @Override
    public Period period(Function<String, Period> periodOf) {
        return Period.DAY;
    }

    @Override
    public Series evaluate(EvaluationContext context) {
        SortedMap<LocalDate, Long> minutes = new TreeMap<>();
        for (DayInfo day : context.input().days()) {
            if (when.matches(day)) {
                long total = 0;
                for (Interval interval : context.input().intervalsOn(day.date())) {
                    total += switch (scope) {
                        case ALL -> interval.minutes();
                        case INSIDE_WINDOW -> interval.minutesInside(day.expectedWindow());
                        case OUTSIDE_WINDOW -> interval.minutesOutside(day.expectedWindow());
                    };
                }
                minutes.put(day.date(), total);
            }
        }
        return new Series(Period.DAY, minutes);
    }
}
