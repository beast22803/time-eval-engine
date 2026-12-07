package timeeval.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import timeeval.model.DayInfo;
import timeeval.model.EvaluationInput;
import timeeval.model.InputException;
import timeeval.model.Interval;
import timeeval.model.TimeWindow;

/** Reads the attendance and daily information from a JSON (or YAML) file. */
public final class InputLoader {

    private InputLoader() {}

    record InputFile(List<DayDto> days, List<IntervalDto> attendance) {}

    record DayDto(String date, String weekday, boolean publicHoliday, String expectedDuration, WindowDto expectedWindow) {}

    record WindowDto(String start, String end) {}

    record IntervalDto(String date, String start, String end) {}

    public static EvaluationInput load(Path file) {
        try {
            return parse(Files.readString(file));
        } catch (IOException e) {
            throw new InputException("Cannot read input file " + file + ": " + e.getMessage());
        }
    }

    public static EvaluationInput parse(String text) {
        InputFile file;
        try {
            file = StructuredText.read(text, InputFile.class, "a 'days' list and an 'attendance' list");
        } catch (IllegalArgumentException e) {
            throw new InputException("Input cannot be read: " + e.getMessage());
        }
        if (file == null || file.days() == null) {
            throw new InputException("Input must contain a 'days' list");
        }
        List<DayInfo> days = new ArrayList<>();
        for (DayDto dto : file.days()) {
            days.add(toDay(dto));
        }
        List<Interval> intervals = new ArrayList<>();
        for (IntervalDto dto : file.attendance() == null ? List.<IntervalDto>of() : file.attendance()) {
            LocalDate date = date(dto.date(), "attendance");
            intervals.add(new Interval(date, time(dto.start(), "start", date), time(dto.end(), "end", date)));
        }
        return new EvaluationInput(days, intervals);
    }

    private static DayInfo toDay(DayDto dto) {
        LocalDate date = date(dto.date(), "day");
        if (dto.weekday() != null) {
            try {
                if (Weekdays.parse(dto.weekday()) != date.getDayOfWeek()) {
                    throw new InputException("Day " + date + " is a " + date.getDayOfWeek()
                            + ", but the input says " + dto.weekday());
                }
            } catch (IllegalArgumentException e) {
                throw new InputException("Day " + date + ": " + e.getMessage());
            }
        }
        Duration expected;
        try {
            expected = dto.expectedDuration() == null ? Duration.ZERO : Durations.parse(dto.expectedDuration());
        } catch (IllegalArgumentException e) {
            throw new InputException("Day " + date + ": expected duration " + e.getMessage());
        }
        TimeWindow window = dto.expectedWindow() == null ? null : new TimeWindow(
                time(dto.expectedWindow().start(), "window start", date),
                time(dto.expectedWindow().end(), "window end", date));
        return new DayInfo(date, dto.publicHoliday(), expected, window);
    }

    private static LocalDate date(String text, String what) {
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            throw new InputException("'" + text + "' is not a valid " + what + " date (use YYYY-MM-DD)");
        }
    }

    private static LocalTime time(String text, String what, LocalDate date) {
        try {
            LocalTime time = LocalTime.parse(text.trim());
            if (time.getSecond() != 0 || time.getNano() != 0) {
                throw new InputException("On " + date + ": " + what + " time '" + text + "' must be a whole minute");
            }
            return time;
        } catch (DateTimeParseException | NullPointerException e) {
            throw new InputException("On " + date + ": '" + text + "' is not a valid " + what + " time (use HH:MM)");
        }
    }
}
