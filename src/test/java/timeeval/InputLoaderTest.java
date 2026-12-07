package timeeval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import timeeval.config.InputLoader;
import timeeval.model.DayInfo;
import timeeval.model.EvaluationInput;
import timeeval.model.InputException;

class InputLoaderTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 1, 5);

    private static String oneDay(String dayFields, String attendance) {
        return """
                { "days": [ { "date": "2026-01-05", %s } ], "attendance": [ %s ] }
                """.formatted(dayFields, attendance);
    }

    private static void assertRejected(String json, String... expectedInMessage) {
        assertThatThrownBy(() -> InputLoader.parse(json))
                .isInstanceOf(InputException.class)
                .hasMessageContainingAll(expectedInMessage);
    }

    @Test
    void readsDaysAndAttendance() {
        EvaluationInput input = InputLoader.parse("""
                {
                  "days": [
                    { "date": "2026-01-05", "weekday": "MONDAY", "publicHoliday": true,
                      "expectedDuration": "7h30m", "expectedWindow": { "start": "09:00", "end": "17:00" } }
                  ],
                  "attendance": [
                    { "date": "2026-01-05", "start": "08:15", "end": "12:00" }
                  ]
                }
                """);

        DayInfo day = input.day(MONDAY);
        assertThat(day.publicHoliday()).isTrue();
        assertThat(day.expectedDuration()).isEqualTo(Duration.ofMinutes(450));
        assertThat(day.expectedWindow().start()).isEqualTo(LocalTime.of(9, 0));
        assertThat(input.intervalsOn(MONDAY)).singleElement()
                .satisfies(i -> assertThat(i.minutes()).isEqualTo(225));
    }

    @Test
    void optionalFieldsHaveSensibleDefaults() {
        EvaluationInput input = InputLoader.parse("""
                { "days": [ { "date": "2026-01-05" } ] }
                """);

        DayInfo day = input.day(MONDAY);
        assertThat(day.publicHoliday()).isFalse();
        assertThat(day.expectedDuration()).isZero();
        assertThat(day.expectedWindow()).isNull();
        assertThat(input.intervalsOn(MONDAY)).isEmpty();
    }

    @Test
    void weekdayThatDoesNotMatchTheDateIsRejected() {
        assertRejected(oneDay("\"weekday\": \"TUESDAY\"", ""), "2026-01-05", "MONDAY", "TUESDAY");
    }

    @Test
    void invalidDateIsRejected() {
        assertRejected("""
                { "days": [ { "date": "2026-02-30" } ] }
                """, "2026-02-30", "not a valid");
    }

    @Test
    void invalidTimeIsRejected() {
        assertRejected(oneDay("\"expectedDuration\": \"8h\"",
                "{ \"date\": \"2026-01-05\", \"start\": \"25:00\", \"end\": \"26:00\" }"), "25:00", "not a valid");
    }

    @Test
    void timeWithSecondsIsRejectedBecausePrecisionIsOneMinute() {
        assertRejected(oneDay("\"expectedDuration\": \"8h\"",
                "{ \"date\": \"2026-01-05\", \"start\": \"09:00:30\", \"end\": \"10:00\" }"), "whole minute");
    }

    @Test
    void invalidExpectedDurationIsRejected() {
        assertRejected(oneDay("\"expectedDuration\": \"lots\"", ""), "2026-01-05", "not a valid duration");
    }

    @Test
    void intervalEndingBeforeItStartsIsRejected() {
        assertRejected(oneDay("\"expectedDuration\": \"8h\"",
                "{ \"date\": \"2026-01-05\", \"start\": \"17:00\", \"end\": \"09:00\" }"), "ends before it starts");
    }

    @Test
    void attendanceWithoutMatchingDayIsRejected() {
        assertRejected(oneDay("\"expectedDuration\": \"8h\"",
                "{ \"date\": \"2026-01-06\", \"start\": \"09:00\", \"end\": \"10:00\" }"), "2026-01-06", "no daily information");
    }

    @Test
    void missingDaysListIsRejected() {
        assertRejected("{ \"attendance\": [] }", "'days'");
    }

    @Test
    void malformedFileIsRejected() {
        assertRejected("{ \"days\": [ { \"date\": ", "cannot be read");
    }
}
