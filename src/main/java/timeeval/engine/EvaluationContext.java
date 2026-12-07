package timeeval.engine;

import java.util.Map;
import timeeval.model.EvaluationInput;

/** What a rule can see while it is evaluated: the input and the results of the rules it depends on. */
public final class EvaluationContext {

    private final EvaluationInput input;
    private final Map<String, Series> results;

    EvaluationContext(EvaluationInput input, Map<String, Series> results) {
        this.input = input;
        this.results = results;
    }

    public EvaluationInput input() {
        return input;
    }

    public Series series(String ruleName) {
        return results.get(ruleName);
    }
}
