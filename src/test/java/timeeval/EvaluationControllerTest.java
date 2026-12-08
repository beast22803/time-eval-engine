package timeeval;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import timeeval.web.TimeEvalApplication;

/** The REST endpoint, tested over real HTTP against the running Spring Boot application. */
@SpringBootTest(classes = TimeEvalApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EvaluationControllerTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final String SCENARIO_5_RULES = """
            [
              { "name": "attendance", "type": "attendance", "output": false },
              { "name": "daily_overtime", "type": "excess", "source": "attendance", "threshold": "8h",
                "when": { "weekdays": ["MON", "TUE", "WED", "THU", "FRI"] } },
              { "name": "weekly_attendance", "type": "sum", "source": "attendance", "period": "week", "output": false },
              { "name": "weekly_before", "type": "excess", "source": "weekly_attendance", "threshold": "40h", "output": false },
              { "name": "weekly_daily", "type": "sum", "source": "daily_overtime", "period": "week", "output": false },
              { "name": "weekly_overtime", "type": "subtract", "left": "weekly_before", "right": "weekly_daily" }
            ]
            """;

    @Value("${local.server.port}")
    private int port;

    private HttpResponse<String> post(String body) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/evaluate"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    /** Builds a request from one of the example input files plus the given rules. */
    private static String requestFor(String inputFile, String rulesJson) throws Exception {
        String input = Files.readString(Path.of(inputFile)).strip();
        return input.substring(0, input.lastIndexOf('}')) + ", \"rules\": " + rulesJson + "}";
    }

    private static long minutes(JsonNode wages, String name, String periodStart) {
        for (JsonNode wage : wages) {
            if (wage.get("name").asText().equals(name) && wage.get("periodStart").asText().equals(periodStart)) {
                return wage.get("minutes").asLong();
            }
        }
        throw new AssertionError("No wage " + name + " for " + periodStart + " in " + wages);
    }

    @Test
    void evaluatesInputAndRulesSentInOneRequest() throws Exception {
        var response = post("""
                {
                  "days": [ { "date": "2026-01-05", "expectedDuration": "8h" } ],
                  "attendance": [ { "date": "2026-01-05", "start": "08:00", "end": "18:30" } ],
                  "rules": [
                    { "name": "attendance", "type": "attendance", "output": false },
                    { "name": "daily_overtime", "type": "excess", "source": "attendance", "threshold": "expected" }
                  ]
                }
                """);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/json"));
        JsonNode wages = JSON.readTree(response.body());
        assertThat(wages).hasSize(1);
        assertThat(wages.get(0).get("name").asText()).isEqualTo("daily_overtime");
        assertThat(wages.get(0).get("period").asText()).isEqualTo("DAY");
        assertThat(minutes(wages, "daily_overtime", "2026-01-05")).isEqualTo(150);
    }

    @Test
    void exampleAFromTheAssignment() throws Exception {
        var response = post(requestFor("examples/input-example-a.json", SCENARIO_5_RULES));

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode wages = JSON.readTree(response.body());
        assertThat(minutes(wages, "daily_overtime", "2026-01-05")).isEqualTo(120);
        assertThat(minutes(wages, "daily_overtime", "2026-01-06")).isEqualTo(120);
        assertThat(minutes(wages, "weekly_overtime", "2026-01-05")).isZero();
    }

    @Test
    void exampleBFromTheAssignment() throws Exception {
        var response = post(requestFor("examples/input-example-b.json", SCENARIO_5_RULES));

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode wages = JSON.readTree(response.body());
        assertThat(minutes(wages, "daily_overtime", "2026-01-05")).isEqualTo(60);
        assertThat(minutes(wages, "daily_overtime", "2026-01-06")).isEqualTo(60);
        assertThat(minutes(wages, "weekly_overtime", "2026-01-05")).isEqualTo(240);
    }

    @Test
    void invalidRulesGiveA400WithTheReason() throws Exception {
        var response = post("""
                { "days": [ { "date": "2026-01-05" } ], "rules": [ { "name": "x", "type": "nonsense" } ] }
                """);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(JSON.readTree(response.body()).get("error").asText()).contains("unknown type 'nonsense'");
    }

    @Test
    void missingRulesGiveA400WithTheReason() throws Exception {
        var response = post("""
                { "days": [ { "date": "2026-01-05" } ] }
                """);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(JSON.readTree(response.body()).get("error").asText()).contains("no rules");
    }

    @Test
    void invalidInputGivesA400WithTheReason() throws Exception {
        var response = post("""
                { "days": [ { "date": "2026-01-05" } ],
                  "attendance": [ { "date": "2026-01-09", "start": "08:00", "end": "09:00" } ],
                  "rules": [ { "name": "attendance", "type": "attendance" } ] }
                """);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(JSON.readTree(response.body()).get("error").asText()).contains("no daily information");
    }

    @Test
    void bodyThatIsNotJsonGivesA400() throws Exception {
        var response = post("hello");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(JSON.readTree(response.body()).get("error").asText()).contains("not valid JSON");
    }

    @Test
    void bodyThatIsNotAnObjectGivesA400() throws Exception {
        assertThat(post("[1, 2, 3]").statusCode()).isEqualTo(400);
    }

    @Test
    void getIsNotAllowed() throws Exception {
        var response = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/evaluate")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(405);
    }
}
