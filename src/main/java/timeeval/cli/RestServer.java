package timeeval.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import timeeval.config.InputLoader;
import timeeval.config.RuleConfigLoader;
import timeeval.engine.Engine;
import timeeval.engine.Wage;
import timeeval.model.InputException;
import timeeval.rules.ConfigException;

/**
 * A thin HTTP wrapper around the engine, using the web server built into the JDK.
 * POST /evaluate takes one JSON object with "days", "attendance" and "rules" and returns the wages.
 */
public final class RestServer {

    private static final ObjectMapper JSON = new ObjectMapper();

    private RestServer() {}

    /** Starts the server on the given port (0 picks a free one) and returns it; call stop(0) to shut it down. */
    public static HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/evaluate", RestServer::handle);
        server.start();
        return server;
    }

    private static void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!exchange.getRequestMethod().equals("POST")) {
                respond(exchange, 405, error("Use POST"));
                return;
            }
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            try {
                respond(exchange, 200, Main.toJson(evaluate(body)));
            } catch (InputException | ConfigException e) {
                respond(exchange, 400, error(e.getMessage()));
            } catch (RuntimeException e) {
                respond(exchange, 500, error("Unexpected error: " + e));
            }
        }
    }

    static List<Wage> evaluate(String body) {
        JsonNode root;
        try {
            root = JSON.readTree(body);
        } catch (IOException e) {
            throw new InputException("Request body is not valid JSON");
        }
        if (root == null || !root.isObject()) {
            throw new InputException("Request body must be a JSON object with 'days', 'attendance' and 'rules'");
        }
        ObjectNode rules = JSON.createObjectNode();
        rules.set("rules", root.get("rules"));
        ObjectNode input = ((ObjectNode) root).deepCopy();
        input.remove("rules");
        return new Engine().evaluate(RuleConfigLoader.parse(rules.toString()), InputLoader.parse(input.toString()));
    }

    private static String error(String message) {
        return JSON.createObjectNode().put("error", message).toString();
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
