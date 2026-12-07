package timeeval.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import timeeval.engine.Period;
import timeeval.rules.AttendanceRule;
import timeeval.rules.ConfigException;
import timeeval.rules.DayCondition;
import timeeval.rules.ExcessRule;
import timeeval.rules.Rule;
import timeeval.rules.RuleSet;
import timeeval.rules.SubtractRule;
import timeeval.rules.SumRule;

/**
 * Turns a YAML (or JSON) rule file into a validated {@link RuleSet}.
 * This is the only place that knows the file format; adding a rule type means adding one case here.
 */
public final class RuleConfigLoader {

    /** Which optional settings each rule type accepts, and which of them it requires. */
    private static final Map<String, Set<String>> ALLOWED = Map.of(
            "attendance", Set.of("scope", "when"),
            "excess", Set.of("source", "threshold", "when"),
            "sum", Set.of("source", "period", "when"),
            "subtract", Set.of("left", "right"));
    private static final Map<String, Set<String>> REQUIRED = Map.of(
            "attendance", Set.of(),
            "excess", Set.of("source", "threshold"),
            "sum", Set.of("source", "period"),
            "subtract", Set.of("left", "right"));

    private RuleConfigLoader() {}

    record ConfigFile(List<RuleDefinition> rules) {}

    record RuleDefinition(String name, String type, Boolean output, String scope, String source,
                          String threshold, String period, String left, String right, WhenDefinition when) {

        Map<String, Object> settings() {
            Map<String, Object> settings = new LinkedHashMap<>();
            settings.put("scope", scope);
            settings.put("source", source);
            settings.put("threshold", threshold);
            settings.put("period", period);
            settings.put("left", left);
            settings.put("right", right);
            settings.put("when", when);
            settings.values().removeIf(v -> v == null);
            return settings;
        }
    }

    record WhenDefinition(List<String> weekdays, Boolean publicHoliday) {}

    public static RuleSet load(Path file) {
        try {
            return parse(Files.readString(file));
        } catch (IOException e) {
            throw new ConfigException("Cannot read rule file " + file + ": " + e.getMessage());
        }
    }

    public static RuleSet parse(String yaml) {
        ConfigFile file;
        try {
            file = StructuredText.read(yaml, ConfigFile.class, "a top-level 'rules' list");
        } catch (IllegalArgumentException e) {
            throw new ConfigException("Rule configuration cannot be read: " + e.getMessage());
        }
        if (file == null || file.rules() == null || file.rules().isEmpty()) {
            throw new ConfigException("Configuration contains no rules (expected a top-level 'rules' list)");
        }
        List<Rule> rules = new ArrayList<>();
        for (int i = 0; i < file.rules().size(); i++) {
            rules.add(toRule(file.rules().get(i), i + 1));
        }
        return new RuleSet(rules);
    }

    private static Rule toRule(RuleDefinition def, int position) {
        if (def == null || isBlank(def.name())) {
            throw new ConfigException("Rule number " + position + " has no name");
        }
        String name = def.name().trim();
        if (isBlank(def.type())) {
            throw new ConfigException("Rule '" + name + "' has no type");
        }
        String type = def.type().trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED.containsKey(type)) {
            throw new ConfigException("Rule '" + name + "' has unknown type '" + def.type()
                    + "' (known types: attendance, excess, sum, subtract)");
        }
        Map<String, Object> settings = def.settings();
        for (String setting : settings.keySet()) {
            if (!ALLOWED.get(type).contains(setting)) {
                throw new ConfigException("Rule '" + name + "': '" + setting + "' is not used by type '" + type + "'");
            }
        }
        for (String setting : REQUIRED.get(type)) {
            if (!settings.containsKey(setting)) {
                throw new ConfigException("Rule '" + name + "' of type '" + type + "' needs '" + setting + "'");
            }
        }

        boolean output = def.output() == null || def.output();
        DayCondition when = toCondition(name, def.when());
        return switch (type) {
            case "attendance" -> new AttendanceRule(name, output, toScope(name, def.scope()), when);
            case "excess" -> new ExcessRule(name, output, def.source().trim(), toThreshold(name, def.threshold()), when);
            case "sum" -> new SumRule(name, output, def.source().trim(), toSumPeriod(name, def.period()), when);
            default -> new SubtractRule(name, output, def.left().trim(), def.right().trim());
        };
    }

    private static AttendanceRule.Scope toScope(String rule, String scope) {
        if (scope == null) {
            return AttendanceRule.Scope.ALL;
        }
        try {
            return AttendanceRule.Scope.valueOf(scope.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ConfigException("Rule '" + rule + "': unknown scope '" + scope
                    + "' (use all, inside_window or outside_window)");
        }
    }

    /** Returns null for "expected", which the excess rule reads as the expected working duration. */
    private static Duration toThreshold(String rule, String threshold) {
        if (threshold.trim().equalsIgnoreCase("expected")) {
            return null;
        }
        try {
            return Durations.parse(threshold);
        } catch (IllegalArgumentException e) {
            throw new ConfigException("Rule '" + rule + "': threshold " + e.getMessage() + ", or 'expected'");
        }
    }

    private static Period toSumPeriod(String rule, String period) {
        String value = period.trim().toUpperCase(Locale.ROOT);
        if (value.equals("WEEK") || value.equals("MONTH")) {
            return Period.valueOf(value);
        }
        throw new ConfigException("Rule '" + rule + "': period must be week or month, not '" + period + "'");
    }

    private static DayCondition toCondition(String rule, WhenDefinition when) {
        if (when == null) {
            return DayCondition.ALWAYS;
        }
        Set<DayOfWeek> weekdays = EnumSet.noneOf(DayOfWeek.class);
        try {
            for (String weekday : when.weekdays() == null ? List.<String>of() : when.weekdays()) {
                weekdays.add(Weekdays.parse(weekday));
            }
        } catch (IllegalArgumentException e) {
            throw new ConfigException("Rule '" + rule + "': " + e.getMessage());
        }
        return new DayCondition(weekdays, when.publicHoliday());
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
