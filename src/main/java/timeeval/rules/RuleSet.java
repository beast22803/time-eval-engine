package timeeval.rules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import timeeval.engine.Period;

/**
 * A validated collection of rules. Rules may be listed in any order; they are evaluated so that
 * every rule runs after the rules it depends on.
 */
public final class RuleSet {

    private final List<Rule> rules;
    private final List<Rule> evaluationOrder;

    public RuleSet(List<Rule> rules) {
        if (rules.isEmpty()) {
            throw new ConfigException("Configuration contains no rules");
        }
        Map<String, Rule> byName = new LinkedHashMap<>();
        for (Rule rule : rules) {
            if (byName.put(rule.name(), rule) != null) {
                throw new ConfigException("Wage name '" + rule.name() + "' is used by more than one rule");
            }
        }
        for (Rule rule : rules) {
            for (String dependency : rule.dependencies()) {
                if (!byName.containsKey(dependency)) {
                    throw new ConfigException("Rule '" + rule.name() + "' refers to unknown wage '" + dependency + "'");
                }
            }
        }
        this.rules = List.copyOf(rules);
        this.evaluationOrder = sortByDependencies(byName);

        Map<String, Period> periods = new HashMap<>();
        for (Rule rule : evaluationOrder) {
            periods.put(rule.name(), rule.period(periods::get));
        }
    }

    private static List<Rule> sortByDependencies(Map<String, Rule> byName) {
        List<Rule> ordered = new ArrayList<>();
        Set<String> done = new HashSet<>();
        for (String name : byName.keySet()) {
            visit(name, byName, done, new ArrayList<>(), ordered);
        }
        return List.copyOf(ordered);
    }

    private static void visit(String name, Map<String, Rule> byName, Set<String> done,
                              List<String> path, List<Rule> ordered) {
        if (done.contains(name)) {
            return;
        }
        if (path.contains(name)) {
            List<String> cycle = new ArrayList<>(path.subList(path.indexOf(name), path.size()));
            cycle.add(name);
            throw new ConfigException("Rules depend on each other in a circle: " + String.join(" -> ", cycle));
        }
        path.add(name);
        Rule rule = byName.get(name);
        for (String dependency : rule.dependencies()) {
            visit(dependency, byName, done, path, ordered);
        }
        path.remove(path.size() - 1);
        done.add(name);
        ordered.add(rule);
    }

    /** Rules in the order they were configured; this is the order wages are reported in. */
    public List<Rule> rules() {
        return rules;
    }

    /** Rules ordered so that dependencies come first. */
    public List<Rule> evaluationOrder() {
        return evaluationOrder;
    }
}
