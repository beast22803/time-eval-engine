package timeeval;

import static org.assertj.core.api.Assertions.assertThat;
import static timeeval.TestSupport.MONDAY;
import static timeeval.TestSupport.day;
import static timeeval.TestSupport.evaluate;
import static timeeval.TestSupport.input;
import static timeeval.TestSupport.interval;

import org.junit.jupiter.api.Test;
import timeeval.engine.Period;

/** Scenario 1: sum attendance intervals, excluding the gaps between them. */
class AttendanceDurationTest {

    private static final String RULES = """
            rules:
              - name: attendance
                type: attendance
            """;

    @Test
    void singleIntervalCountsItsFullLength() {
        var result = evaluate(RULES, input(day(MONDAY), interval(MONDAY, "09:00", "17:00")));

        assertThat(result.minutes("attendance", MONDAY)).isEqualTo(480);
        assertThat(result.period("attendance")).isEqualTo(Period.DAY);
    }

    @Test
    void gapsBetweenIntervalsAreNotCounted() {
        var result = evaluate(RULES, input(day(MONDAY),
                interval(MONDAY, "08:00", "12:00"),
                interval(MONDAY, "13:00", "17:30")));

        assertThat(result.minutes("attendance", MONDAY)).isEqualTo(4 * 60 + 4 * 60 + 30);
    }

    @Test
    void intervalsGivenOutOfOrderGiveTheSameSum() {
        var result = evaluate(RULES, input(day(MONDAY),
                interval(MONDAY, "13:00", "17:30"),
                interval(MONDAY, "08:00", "12:00")));

        assertThat(result.minutes("attendance", MONDAY)).isEqualTo(510);
    }

    @Test
    void dayWithoutAttendanceGivesZero() {
        var result = evaluate(RULES, input(day(MONDAY)));

        assertThat(result.minutes("attendance", MONDAY)).isZero();
    }

    @Test
    void zeroLengthIntervalAddsNothing() {
        var result = evaluate(RULES, input(day(MONDAY),
                interval(MONDAY, "09:00", "09:00"),
                interval(MONDAY, "10:00", "11:00")));

        assertThat(result.minutes("attendance", MONDAY)).isEqualTo(60);
    }

    @Test
    void resultIsPreciseToTheMinute() {
        var result = evaluate(RULES, input(day(MONDAY), interval(MONDAY, "09:07", "09:52")));

        assertThat(result.minutes("attendance", MONDAY)).isEqualTo(45);
    }

    @Test
    void eachDayIsSummedOnItsOwn() {
        var tuesday = MONDAY.plusDays(1);
        var result = evaluate(RULES, new timeeval.model.EvaluationInput(
                java.util.List.of(day(MONDAY), day(tuesday)),
                java.util.List.of(interval(MONDAY, "09:00", "10:00"), interval(tuesday, "09:00", "12:00"))));

        assertThat(result.minutes("attendance", MONDAY)).isEqualTo(60);
        assertThat(result.minutes("attendance", tuesday)).isEqualTo(180);
    }
}
