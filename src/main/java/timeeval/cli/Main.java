package timeeval.cli;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import timeeval.config.InputLoader;
import timeeval.config.RuleConfigLoader;
import timeeval.engine.Engine;
import timeeval.engine.Wage;
import timeeval.model.EvaluationInput;
import timeeval.model.InputException;
import timeeval.rules.ConfigException;
import timeeval.rules.RuleSet;
import timeeval.web.TimeEvalApplication;

/**
 * Entry point. With two files it evaluates them and prints the wages, without starting Spring.
 * With --serve it starts the Spring Boot REST application instead.
 */
public final class Main {

    private static final String USAGE = """
            Usage: java -jar time-eval.jar <input.json> <rules.yaml> [--json]
                   java -jar time-eval.jar --serve [port]""";

    private Main() {}

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--serve")) {
            String[] springArgs = args.length > 1 ? new String[] {"--server.port=" + args[1]} : new String[0];
            SpringApplication.run(TimeEvalApplication.class, springArgs);
            return;
        }
        System.exit(run(args, System.out, System.err));
    }

    /** Runs the program and returns the exit code: 0 on success, 1 on bad input or rules, 2 on bad arguments. */
    public static int run(String[] args, PrintStream out, PrintStream err) {
        List<String> files = new ArrayList<>();
        boolean json = false;
        for (String arg : args) {
            if (arg.equals("--json")) {
                json = true;
            } else if (arg.startsWith("--")) {
                err.println("Unknown option " + arg);
                err.println(USAGE);
                return 2;
            } else {
                files.add(arg);
            }
        }
        if (files.size() != 2) {
            err.println(USAGE);
            return 2;
        }
        try {
            EvaluationInput input = InputLoader.load(Path.of(files.get(0)));
            RuleSet rules = RuleConfigLoader.load(Path.of(files.get(1)));
            List<Wage> wages = new Engine().evaluate(rules, input);
            out.print(json ? toJson(wages) : toTable(wages));
            return 0;
        } catch (InputException | ConfigException e) {
            err.println("Error: " + e.getMessage());
            return 1;
        }
    }

    static String toTable(List<Wage> wages) {
        int nameWidth = Math.max(4, wages.stream().mapToInt(w -> w.name().length()).max().orElse(4));
        String format = "%-" + nameWidth + "s  %-22s  %8s%n";
        StringBuilder table = new StringBuilder(String.format(format, "WAGE", "PERIOD", "DURATION"));
        for (Wage wage : wages) {
            table.append(String.format(format, wage.name(), describePeriod(wage), describe(wage.duration())));
        }
        return table.toString();
    }

    private static String describePeriod(Wage wage) {
        return switch (wage.period()) {
            case DAY -> wage.periodStart() + " "
                    + wage.periodStart().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            case WEEK -> "week of " + wage.periodStart();
            case MONTH -> "month " + wage.periodStart().toString().substring(0, 7);
        };
    }

    private static String describe(Duration duration) {
        return String.format("%dh %02dm", duration.toHours(), duration.toMinutesPart());
    }

    static String toJson(List<Wage> wages) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Wage wage : wages) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", wage.name());
            row.put("period", wage.period().name());
            row.put("periodStart", wage.periodStart().toString());
            row.put("minutes", wage.duration().toMinutes());
            rows.add(row);
        }
        try {
            return new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT).writeValueAsString(rows)
                    + System.lineSeparator();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
