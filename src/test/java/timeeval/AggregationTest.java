package timeeval;

import static org.assertj.core.api.Assertions.assertThat;
import static timeeval.TestSupport.MONDAY;
import static timeeval.TestSupport.addWeek;
import static timeeval.TestSupport.evaluate;
import static timeeval.TestSupport.week;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import timeeval.engine.Period;
import timeeval.model.DayInfo;
import timeeval.model.EvaluationInput;
import timeeval.model.Interval;

/** Daily, weekly and monthly aggregation, all chosen in the configuration. */
class AggregationTest {

    private static final String RULES = """
            rules:
              - name: attendance
                type: attendance
              - name: weekly_attendance
                type: sum
                source: attendance
                period: week
              - name: monthly_attendance
                type: sum
                source: attendance
                period: month
            """;

    @Test
    void weeklySumAddsUpAllSevenDaysAndIsDatedToTheMonday() {
        var result = evaluate(RULES, week(MONDAY, 8, 8, 8, 8, 8, 4, 2));

        assertThat(result.hours("weekly_attendance", MONDAY)).isEqualTo(46);
        assertThat(result.period("weekly_attendance")).isEqualTo(Period.WEEK);
    }

    @Test
    void monthlySumIsDatedToTheFirstOfTheMonth() {
        var result = evaluate(RULES, week(MONDAY, 8, 8, 8, 8, 8, 0, 0));

        assertThat(result.hours("monthly_attendance", LocalDate.of(2026, 1, 1))).isEqualTo(40);
        assertThat(result.period("monthly_attendance")).isEqualTo(Period.MONTH);
    }

    @Test
    void weekWithoutAttendanceStillReportsZero() {
        var result = evaluate(RULES, week(MONDAY, 0, 0, 0, 0, 0, 0, 0));

        assertThat(result.hours("weekly_attendance", MONDAY)).isZero();
    }

    @Test
    void eachWeekIsSummedSeparately() {
        List<DayInfo> days = new ArrayList<>();
        List<Interval> intervals = new ArrayList<>();
        addWeek(days, intervals, MONDAY, 8, 8, 8, 8, 8, 0, 0);
        addWeek(days, intervals, MONDAY.plusWeeks(1), 6, 6, 6, 6, 6, 0, 0);

        var result = evaluate(RULES, new EvaluationInput(days, intervals));

        assertThat(result.hours("weekly_attendance", MONDAY)).isEqualTo(40);
        assertThat(result.hours("weekly_attendance", MONDAY.plusWeeks(1))).isEqualTo(30);
        assertThat(result.hours("monthly_attendance", LocalDate.of(2026, 1, 1))).isEqualTo(70);
    }

    @Test
    void weekCrossingAMonthBoundaryStaysWholeButSplitsAcrossMonths() {
        // Monday 26 January to Sunday 1 February 2026.
        LocalDate monday = LocalDate.of(2026, 1, 26);

        var result = evaluate(RULES, week(monday, 8, 8, 8, 8, 8, 0, 5));

        assertThat(result.hours("weekly_attendance", monday)).isEqualTo(45);
        assertThat(result.hours("monthly_attendance", LocalDate.of(2026, 1, 1))).isEqualTo(40);
        assertThat(result.hours("monthly_attendance", LocalDate.of(2026, 2, 1))).isEqualTo(5);
    }

    @Test
    void sumCanBeLimitedToCertainDays() {
        String rules = """
                rules:
                  - name: attendance
                    type: attendance
                  - name: weekend_attendance
                    type: sum
                    source: attendance
                    period: week
                    when:
                      weekdays: [SAT, SUN]
                """;

        var result = evaluate(rules, week(MONDAY, 8, 8, 8, 8, 8, 4, 2));

        assertThat(result.hours("weekend_attendance", MONDAY)).isEqualTo(6);
    }

    @Test
    void weeklyOvertimeCanCompareAgainstTheSumOfExpectedDurations() {
        String rules = """
                rules:
                  - name: attendance
                    type: attendance
                  - name: weekly_attendance
                    type: sum
                    source: attendance
                    period: week
                  - name: weekly_overtime
                    type: excess
                    source: weekly_attendance
                    threshold: expected
                """;

        // Expected is 5 x 8 h = 40 h for the week.
        var result = evaluate(rules, week(MONDAY, 9, 9, 8, 8, 8, 4, 0));

        assertThat(result.hours("weekly_overtime", MONDAY)).isEqualTo(6);
    }

    @Test
    void dailyWagesCanBeAddedUpPerMonth() {
        String rules = """
                rules:
                  - name: attendance
                    type: attendance
                  - name: daily_overtime
                    type: excess
                    source: attendance
                    threshold: expected
                  - name: monthly_overtime
                    type: sum
                    source: daily_overtime
                    period: month
                """;

        var result = evaluate(rules, week(MONDAY, 10, 9, 8, 8, 6, 0, 0));

        assertThat(result.hours("monthly_overtime", LocalDate.of(2026, 1, 1))).isEqualTo(3);
    }
}
