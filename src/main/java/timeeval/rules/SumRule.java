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

/**
 * Adds a daily wage up per week or per month, optionally counting only certain days.
 * Every week or month present in the input gets a value, zero if nothing was added.
 */
public record SumRule(String name, boolean output, String source, Period period, DayCondition when)
        implements Rule {

    @Override
    public List<String> dependencies() {
        return List.of(source);
    }

    @Override
    public Period period(Function<String, Period> periodOf) {
        Period sourcePeriod = periodOf.apply(source);
        if (sourcePeriod != Period.DAY) {
            throw new ConfigException("Rule '" + name + "': can only sum a daily wage, but '" + source
                    + "' is per " + sourcePeriod.name().toLowerCase()
                    + ". Weeks can span two months, so sum the daily wage per month instead.");
        }
        return period;
    }

    @Override
    public Series evaluate(EvaluationContext context) {
        Series input = context.series(source);
        SortedMap<LocalDate, Long> minutes = new TreeMap<>();
        for (DayInfo day : context.input().days()) {
            long value = when.matches(day) ? input.minutes().getOrDefault(day.date(), 0L) : 0L;
            minutes.merge(period.startOf(day.date()), value, Long::sum);
        }
        return new Series(period, minutes);
    }
}
