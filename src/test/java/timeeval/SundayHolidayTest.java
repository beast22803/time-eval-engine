package timeeval;

import static org.assertj.core.api.Assertions.assertThat;
import static timeeval.TestSupport.MONDAY;
import static timeeval.TestSupport.day;
import static timeeval.TestSupport.evaluate;
import static timeeval.TestSupport.holiday;
import static timeeval.TestSupport.input;
import static timeeval.TestSupport.interval;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Scenario 4: separate wages for Sunday and public holiday work; a holiday wins over a Sunday. */
class SundayHolidayTest {

    private static final LocalDate SUNDAY = MONDAY.plusDays(6);

    private static final String RULES = """
            rules:
              - name: sunday_work
                type: attendance
                when:
                  weekdays: [SUNDAY]
                  publicHoliday: false
              - name: holiday_work
                type: attendance
                when:
                  publicHoliday: true
            """;

    @Test
    void ordinarySundayGivesOnlyTheSundayWage() {
        var result = evaluate(RULES, input(day(SUNDAY), interval(SUNDAY, "10:00", "15:00")));

        assertThat(result.minutes("sunday_work", SUNDAY)).isEqualTo(300);
        assertThat(result.hasAny("holiday_work")).isFalse();
    }

    @Test
    void holidayOnAWeekdayGivesOnlyTheHolidayWage() {
        var result = evaluate(RULES, input(holiday(MONDAY), interval(MONDAY, "09:00", "13:00")));

        assertThat(result.minutes("holiday_work", MONDAY)).isEqualTo(240);
        assertThat(result.hasAny("sunday_work")).isFalse();
    }

    @Test
    void sundayThatIsAlsoAHolidayGivesOnlyTheHolidayWage() {
        var result = evaluate(RULES, input(holiday(SUNDAY), interval(SUNDAY, "10:00", "15:00")));

        assertThat(result.minutes("holiday_work", SUNDAY)).isEqualTo(300);
        assertThat(result.hasAny("sunday_work")).isFalse();
    }

    @Test
    void ordinaryWeekdayGivesNeitherWage() {
        var result = evaluate(RULES, input(day(MONDAY), interval(MONDAY, "09:00", "17:00")));

        assertThat(result.wages()).isEmpty();
    }

    @Test
    void saturdayIsNotTreatedAsSunday() {
        LocalDate saturday = MONDAY.plusDays(5);

        var result = evaluate(RULES, input(day(saturday), interval(saturday, "09:00", "17:00")));

        assertThat(result.wages()).isEmpty();
    }

    @Test
    void sundayWorkCountsAllIntervalsWithoutGaps() {
        var result = evaluate(RULES, input(day(SUNDAY),
                interval(SUNDAY, "08:00", "10:00"),
                interval(SUNDAY, "14:00", "15:30")));

        assertThat(result.minutes("sunday_work", SUNDAY)).isEqualTo(210);
    }

    @Test
    void holidayWithoutAttendanceReportsZero() {
        var result = evaluate(RULES, input(holiday(MONDAY)));

        assertThat(result.minutes("holiday_work", MONDAY)).isZero();
    }
}
