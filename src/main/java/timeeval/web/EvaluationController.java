package timeeval.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import timeeval.config.InputLoader;
import timeeval.config.RuleConfigLoader;
import timeeval.engine.Engine;
import timeeval.model.EvaluationInput;
import timeeval.model.InputException;
import timeeval.rules.RuleSet;

/**
 * POST /evaluate takes one JSON object with "days", "attendance" and "rules" and returns the wages.
 * The body is handed to the same loaders the command line uses, so both entry points
 * accept the same format and report the same errors.
 */
@RestController
public class EvaluationController {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final Engine engine = new Engine();

    @PostMapping(path = "/evaluate", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public List<WageResponse> evaluate(@RequestBody String body) {
        ObjectNode request = parse(body);

        ObjectNode rulesPart = JSON.createObjectNode();
        rulesPart.set("rules", request.get("rules"));
        ObjectNode inputPart = request.deepCopy();
        inputPart.remove("rules");

        RuleSet rules = RuleConfigLoader.parse(rulesPart.toString());
        EvaluationInput input = InputLoader.parse(inputPart.toString());
        return engine.evaluate(rules, input).stream().map(WageResponse::from).toList();
    }

    private static ObjectNode parse(String body) {
        JsonNode root;
        try {
            root = JSON.readTree(body);
        } catch (JsonProcessingException e) {
            throw new InputException("Request body is not valid JSON");
        }
        if (root == null || !root.isObject()) {
            throw new InputException("Request body must be a JSON object with 'days', 'attendance' and 'rules'");
        }
        return (ObjectNode) root;
    }
}
