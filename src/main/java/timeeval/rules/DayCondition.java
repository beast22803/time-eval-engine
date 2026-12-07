package timeeval.rules;

import java.time.DayOfWeek;
import java.util.Set;
import timeeval.model.DayInfo;

/**
 * Decides which days a rule applies to. An empty weekday set means any weekday,
 * and a null holiday flag means holidays and non-holidays alike.
 */
public record DayCondition(Set<DayOfWeek> weekdays, Boolean publicHoliday) {

    public static final DayCondition ALWAYS = new DayCondition(Set.of(), null);

    public DayCondition {
        weekdays = Set.copyOf(weekdays);
    }

    public boolean matches(DayInfo day) {
        boolean weekdayMatches = weekdays.isEmpty() || weekdays.contains(day.weekday());
        boolean holidayMatches = publicHoliday == null || publicHoliday == day.publicHoliday();
        return weekdayMatches && holidayMatches;
    }

    public boolean isAlways() {
        return weekdays.isEmpty() && publicHoliday == null;
    }
}
