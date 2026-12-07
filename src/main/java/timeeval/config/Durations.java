package timeeval.config;

import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads durations written as "8h", "7h30m", "45m" or in ISO form such as "PT8H". */
public final class Durations {

    private static final Pattern SIMPLE = Pattern.compile("(?:(\\d+)h)?\\s*(?:(\\d+)m)?");

    private Durations() {}

    public static Duration parse(String text) {
        String value = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        Matcher matcher = SIMPLE.matcher(value);
        if (!value.isEmpty() && matcher.matches()) {
            long hours = matcher.group(1) == null ? 0 : Long.parseLong(matcher.group(1));
            long minutes = matcher.group(2) == null ? 0 : Long.parseLong(matcher.group(2));
            return Duration.ofHours(hours).plusMinutes(minutes);
        }
        try {
            Duration duration = Duration.parse(value.toUpperCase(Locale.ROOT));
            if (!duration.isNegative()) {
                return duration;
            }
        } catch (DateTimeParseException e) {
            // fall through to the shared error below
        }
        throw new IllegalArgumentException("'" + text + "' is not a valid duration (use for example 8h, 7h30m, 45m or PT8H)");
    }
}
