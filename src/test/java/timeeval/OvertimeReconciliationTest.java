package timeeval;

import static org.assertj.core.api.Assertions.assertThat;
import static timeeval.TestSupport.MONDAY;
import static timeeval.TestSupport.addWeek;
import static timeeval.TestSupport.evaluate;
import static timeeval.TestSupport.week;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import timeeval.model.DayInfo;
import timeeval.model.EvaluationInput;
import timeeval.model.Interval;

/**
 * Scenario 5: weekly overtime is reduced by the overtime already counted per day.
 * Daily overtime above 8 h applies Monday to Friday; weekly overtime above 40 h covers all seven days.
 */
class OvertimeReconciliationTest {

    private static final String RULES = """
            rules:
              - name: attendance
                type: attendance
                output: false
              - name: daily_overtime
                type: excess
                source: attendance
                threshold: 8h
                when:
                  weekdays: [MON, TUE, WED, THU, FRI]
              - name: weekly_attendance
                type: sum
                source: attendance
                period: week
                output: false
              - name: weekly_overtime_before_offset
                type: excess
                source: weekly_attendance
                threshold: 40h
              - name: weekly_daily_overtime
                type: sum
                source: daily_overtime
                period: week
                output: false
              - name: weekly_overtime
                type: subtract
                left: weekly_overtime_before_offset
                right: weekly_daily_overtime
            """;

    @Test
    void exampleA_dailyOvertimeCoversAllWeeklyOvertime() {
        var result = evaluate(RULES, week(MONDAY, 10, 10, 8, 8, 6, 0, 0));

        assertThat(result.totalHours("daily_overtime")).isEqualTo(4);
        assertThat(result.hours("weekly_overtime_before_offset", MONDAY)).isEqualTo(2);
        assertThat(result.hours("weekly_overtime", MONDAY)).isZero();
    }

    @Test
    void exampleB_weeklyOvertimeIsReducedByDailyOvertime() {
        var result = evaluate(RULES, week(MONDAY, 9, 9, 8, 8, 8, 4, 0));

        assertThat(result.totalHours("daily_overtime")).isEqualTo(2);
        assertThat(result.hours("weekly_overtime_before_offset", MONDAY)).isEqualTo(6);
        assertThat(result.hours("weekly_overtime", MONDAY)).isEqualTo(4);
    }

    @Test
    void dailyOvertimeIsLeftUnchangedByTheReconciliation() {
        var result = evaluate(RULES, week(MONDAY, 10, 10, 8, 8, 6, 0, 0));

        assertThat(result.hours("daily_overtime", MONDAY)).isEqualTo(2);
        assertThat(result.hours("daily_overtime", MONDAY.plusDays(1))).isEqualTo(2);
        assertThat(result.hours("daily_overtime", MONDAY.plusDays(2))).isZero();
        assertThat(result.hours("daily_overtime", MONDAY.plusDays(4))).isZero();
    }

    @Test
    void weekWithoutAnyOvertimeGivesZeroEverywhere() {
        var result = evaluate(RULES, week(MONDAY, 8, 8, 8, 8, 8, 0, 0));

        assertThat(result.totalHours("daily_overtime")).isZero();
        assertThat(result.hours("weekly_overtime", MONDAY)).isZero();
    }

    @Test
    void overtimeWorkedOnlyAtTheWeekendIsAllWeeklyOvertime() {
        var result = evaluate(RULES, week(MONDAY, 8, 8, 8, 8, 8, 5, 3));

        assertThat(result.totalHours("daily_overtime")).isZero();
        assertThat(result.hours("weekly_overtime", MONDAY)).isEqualTo(8);
    }

    @Test
    void dailyOvertimeInAShortWeekGivesNoWeeklyOvertime() {
        // 12 h on Monday but only 36 h in the week: daily overtime stays, weekly is zero.
        var result = evaluate(RULES, week(MONDAY, 12, 8, 8, 8, 0, 0, 0));

        assertThat(result.totalHours("daily_overtime")).isEqualTo(4);
        assertThat(result.hours("weekly_overtime_before_offset", MONDAY)).isZero();
        assertThat(result.hours("weekly_overtime", MONDAY)).isZero();
    }

    @Test
    void dailyOvertimeEqualToWeeklyOvertimeGivesZeroRemaining() {
        var result = evaluate(RULES, week(MONDAY, 10, 8, 8, 8, 8, 0, 0));

        assertThat(result.totalHours("daily_overtime")).isEqualTo(2);
        assertThat(result.hours("weekly_overtime_before_offset", MONDAY)).isEqualTo(2);
        assertThat(result.hours("weekly_overtime", MONDAY)).isZero();
    }

    @Test
    void weeksAreReconciledIndependently() {
        List<DayInfo> days = new ArrayList<>();
        List<Interval> intervals = new ArrayList<>();
        addWeek(days, intervals, MONDAY, 10, 10, 8, 8, 6, 0, 0);
        addWeek(days, intervals, MONDAY.plusWeeks(1), 9, 9, 8, 8, 8, 4, 0);

        var result = evaluate(RULES, new EvaluationInput(days, intervals));

        assertThat(result.hours("weekly_overtime", MONDAY)).isZero();
        assertThat(result.hours("weekly_overtime", MONDAY.plusWeeks(1))).isEqualTo(4);
    }

    @Test
    void helperRulesMarkedAsNotOutputAreLeftOutOfTheResult() {
        var result = evaluate(RULES, week(MONDAY, 9, 9, 8, 8, 8, 4, 0));

        assertThat(result.hasAny("attendance")).isFalse();
        assertThat(result.hasAny("weekly_attendance")).isFalse();
        assertThat(result.hasAny("weekly_daily_overtime")).isFalse();
        assertThat(result.hasAny("weekly_overtime")).isTrue();
    }
}
