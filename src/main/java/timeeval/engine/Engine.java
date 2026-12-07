package timeeval.engine;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import timeeval.model.EvaluationInput;
import timeeval.rules.Rule;
import timeeval.rules.RuleSet;

/** Runs a set of rules over the input and collects the wages. */
public final class Engine {

    public List<Wage> evaluate(RuleSet rules, EvaluationInput input) {
        Map<String, Series> results = new HashMap<>();
        EvaluationContext context = new EvaluationContext(input, results);
        for (Rule rule : rules.evaluationOrder()) {
            results.put(rule.name(), rule.evaluate(context));
        }

        List<Wage> wages = new ArrayList<>();
        for (Rule rule : rules.rules()) {
            if (!rule.output()) {
                continue;
            }
            Series series = results.get(rule.name());
            series.minutes().forEach((start, minutes) ->
                    wages.add(new Wage(rule.name(), series.period(), start, Duration.ofMinutes(minutes))));
        }
        return wages;
    }
}
