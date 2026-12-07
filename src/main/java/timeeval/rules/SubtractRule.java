package timeeval.rules;

import java.time.LocalDate;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import timeeval.engine.EvaluationContext;
import timeeval.engine.Period;
import timeeval.engine.Series;

/**
 * One wage minus another over the same period, never below zero.
 * A period missing on the right side counts as zero there.
 */
public record SubtractRule(String name, boolean output, String left, String right) implements Rule {

    @Override
    public List<String> dependencies() {
        return List.of(left, right);
    }

    @Override
    public Period period(Function<String, Period> periodOf) {
        Period leftPeriod = periodOf.apply(left);
        Period rightPeriod = periodOf.apply(right);
        if (leftPeriod != rightPeriod) {
            throw new ConfigException("Rule '" + name + "': cannot subtract '" + right + "' (per "
                    + rightPeriod.name().toLowerCase() + ") from '" + left + "' (per "
                    + leftPeriod.name().toLowerCase() + "). Sum the finer one to the same period first.");
        }
        return leftPeriod;
    }

    @Override
    public Series evaluate(EvaluationContext context) {
        Series leftSeries = context.series(left);
        Series rightSeries = context.series(right);
        SortedMap<LocalDate, Long> minutes = new TreeMap<>();
        leftSeries.minutes().forEach((start, value) ->
                minutes.put(start, Math.max(0, value - rightSeries.minutes().getOrDefault(start, 0L))));
        return new Series(leftSeries.period(), minutes);
    }
}
