package timeeval.rules;

import java.util.List;
import java.util.function.Function;
import timeeval.engine.EvaluationContext;
import timeeval.engine.Period;
import timeeval.engine.Series;

/** One configured calculation. It produces one named wage, per day, week or month. */
public interface Rule {

    /** The name of the wage this rule produces; other rules refer to it by this name. */
    String name();

    /** Whether the wage appears in the result, or is only a helper for other rules. */
    boolean output();

    /** Names of the rules whose results this rule reads. */
    List<String> dependencies();

    /**
     * Works out which period this rule produces, given the periods of its dependencies.
     * Called once when the configuration is loaded, so mistakes are reported before any data is evaluated.
     */
    Period period(Function<String, Period> periodOf);

    Series evaluate(EvaluationContext context);
}
