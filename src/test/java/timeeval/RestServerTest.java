package timeeval;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import timeeval.cli.RestServer;

class RestServerTest {

    private HttpServer server;
    private URI uri;

    @BeforeEach
    void start() throws Exception {
        server = RestServer.start(0);
        uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/evaluate");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private HttpResponse<String> post(String body) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(uri).POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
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
        assertThat(response.body()).contains("\"name\" : \"daily_overtime\"").contains("\"minutes\" : 150")
                .doesNotContain("\"name\" : \"attendance\"");
    }

    @Test
    void invalidRulesGiveA400WithTheReason() throws Exception {
        var response = post("""
                { "days": [ { "date": "2026-01-05" } ], "rules": [ { "name": "x", "type": "nonsense" } ] }
                """);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("unknown type 'nonsense'");
    }

    @Test
    void invalidInputGivesA400WithTheReason() throws Exception {
        var response = post("""
                { "days": [ { "date": "2026-01-05" } ],
                  "attendance": [ { "date": "2026-01-09", "start": "08:00", "end": "09:00" } ],
                  "rules": [ { "name": "attendance", "type": "attendance" } ] }
                """);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("no daily information");
    }

    @Test
    void bodyThatIsNotJsonGivesA400() throws Exception {
        assertThat(post("hello").statusCode()).isEqualTo(400);
    }

    @Test
    void otherMethodsAreRejected() throws Exception {
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(405);
    }
}
