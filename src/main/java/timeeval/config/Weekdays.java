package timeeval.config;

import java.time.DayOfWeek;
import java.util.Locale;

/** Reads weekday names in full ("MONDAY") or as three letters ("MON"), in any letter case. */
public final class Weekdays {

    private Weekdays() {}

    public static DayOfWeek parse(String text) {
        String value = text == null ? "" : text.trim().toUpperCase(Locale.ROOT);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day.name().equals(value) || day.name().substring(0, 3).equals(value)) {
                return day;
            }
        }
        throw new IllegalArgumentException("'" + text + "' is not a weekday (use for example MON or MONDAY)");
    }
}
