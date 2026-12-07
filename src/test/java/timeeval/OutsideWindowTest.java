package timeeval;

import static org.assertj.core.api.Assertions.assertThat;
import static timeeval.TestSupport.MONDAY;
import static timeeval.TestSupport.day;
import static timeeval.TestSupport.evaluate;
import static timeeval.TestSupport.input;
import static timeeval.TestSupport.interval;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import timeeval.model.DayInfo;

/** Scenario 3: attendance outside the expected working window (09:00 to 17:00 in these tests). */
class OutsideWindowTest {

    private static final String RULES = """
            rules:
              - name: attendance
                type: attendance
              - name: outside_window
                type: attendance
                scope: outside_window
              - name: inside_window
                type: attendance
                scope: inside_window
            """;

    private long outside(String start, String end) {
        return evaluate(RULES, input(day(MONDAY), interval(MONDAY, start, end))).minutes("outside_window", MONDAY);
    }

    @Test
    void attendanceInsideTheWindowGivesZero() {
        assertThat(outside("09:00", "17:00")).isZero();
        assertThat(outside("10:00", "12:00")).isZero();
    }

    @Test
    void attendanceCompletelyBeforeTheWindowCountsInFull() {
        assertThat(outside("07:00", "08:30")).isEqualTo(90);
    }

    @Test
    void attendanceCompletelyAfterTheWindowCountsInFull() {
        assertThat(outside("18:00", "20:00")).isEqualTo(120);
    }

    @Test
    void attendanceStartingEarlyCountsOnlyThePartBeforeTheWindow() {
        assertThat(outside("08:00", "10:00")).isEqualTo(60);
    }

    @Test
    void attendanceEndingLateCountsOnlyThePartAfterTheWindow() {
        assertThat(outside("16:00", "18:30")).isEqualTo(90);
    }

    @Test
    void attendanceCoveringTheWholeWindowCountsBothEnds() {
        assertThat(outside("07:00", "19:00")).isEqualTo(120 + 120);
    }

    @Test
    void attendanceTouchingTheWindowEdgeIsFullyOutside() {
        assertThat(outside("08:00", "09:00")).isEqualTo(60);
        assertThat(outside("17:00", "18:00")).isEqualTo(60);
    }

    @Test
    void severalIntervalsAreAddedUp() {
        var result = evaluate(RULES, input(day(MONDAY),
                interval(MONDAY, "07:30", "09:30"),
                interval(MONDAY, "12:00", "13:00"),
                interval(MONDAY, "16:45", "17:15")));

        assertThat(result.minutes("outside_window", MONDAY)).isEqualTo(90 + 15);
    }

    @Test
    void insideAndOutsideTogetherEqualTotalAttendance() {
        var result = evaluate(RULES, input(day(MONDAY),
                interval(MONDAY, "07:30", "09:30"),
                interval(MONDAY, "16:45", "19:00")));

        assertThat(result.minutes("inside_window", MONDAY) + result.minutes("outside_window", MONDAY))
                .isEqualTo(result.minutes("attendance", MONDAY));
        assertThat(result.minutes("inside_window", MONDAY)).isEqualTo(30 + 15);
    }

    @Test
    void dayWithoutAWindowTreatsAllAttendanceAsOutside() {
        var noWindow = new DayInfo(MONDAY, false, Duration.ZERO, null);

        var result = evaluate(RULES, input(noWindow, interval(MONDAY, "10:00", "12:00")));

        assertThat(result.minutes("outside_window", MONDAY)).isEqualTo(120);
        assertThat(result.minutes("inside_window", MONDAY)).isZero();
    }

    @Test
    void noAttendanceGivesZero() {
        var result = evaluate(RULES, input(day(MONDAY)));

        assertThat(result.minutes("outside_window", MONDAY)).isZero();
    }
}
