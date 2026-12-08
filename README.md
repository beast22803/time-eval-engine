# Configurable Time Evaluation Engine

A small Java backend that reads attendance data, applies rules from a configuration file, and
produces **wages**. A wage here is a named duration (for example `daily_overtime = 2h`), not money.

Rules are defined and combined in a YAML file. No Java code changes are needed to add, remove or
re-combine rules.

## Setup

Requirements: Java 21 or newer, Maven 3.9 or newer.

Build and run all tests:

```bash
mvn clean package
```

Run an evaluation from the command line:

```bash
java -jar target/time-eval.jar examples/input-example-b.json examples/rules.yaml
```

Output (shortened):

```
WAGE                           PERIOD                  DURATION
attendance                     2026-01-05 Mon            9h 00m
...
daily_overtime                 2026-01-05 Mon            1h 00m
daily_overtime                 2026-01-06 Tue            1h 00m
...
weekly_attendance              week of 2026-01-05       46h 00m
...
weekly_overtime_before_offset  week of 2026-01-05        6h 00m
weekly_daily_overtime          week of 2026-01-05        2h 00m
weekly_overtime                week of 2026-01-05        4h 00m
```

Add `--json` to get the same result as JSON.

### REST endpoint (Spring Boot)

Start the server (the port is optional and defaults to 8080):

```bash
java -jar target/time-eval.jar --serve 8080
```

Then send `POST http://127.0.0.1:8080/evaluate` with one JSON object holding `days`, `attendance`
and `rules`:

```bash
curl -X POST http://127.0.0.1:8080/evaluate -H 'Content-Type: application/json' -d '{
  "days": [ { "date": "2026-01-05", "expectedDuration": "8h" } ],
  "attendance": [ { "date": "2026-01-05", "start": "08:00", "end": "18:30" } ],
  "rules": [
    { "name": "attendance", "type": "attendance" },
    { "name": "daily_overtime", "type": "excess", "source": "attendance", "threshold": "expected" }
  ]
}'
```

Response:

```json
[
  { "name": "attendance", "period": "DAY", "periodStart": "2026-01-05", "minutes": 630 },
  { "name": "daily_overtime", "period": "DAY", "periodStart": "2026-01-05", "minutes": 150 }
]
```

Invalid input or invalid rules return status 400 with `{ "error": "<reason>" }`. The `rules` list
uses the same settings as the YAML file, written as JSON.

## Example files

| File | What it shows |
|---|---|
| `examples/rules.yaml` | The single rule file. It covers all five scenarios plus weekly and monthly totals, and reproduces the assignment's scenario 5 examples |
| `examples/input-example-a.json` | Example A from the assignment (10, 10, 8, 8, 6, 0, 0) |
| `examples/input-example-b.json` | Example B from the assignment (9, 9, 8, 8, 8, 4, 0) |
| `examples/input-mixed-week.json` | Breaks, early and late work, a holiday on a Friday, a holiday on a Sunday, an ordinary Sunday, and a week that spans two months |

## Input format

```json
{
  "days": [
    { "date": "2026-01-05", "weekday": "MONDAY", "publicHoliday": false,
      "expectedDuration": "8h", "expectedWindow": { "start": "09:00", "end": "17:00" } }
  ],
  "attendance": [
    { "date": "2026-01-05", "start": "08:00", "end": "12:00" },
    { "date": "2026-01-05", "start": "13:00", "end": "18:00" }
  ]
}
```

- `weekday` is optional. If given, it is checked against the date.
- `publicHoliday` defaults to `false`, `expectedDuration` to zero, `expectedWindow` to none.
- Durations can be written as `8h`, `7h30m`, `45m` or `PT8H`.

## Rule configuration

Each rule produces one wage. A rule can read the wage of another rule by its name, so rules are
combined by chaining them. Rules may be listed in any order.

| Type | What it calculates | Settings |
|---|---|---|
| `attendance` | Worked time per day, gaps excluded | `scope`: `all` (default), `inside_window`, `outside_window` |
| `excess` | The part of another wage above a threshold, minimum zero | `source`, `threshold` (a duration, or `expected`) |
| `sum` | Adds a daily wage up per week or month | `source`, `period`: `week` or `month` |
| `subtract` | One wage minus another, minimum zero | `left`, `right` |

Settings available on every rule:

- `name`: the wage name (required, unique).
- `output: false`: hide a rule that is only a stepping stone.
- `when` (daily rules only): limit the rule to certain days, by `weekdays` and/or `publicHoliday`.

### How each scenario is configured

**1. Attendance duration**

```yaml
- { name: attendance, type: attendance }
```

**2. Daily overtime**

```yaml
- { name: daily_overtime, type: excess, source: attendance, threshold: expected,
    when: { weekdays: [MON, TUE, WED, THU, FRI] } }
```

Leave out `when` to count overtime on every day.

**3. Time outside the expected window**

```yaml
- { name: outside_window, type: attendance, scope: outside_window }
```

**4. Sunday and public holiday work** (a day that is both gives only the holiday wage)

```yaml
- name: sunday_work
  type: attendance
  when: { weekdays: [SUNDAY], publicHoliday: false }
- name: holiday_work
  type: attendance
  when: { publicHoliday: true }
```

**5. Daily and weekly overtime reconciled** (shown here with the fixed values from the assignment;
`examples/rules.yaml` uses `threshold: expected`, which gives the same 8 h and 40 h for the example weeks)

```yaml
- { name: daily_overtime, type: excess, source: attendance, threshold: 8h,
    when: { weekdays: [MON, TUE, WED, THU, FRI] } }
- { name: weekly_attendance, type: sum, source: attendance, period: week }
- { name: weekly_overtime_before_offset, type: excess, source: weekly_attendance, threshold: 40h }
- { name: weekly_daily_overtime, type: sum, source: daily_overtime, period: week }
- { name: weekly_overtime, type: subtract,
    left: weekly_overtime_before_offset, right: weekly_daily_overtime }
```

Results for the assignment's examples:

| | Daily overtime | Weekly before offset | Weekly overtime reported |
|---|---|---|---|
| Example A | 4 h | 2 h | 0 h |
| Example B | 2 h | 6 h | 4 h |

Daily overtime is never changed by the reconciliation.

## Design

```
timeeval.model    Interval, TimeWindow, DayInfo, EvaluationInput   plain data plus input validation
timeeval.rules    Rule, the four rule types, DayCondition, RuleSet  the calculations
timeeval.engine   Engine, Period, Series, Wage                      runs rules, collects wages
timeeval.config   RuleConfigLoader, InputLoader                     the only code that knows file formats
timeeval.cli      Main                                              command-line entry point
timeeval.web      EvaluationController, ApiExceptionHandler         Spring Boot REST layer
```

- **Small building blocks instead of one class per scenario.** No Java class knows about "Sunday
  work" or "overtime reconciliation". Those exist only in the configuration, as combinations of
  four generic rule types. This is what makes the rules genuinely configurable.
- **Rules form a dependency graph.** `RuleSet` sorts rules so each one runs after the rules it
  reads, and rejects unknown references and circular references.
- **Configuration mistakes are found when the file is loaded**, before any data is evaluated:
  unknown types and settings, missing settings, duplicate names, mismatched periods. Each error
  names the rule and the problem.
- **Whole minutes as `long`** are used inside the engine, so there is no rounding.
- **The engine has no framework and no file access.** It takes objects and returns objects, which
  keeps it easy to test and to put behind any entry point.
- **Spring Boot is used only for the REST layer.** Only the `timeeval.web` package contains Spring
  code. The controller passes the request to the same loaders and engine the command line uses, so
  both entry points accept the same format and report the same errors. Running the command line
  with two files does not start Spring at all.

To add a new rule type: write one class implementing `Rule`, and add one case in `RuleConfigLoader`.

## Assumptions

- One employee; intervals are within one day and do not overlap (overlaps are rejected with a
  clear message rather than silently merged).
- Times have minute precision; a time with seconds is rejected.
- An interval cannot end at midnight (24:00), because it must stay within one day. The latest end
  is 23:59.
- Weeks run Monday to Sunday. A weekly wage is dated to its Monday, a monthly wage to the first of
  the month.
- Evaluation periods are complete. A week that is only partly present in the input is evaluated on
  the days that are present.
- A week that spans two months stays whole for weekly wages. Monthly wages are built from daily
  values, so each day counts in its own month.
- A rule skipped by `when` produces no wage for that day. A rule that runs and finds nothing
  reports zero. This is why example A reports "0 h weekly overtime".
- A day without an expected window treats all attendance as outside the window.
- With `threshold: expected` on a weekly or monthly wage, the threshold is the sum of the expected
  durations of the days in that period.
- Daily overtime in the example rule file is counted Monday to Friday only, as in the assignment's
  scenario 5 example. Weekend work counts towards weekly overtime instead.
- Scenario 5 is read as: weekly overtime = max(0, weekly excess minus the week's daily overtime).
  This matches both examples in the assignment.

## Trade-offs

- **Four fixed rule types rather than a formula language.** A free expression language would be
  more flexible, but harder to validate and to explain within the time budget. The four types
  cover all scenarios and are easy to extend.
- **`sum` only accepts daily wages.** Summing weekly wages into months is refused, because a week
  can belong to two months and the result would be ambiguous.
- **`when` only applies to daily rules.** A weekly value has no single weekday, so a day condition
  on it is rejected rather than guessed.
- **Results are always floored at zero**, since a wage is a duration. There is no setting to allow
  negative values.
- **YAML for rules, JSON for input.** Both loaders accept either format; the split is only a
  convention in the examples.

## Tests

107 tests, run with `mvn test`. Rule tests go through the real configuration loader, so they test
the configuration and the calculation together.

| Test class | Covers |
|---|---|
| `AttendanceDurationTest` | Scenario 1 |
| `DailyOvertimeTest` | Scenario 2 |
| `OutsideWindowTest` | Scenario 3 |
| `SundayHolidayTest` | Scenario 4 |
| `OvertimeReconciliationTest` | Scenario 5, including examples A and B |
| `AggregationTest` | Weekly and monthly sums, month boundaries |
| `RuleConfigTest` | Accepted formats and every configuration error |
| `ModelTest`, `InputLoaderTest` | Input validation |
| `MainTest` | The command line, end to end with the example files |
| `EvaluationControllerTest` | The REST endpoint over real HTTP against the running Spring Boot application, including examples A and B |

## Not done

- The REST layer has one route, listens on the local machine only (`server.address` in
  `application.properties`) and has no authentication or API documentation page.
- Only one employee per evaluation, as allowed by the assignment.
- Intervals that cross midnight are not supported.
- No rounding rules, breaks deducted automatically, or caps on a wage. Each would be a new rule
  type.
