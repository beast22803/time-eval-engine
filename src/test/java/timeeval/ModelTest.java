package timeeval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static timeeval.TestSupport.MONDAY;
import static timeeval.TestSupport.day;
import static timeeval.TestSupport.interval;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import timeeval.engine.Period;
import timeeval.model.EvaluationInput;
import timeeval.model.InputException;
import timeeval.model.TimeWindow;

class ModelTest {

    @Test
    void intervalKnowsItsLengthInMinutes() {
        assertThat(interval(MONDAY, "09:00", "17:30").minutes()).isEqualTo(510);
    }

    @Test
    void intervalEndingBeforeItStartsIsRejected() {
        assertThatThrownBy(() -> interval(MONDAY, "17:00", "09:00"))
                .isInstanceOf(InputException.class)
                .hasMessageContaining("ends before it starts");
    }

    @Test
    void windowEndingBeforeItStartsIsRejected() {
        assertThatThrownBy(() -> new TimeWindow(LocalTime.of(17, 0), LocalTime.of(9, 0)))
                .isInstanceOf(InputException.class);
    }

    @Test
    void attendanceOnADayWithoutDailyInformationIsRejected() {
        assertThatThrownBy(() -> new EvaluationInput(
                List.of(day(MONDAY)), List.of(interval(MONDAY.plusDays(1), "09:00", "10:00"))))
                .isInstanceOf(InputException.class)
                .hasMessageContaining("2026-01-06");
    }

    @Test
    void overlappingIntervalsOnTheSameDayAreRejected() {
        assertThatThrownBy(() -> new EvaluationInput(List.of(day(MONDAY)),
                List.of(interval(MONDAY, "09:00", "12:00"), interval(MONDAY, "11:59", "13:00"))))
                .isInstanceOf(InputException.class)
                .hasMessageContaining("overlap");
    }

    @Test
    void intervalsThatOnlyTouchAreAllowed() {
        EvaluationInput input = new EvaluationInput(List.of(day(MONDAY)),
                List.of(interval(MONDAY, "12:00", "13:00"), interval(MONDAY, "09:00", "12:00")));

        assertThat(input.intervalsOn(MONDAY)).hasSize(2);
    }

    @Test
    void theSameDayGivenTwiceIsRejected() {
        assertThatThrownBy(() -> new EvaluationInput(List.of(day(MONDAY), day(MONDAY)), List.of()))
                .isInstanceOf(InputException.class)
                .hasMessageContaining("more than once");
    }

    @Test
    void inputWithoutAnyDayIsRejected() {
        assertThatThrownBy(() -> new EvaluationInput(List.of(), List.of()))
                .isInstanceOf(InputException.class);
    }

    @Test
    void weeksStartOnMondayAndMonthsOnTheFirst() {
        LocalDate sunday = LocalDate.of(2026, 2, 1);

        assertThat(Period.DAY.startOf(sunday)).isEqualTo(sunday);
        assertThat(Period.WEEK.startOf(sunday)).isEqualTo(LocalDate.of(2026, 1, 26));
        assertThat(Period.WEEK.startOf(MONDAY)).isEqualTo(MONDAY);
        assertThat(Period.MONTH.startOf(sunday)).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(Period.MONTH.startOf(LocalDate.of(2026, 1, 31))).isEqualTo(LocalDate.of(2026, 1, 1));
    }
}
