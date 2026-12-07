package timeeval;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import timeeval.config.RuleConfigLoader;
import timeeval.engine.Engine;
import timeeval.engine.Period;
import timeeval.engine.Wage;
import timeeval.model.DayInfo;
import timeeval.model.EvaluationInput;
import timeeval.model.Interval;
import timeeval.model.TimeWindow;

/** Small helpers so the tests read like the business scenarios. */
final class TestSupport {

    /** Monday 5 January 2026. */
    static final LocalDate MONDAY = LocalDate.of(2026, 1, 5);

    static final TimeWindow NINE_TO_FIVE = new TimeWindow(LocalTime.of(9, 0), LocalTime.of(17, 0));

    private TestSupport() {}

    /** A normal working day: 8 hours expected, 09:00 to 17:00 window, not a holiday. */
    static DayInfo day(LocalDate date) {
        return new DayInfo(date, false, Duration.ofHours(8), NINE_TO_FIVE);
    }

    static DayInfo holiday(LocalDate date) {
        return new DayInfo(date, true, Duration.ofHours(8), NINE_TO_FIVE);
    }

    static Interval interval(LocalDate date, String start, String end) {
        return new Interval(date, LocalTime.parse(start), LocalTime.parse(end));
    }

    static EvaluationInput input(DayInfo day, Interval... intervals) {
        return new EvaluationInput(List.of(day), List.of(intervals));
    }

    /**
     * A full Monday to Sunday week where each day has the given number of worked hours.
     * Monday to Friday expect 8 hours, the weekend expects none.
     */
    static EvaluationInput week(LocalDate monday, int... hoursPerDay) {
        List<DayInfo> days = new ArrayList<>();
        List<Interval> intervals = new ArrayList<>();
        addWeek(days, intervals, monday, hoursPerDay);
        return new EvaluationInput(days, intervals);
    }

    static void addWeek(List<DayInfo> days, List<Interval> intervals, LocalDate monday, int... hoursPerDay) {
        for (int i = 0; i < 7; i++) {
            LocalDate date = monday.plusDays(i);
            boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
            days.add(new DayInfo(date, false, weekend ? Duration.ZERO : Duration.ofHours(8),
                    weekend ? null : NINE_TO_FIVE));
            if (hoursPerDay[i] > 0) {
                LocalTime start = LocalTime.of(6, 0);
                intervals.add(new Interval(date, start, start.plusHours(hoursPerDay[i])));
            }
        }
    }

    static Result evaluate(String rulesYaml, EvaluationInput input) {
        return new Result(new Engine().evaluate(RuleConfigLoader.parse(rulesYaml), input));
    }

    /** Wages produced by one evaluation, with lookups by wage name and date. */
    record Result(List<Wage> wages) {

        boolean has(String name, LocalDate periodStart) {
            return wages.stream().anyMatch(w -> w.name().equals(name) && w.periodStart().equals(periodStart));
        }

        boolean hasAny(String name) {
            return wages.stream().anyMatch(w -> w.name().equals(name));
        }

        Wage wage(String name, LocalDate periodStart) {
            return wages.stream()
                    .filter(w -> w.name().equals(name) && w.periodStart().equals(periodStart))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("No wage '" + name + "' for " + periodStart + " in " + wages));
        }

        long minutes(String name, LocalDate periodStart) {
            return wage(name, periodStart).duration().toMinutes();
        }

        double hours(String name, LocalDate periodStart) {
            return minutes(name, periodStart) / 60.0;
        }

        /** Total of a wage over every period it was produced for. */
        double totalHours(String name) {
            return wages.stream().filter(w -> w.name().equals(name))
                    .mapToLong(w -> w.duration().toMinutes()).sum() / 60.0;
        }

        Period period(String name) {
            return wages.stream().filter(w -> w.name().equals(name)).findFirst()
                    .orElseThrow(() -> new AssertionError("No wage '" + name + "'")).period();
        }
    }
}
