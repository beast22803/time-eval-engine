package timeeval;

import static org.assertj.core.api.Assertions.assertThat;
import static timeeval.TestSupport.MONDAY;
import static timeeval.TestSupport.day;
import static timeeval.TestSupport.evaluate;
import static timeeval.TestSupport.input;
import static timeeval.TestSupport.interval;
import static timeeval.TestSupport.week;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import timeeval.model.DayInfo;

/** Scenario 2: attendance above the expected daily duration, never below zero. */
class DailyOvertimeTest {

    private static final String RULES = """
            rules:
              - name: attendance
                type: attendance
              - name: daily_overtime
                type: excess
                source: attendance
                threshold: expected
            """;

    @Test
    void timeAboveTheExpectedDurationIsOvertime() {
        var result = evaluate(RULES, input(day(MONDAY), interval(MONDAY, "08:00", "18:00")));

        assertThat(result.minutes("daily_overtime", MONDAY)).isEqualTo(120);
    }

    @Test
    void exactlyTheExpectedDurationGivesZero() {
        var result = evaluate(RULES, input(day(MONDAY), interval(MONDAY, "09:00", "17:00")));

        assertThat(result.minutes("daily_overtime", MONDAY)).isZero();
    }

    @Test
    void lessThanExpectedGivesZeroNotANegativeValue() {
        var result = evaluate(RULES, input(day(MONDAY), interval(MONDAY, "09:00", "15:00")));

        assertThat(result.minutes("daily_overtime", MONDAY)).isZero();
    }

    @Test
    void oneMinuteAboveExpectedGivesOneMinute() {
        var result = evaluate(RULES, input(day(MONDAY), interval(MONDAY, "09:00", "17:01")));

        assertThat(result.minutes("daily_overtime", MONDAY)).isEqualTo(1);
    }

    @Test
    void gapsDoNotCountTowardsOvertime() {
        var result = evaluate(RULES, input(day(MONDAY),
                interval(MONDAY, "08:00", "12:00"),
                interval(MONDAY, "13:00", "18:00")));

        assertThat(result.minutes("daily_overtime", MONDAY)).isEqualTo(60);
    }

    @Test
    void whenNothingIsExpectedAllAttendanceIsOvertime() {
        var dayOff = new DayInfo(MONDAY, false, Duration.ZERO, null);

        var result = evaluate(RULES, input(dayOff, interval(MONDAY, "10:00", "14:00")));

        assertThat(result.minutes("daily_overtime", MONDAY)).isEqualTo(240);
    }

    @Test
    void noAttendanceGivesZero() {
        var result = evaluate(RULES, input(day(MONDAY)));

        assertThat(result.minutes("daily_overtime", MONDAY)).isZero();
    }

    @Test
    void thresholdCanBeAFixedDurationInsteadOfTheExpectedOne() {
        String rules = """
                rules:
                  - name: attendance
                    type: attendance
                  - name: daily_overtime
                    type: excess
                    source: attendance
                    threshold: 7h30m
                """;

        var result = evaluate(rules, input(day(MONDAY), interval(MONDAY, "09:00", "17:00")));

        assertThat(result.minutes("daily_overtime", MONDAY)).isEqualTo(30);
    }

    @Test
    void overtimeCanBeLimitedToCertainWeekdays() {
        String rules = """
                rules:
                  - name: attendance
                    type: attendance
                  - name: daily_overtime
                    type: excess
                    source: attendance
                    threshold: 8h
                    when:
                      weekdays: [MON, TUE, WED, THU, FRI]
                """;

        var result = evaluate(rules, week(MONDAY, 10, 8, 8, 8, 8, 9, 0));

        assertThat(result.minutes("daily_overtime", MONDAY)).isEqualTo(120);
        assertThat(result.has("daily_overtime", MONDAY.plusDays(5))).as("Saturday").isFalse();
        assertThat(result.has("daily_overtime", MONDAY.plusDays(6))).as("Sunday").isFalse();
    }
}
