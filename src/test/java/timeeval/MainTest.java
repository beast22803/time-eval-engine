package timeeval;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import timeeval.cli.Main;

/** End to end: the command line with the example files shipped in the examples folder. */
class MainTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        return Main.run(args, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    private String line(String startsWith, String contains) {
        return out.toString(StandardCharsets.UTF_8).lines()
                .filter(l -> l.startsWith(startsWith + " ") && l.contains(contains))
                .findFirst().orElseThrow(() -> new AssertionError("No line for " + startsWith + " / " + contains + " in:\n" + out));
    }

    @Test
    void exampleAFromTheAssignment() {
        int exit = run("examples/input-example-a.json", "examples/rules-scenario5.yaml");

        assertThat(exit).isZero();
        assertThat(line("daily_overtime", "2026-01-05")).endsWith("2h 00m");
        assertThat(line("daily_overtime", "2026-01-06")).endsWith("2h 00m");
        assertThat(line("weekly_attendance", "week of 2026-01-05")).endsWith("42h 00m");
        assertThat(line("weekly_overtime_before_offset", "week of")).endsWith("2h 00m");
        assertThat(line("weekly_overtime", "week of")).endsWith("0h 00m");
    }

    @Test
    void exampleBFromTheAssignment() {
        int exit = run("examples/input-example-b.json", "examples/rules-scenario5.yaml");

        assertThat(exit).isZero();
        assertThat(line("weekly_attendance", "week of 2026-01-05")).endsWith("46h 00m");
        assertThat(line("weekly_daily_overtime", "week of")).endsWith("2h 00m");
        assertThat(line("weekly_overtime_before_offset", "week of")).endsWith("6h 00m");
        assertThat(line("weekly_overtime", "week of")).endsWith("4h 00m");
    }

    @Test
    void mixedWeekCoversAllScenariosWithTheGeneralRuleFile() {
        int exit = run("examples/input-mixed-week.json", "examples/rules.yaml");

        assertThat(exit).isZero();
        // Scenario 1: two intervals with a break in between.
        assertThat(line("attendance", "2026-03-30")).endsWith("8h 00m");
        // Scenario 2: 10 h worked against 8 h expected.
        assertThat(line("daily_overtime", "2026-03-31")).endsWith("2h 00m");
        assertThat(line("daily_overtime", "2026-04-01")).endsWith("0h 00m");
        // Scenario 3: 07:30-09:00 and 17:30-18:15 are outside the 09:00-17:30 window.
        assertThat(line("outside_window", "2026-03-31")).endsWith("2h 15m");
        // Scenario 4: Good Friday, Easter Sunday (holiday wins) and an ordinary Sunday.
        assertThat(line("holiday_work", "2026-04-03")).endsWith("4h 00m");
        assertThat(line("holiday_work", "2026-04-05")).endsWith("3h 00m");
        assertThat(line("sunday_work", "2026-04-12")).endsWith("2h 30m");
        assertThat(out.toString(StandardCharsets.UTF_8)).doesNotContain("sunday_work    2026-04-05");
        // Aggregation: the week spans March and April.
        assertThat(line("weekly_attendance", "week of 2026-03-30")).endsWith("39h 00m");
        assertThat(line("monthly_attendance", "month 2026-03")).endsWith("18h 00m");
        assertThat(line("monthly_attendance", "month 2026-04")).endsWith("23h 30m");
        // Scenario 5: 39 h worked against 32 h expected = 7 h, minus 2+1+4+3 h daily overtime.
        assertThat(line("weekly_overtime", "week of 2026-03-30")).endsWith("0h 00m");
    }

    @Test
    void jsonOutputCanBeRequested() {
        int exit = run("examples/input-example-b.json", "examples/rules-scenario5.yaml", "--json");

        assertThat(exit).isZero();
        assertThat(out.toString(StandardCharsets.UTF_8))
                .contains("\"name\" : \"weekly_overtime\"")
                .contains("\"period\" : \"WEEK\"")
                .contains("\"minutes\" : 240");
    }

    @Test
    void missingArgumentsPrintTheUsage() {
        assertThat(run("only-one-file.json")).isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("Usage:");
    }

    @Test
    void missingFileIsReportedWithoutAStackTrace() {
        assertThat(run("does-not-exist.json", "examples/rules.yaml")).isEqualTo(1);
        assertThat(err.toString(StandardCharsets.UTF_8)).startsWith("Error: Cannot read input file");
    }

    @Test
    void invalidRuleFileIsReportedWithoutAStackTrace() {
        assertThat(run("examples/input-example-a.json", "pom.xml")).isEqualTo(1);
        assertThat(err.toString(StandardCharsets.UTF_8).strip())
                .isEqualTo("Error: Rule configuration cannot be read: expected a top-level 'rules' list");
    }
}
