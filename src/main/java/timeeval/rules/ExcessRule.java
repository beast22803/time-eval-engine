package timeeval.rules;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import timeeval.engine.EvaluationContext;
import timeeval.engine.Period;
import timeeval.engine.Series;
import timeeval.model.DayInfo;

/**
 * The part of another wage that lies above a threshold, never below zero. The threshold is either a
 * fixed duration or the expected working duration of the period (for a week or month, the sum over its days).
 * A null fixed threshold means "expected".
 */
public record ExcessRule(String name, boolean output, String source, Duration fixedThreshold, DayCondition when)
        implements Rule {

    @Override
    public List<String> dependencies() {
        return List.of(source);
    }

    @Override
    public Period period(Function<String, Period> periodOf) {
        Period period = periodOf.apply(source);
        if (period != Period.DAY && !when.isAlways()) {
            throw new ConfigException("Rule '" + name + "': 'when' selects days, but source '" + source
                    + "' is per " + period.name().toLowerCase() + ". Put the condition on a daily rule instead.");
        }
        return period;
    }

    @Override
    public Series evaluate(EvaluationContext context) {
        Series input = context.series(source);
        SortedMap<LocalDate, Long> minutes = new TreeMap<>();
        input.minutes().forEach((start, value) -> {
            if (input.period() == Period.DAY && !when.matches(context.input().day(start))) {
                return;
            }
            long threshold = fixedThreshold != null
                    ? fixedThreshold.toMinutes()
                    : expectedMinutes(context, input.period(), start);
            minutes.put(start, Math.max(0, value - threshold));
        });
        return new Series(input.period(), minutes);
    }

    private static long expectedMinutes(EvaluationContext context, Period period, LocalDate start) {
        long total = 0;
        for (DayInfo day : context.input().days()) {
            if (period.startOf(day.date()).equals(start)) {
                total += day.expectedDuration().toMinutes();
            }
        }
        return total;
    }
}
