package timeeval.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Everything the engine evaluates: the days of the period and the attendance on them. */
public final class EvaluationInput {

    private final TreeMap<LocalDate, DayInfo> days = new TreeMap<>();
    private final Map<LocalDate, List<Interval>> intervals = new TreeMap<>();

    public EvaluationInput(List<DayInfo> days, List<Interval> attendance) {
        if (days == null || days.isEmpty()) {
            throw new InputException("Input must contain at least one day");
        }
        for (DayInfo day : days) {
            if (this.days.put(day.date(), day) != null) {
                throw new InputException("Day " + day.date() + " is given more than once");
            }
        }
        for (Interval interval : attendance == null ? List.<Interval>of() : attendance) {
            if (!this.days.containsKey(interval.date())) {
                throw new InputException("Attendance on " + interval.date() + " has no daily information");
            }
            intervals.computeIfAbsent(interval.date(), d -> new ArrayList<>()).add(interval);
        }
        intervals.values().forEach(EvaluationInput::sortAndCheckOverlaps);
    }

    private static void sortAndCheckOverlaps(List<Interval> sameDay) {
        sameDay.sort(Comparator.comparing(Interval::start).thenComparing(Interval::end));
        for (int i = 1; i < sameDay.size(); i++) {
            Interval previous = sameDay.get(i - 1);
            Interval current = sameDay.get(i);
            if (current.start().isBefore(previous.end())) {
                throw new InputException("Attendance intervals on " + current.date() + " overlap: "
                        + previous.start() + "-" + previous.end() + " and "
                        + current.start() + "-" + current.end());
            }
        }
    }

    /** All days in date order. */
    public Collection<DayInfo> days() {
        return days.values();
    }

    public DayInfo day(LocalDate date) {
        return days.get(date);
    }

    /** Attendance on the given day in time order; empty when there is none. */
    public List<Interval> intervalsOn(LocalDate date) {
        return intervals.getOrDefault(date, List.of());
    }
}
