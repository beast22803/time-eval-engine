package timeeval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static timeeval.TestSupport.MONDAY;
import static timeeval.TestSupport.evaluate;
import static timeeval.TestSupport.week;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import timeeval.config.Durations;
import timeeval.config.RuleConfigLoader;
import timeeval.rules.ConfigException;

/** The rule file: what is accepted, and that mistakes are reported clearly before any data is evaluated. */
class RuleConfigTest {

    private static void assertRejected(String yaml, String... expectedInMessage) {
        assertThatThrownBy(() -> RuleConfigLoader.parse(yaml))
                .isInstanceOf(ConfigException.class)
                .hasMessageContainingAll(expectedInMessage);
    }

    @Test
    void rulesMayBeListedInAnyOrder() {
        String rules = """
                rules:
                  - { name: daily_overtime, type: excess, source: attendance, threshold: expected }
                  - { name: attendance, type: attendance }
                """;

        var result = evaluate(rules, week(MONDAY, 10, 0, 0, 0, 0, 0, 0));

        assertThat(result.hours("daily_overtime", MONDAY)).isEqualTo(2);
        assertThat(result.wages().get(0).name()).as("reported in file order").isEqualTo("daily_overtime");
    }

    @Test
    void jsonIsAcceptedAsWellAsYaml() {
        String rules = """
                { "rules": [ { "name": "attendance", "type": "attendance" } ] }
                """;

        assertThat(evaluate(rules, week(MONDAY, 8, 0, 0, 0, 0, 0, 0)).hours("attendance", MONDAY)).isEqualTo(8);
    }

    @Test
    void weekdaysAndKeywordsAreNotCaseSensitive() {
        String rules = """
                rules:
                  - name: sunday_work
                    type: Attendance
                    scope: ALL
                    when: { weekdays: [sun] }
                """;

        var result = evaluate(rules, week(MONDAY, 0, 0, 0, 0, 0, 0, 3));

        assertThat(result.hours("sunday_work", MONDAY.plusDays(6))).isEqualTo(3);
    }

    @Test
    void durationsCanBeWrittenInSeveralWays() {
        assertThat(Durations.parse("8h")).isEqualTo(Duration.ofHours(8));
        assertThat(Durations.parse("7h30m")).isEqualTo(Duration.ofMinutes(450));
        assertThat(Durations.parse("7h 30m")).isEqualTo(Duration.ofMinutes(450));
        assertThat(Durations.parse("45m")).isEqualTo(Duration.ofMinutes(45));
        assertThat(Durations.parse("PT40H")).isEqualTo(Duration.ofHours(40));
        assertThat(Durations.parse("0h")).isEqualTo(Duration.ZERO);
    }

    @Test
    void emptyConfigurationIsRejected() {
        assertRejected("rules: []", "no rules");
        assertRejected("{}", "no rules");
    }

    @Test
    void brokenYamlIsRejected() {
        assertRejected("rules: [ { name: a", "cannot be read");
    }

    @Test
    void unknownSettingIsRejected() {
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance, treshold: 8h }
                """, "cannot be read", "treshold");
    }

    @Test
    void ruleWithoutNameIsRejected() {
        assertRejected("""
                rules:
                  - { type: attendance }
                """, "Rule number 1", "no name");
    }

    @Test
    void ruleWithoutTypeIsRejected() {
        assertRejected("""
                rules:
                  - { name: attendance }
                """, "'attendance'", "no type");
    }

    @Test
    void unknownRuleTypeIsRejected() {
        assertRejected("""
                rules:
                  - { name: attendance, type: multiply }
                """, "unknown type 'multiply'");
    }

    @Test
    void duplicateWageNameIsRejected() {
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance }
                  - { name: attendance, type: attendance, scope: outside_window }
                """, "'attendance'", "more than one rule");
    }

    @Test
    void referenceToAnUnknownWageIsRejected() {
        assertRejected("""
                rules:
                  - { name: overtime, type: excess, source: atendance, threshold: 8h }
                """, "'overtime'", "unknown wage 'atendance'");
    }

    @Test
    void circularReferencesAreRejected() {
        assertRejected("""
                rules:
                  - { name: a, type: subtract, left: b, right: b }
                  - { name: b, type: excess, source: a, threshold: 1h }
                """, "circle", "a -> b -> a");
    }

    @Test
    void ruleReferringToItselfIsRejected() {
        assertRejected("""
                rules:
                  - { name: a, type: excess, source: a, threshold: 1h }
                """, "circle", "a -> a");
    }

    @Test
    void missingRequiredSettingIsRejected() {
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance }
                  - { name: weekly, type: sum, source: attendance }
                """, "'weekly'", "needs 'period'");
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance }
                  - { name: overtime, type: excess, source: attendance }
                """, "'overtime'", "needs 'threshold'");
    }

    @Test
    void settingThatDoesNotBelongToTheRuleTypeIsRejected() {
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance, period: week }
                """, "'period' is not used by type 'attendance'");
    }

    @Test
    void invalidValuesAreRejected() {
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance, scope: nearby }
                """, "unknown scope 'nearby'");
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance }
                  - { name: overtime, type: excess, source: attendance, threshold: eight }
                """, "'overtime'", "not a valid duration");
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance }
                  - { name: total, type: sum, source: attendance, period: year }
                """, "'total'", "week or month");
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance, when: { weekdays: [FUNDAY] } }
                """, "'attendance'", "not a weekday");
    }

    @Test
    void subtractingWagesOfDifferentPeriodsIsRejected() {
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance }
                  - { name: weekly, type: sum, source: attendance, period: week }
                  - { name: wrong, type: subtract, left: weekly, right: attendance }
                """, "'wrong'", "per day", "per week");
    }

    @Test
    void summingAWeeklyWagePerMonthIsRejected() {
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance }
                  - { name: weekly, type: sum, source: attendance, period: week }
                  - { name: monthly, type: sum, source: weekly, period: month }
                """, "'monthly'", "only sum a daily wage");
    }

    @Test
    void dayConditionOnAWeeklyWageIsRejected() {
        assertRejected("""
                rules:
                  - { name: attendance, type: attendance }
                  - { name: weekly, type: sum, source: attendance, period: week }
                  - { name: overtime, type: excess, source: weekly, threshold: 40h, when: { weekdays: [MON] } }
                """, "'overtime'", "'when' selects days");
    }
}
