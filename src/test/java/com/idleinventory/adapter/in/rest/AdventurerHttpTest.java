package com.idleinventory.adapter.in.rest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AdventurerHttpTest {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void createsAndRetrievesAdventurerAcrossRequests() throws Exception {
        var id = UUID.randomUUID();
        var created = post(payload(id, "Ada"), "application/json");

        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/json");
        assertThat(created.headers().firstValue("Location")).contains("/api/adventurers/" + id);
        var body = json.readTree(created.body());
        assertThat(body.size()).isEqualTo(2);
        assertThat(body.get("id").asText()).isEqualTo(id.toString());
        assertThat(body.get("name").asText()).isEqualTo("Ada");

        var loaded = get(created.headers().firstValue("Location").orElseThrow());
        assertThat(loaded.statusCode()).isEqualTo(200);
        assertThat(json.readTree(loaded.body())).isEqualTo(body);
    }

    @Test
    void duplicateDoesNotReplaceOriginal() throws Exception {
        var id = UUID.randomUUID();
        assertThat(post(payload(id, "Ada"), "application/json").statusCode()).isEqualTo(201);

        assertProblem(post(payload(id, "Replacement"), "application/json"), 409);

        assertThat(json.readTree(get("/api/adventurers/" + id).body()).get("name").asText()).isEqualTo("Ada");
    }

    @Test
    void missingAdventurerReturnsNotFound() throws Exception {
        assertProblem(get("/api/adventurers/" + UUID.randomUUID()), 404);
    }

    @Test
    void invalidPathUuidReturnsBadRequest() throws Exception {
        assertProblem(get("/api/adventurers/not-a-uuid"), 400);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "", "{", "[]", "{\"id\":\"invalid\",\"name\":\"Ada\"}",
            "{\"name\":\"Ada\"}", "{\"id\":null,\"name\":\"Ada\"}"})
    void rejectsMalformedOrMissingInput(String body) throws Exception {
        assertProblem(post(body, "application/json"), 400);
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "\"\"", "\" \"", "\"\\t\\n\""})
    void invalidNamesDoNotReserveId(String name) throws Exception {
        var id = UUID.randomUUID();
        assertProblem(post("{\"id\":\"" + id + "\",\"name\":" + name + "}", "application/json"), 400);
        assertProblem(get("/api/adventurers/" + id), 404);
        assertThat(post(payload(id, "Ada"), "application/json").statusCode()).isEqualTo(201);
    }

    @Test
    void missingNameDoesNotRegisterAdventurer() throws Exception {
        var id = UUID.randomUUID();
        assertProblem(post("{\"id\":\"" + id + "\"}", "application/json"), 400);
        assertProblem(get("/api/adventurers/" + id), 404);
    }

    @Test
    void invalidRequestDoesNotAlterExistingAdventurer() throws Exception {
        var id = UUID.randomUUID();
        post(payload(id, "Ada"), "application/json");
        assertProblem(post(payload(id, " "), "application/json"), 400);
        assertThat(json.readTree(get("/api/adventurers/" + id).body()).get("name").asText()).isEqualTo("Ada");
    }

    @Test
    void unsupportedContentTypeDoesNotRegisterAdventurer() throws Exception {
        var id = UUID.randomUUID();
        assertProblem(post(payload(id, "Ada"), "text/plain"), 415);
        assertProblem(get("/api/adventurers/" + id), 404);
    }

    private HttpResponse<String> post(String body, String contentType) throws Exception {
        return client.send(HttpRequest.newBuilder(base("/api/adventurers"))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(base(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI base(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String payload(UUID id, String name) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\"}";
    }

    private void assertProblem(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
        var problem = json.readTree(response.body());
        assertThat(problem.size()).isEqualTo(5);
        assertThat(problem.get("type").asText()).isEqualTo("urn:idleinventory:problem:http-" + status);
        assertThat(problem.get("title").asText()).isNotBlank();
        assertThat(problem.get("status").asInt()).isEqualTo(status);
        assertThat(problem.get("detail").asText()).isNotBlank();
        assertThat(problem.get("instance").asText()).startsWith("urn:uuid:");
        assertThat(response.body()).doesNotContain("java.", "com.idleinventory", "stackTrace");
    }
}
