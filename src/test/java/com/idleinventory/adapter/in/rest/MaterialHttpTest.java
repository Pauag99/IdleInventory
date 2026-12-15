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
class MaterialHttpTest {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void createsAdventurerAndManagesMaterialsAcrossRequests() throws Exception {
        var id = createAdventurer();
        assertMaterial(get(path(id, "ORE")), id, "ORE", 0);
        assertMaterial(post(path(id, "ORE") + "/entries", "{\"amount\":5}"), id, "ORE", 5);
        assertMaterial(get(path(id, "ORE")), id, "ORE", 5);
        assertMaterial(post(path(id, "ORE") + "/consumptions", "{\"amount\":3}"), id, "ORE", 2);
        assertMaterial(get(path(id, "ORE")), id, "ORE", 2);
        assertMaterial(post(path(id, "ORE") + "/consumptions", "{\"amount\":2}"), id, "ORE", 0);
        assertMaterial(get(path(id, "ORE")), id, "ORE", 0);
    }

    @Test
    void materialsAdventurersAndExactCodesRemainIndependent() throws Exception {
        var first = createAdventurer();
        var second = createAdventurer();
        post(path(first, "ORE") + "/entries", "{\"amount\":5}");
        post(path(first, "WOOD") + "/entries", "{\"amount\":7}");
        post(path(second, "ORE") + "/entries", "{\"amount\":9}");
        post(path(first, "ore") + "/entries", "{\"amount\":2}");
        post(path(first, "%20ORE%20") + "/entries", "{\"amount\":4}");
        post(path(first, "ORE") + "/consumptions", "{\"amount\":3}");

        assertMaterial(get(path(first, "ORE")), first, "ORE", 2);
        assertMaterial(get(path(first, "WOOD")), first, "WOOD", 7);
        assertMaterial(get(path(second, "ORE")), second, "ORE", 9);
        assertMaterial(get(path(first, "ore")), first, "ore", 2);
        assertMaterial(get(path(first, "%20ORE%20")), first, " ORE ", 4);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "", "{", "[]", "{\"amount\":null}", "{\"amount\":0}",
            "{\"amount\":-1}", "{\"amount\":-2147483648}", "{\"amount\":1.5}", "{\"amount\":1.0}",
            "{\"amount\":1e0}", "{\"amount\":2147483648}", "{\"amount\":-2147483649}",
            "{\"amount\":\"5\"}", "{\"amount\":true}", "{\"amount\":[]}", "{\"amount\":{}}"})
    void invalidAmountsAndBodiesNeverChangeStock(String body) throws Exception {
        var id = createAdventurer();
        post(path(id, "ORE") + "/entries", "{\"amount\":5}");
        for (var operation : new String[]{"entries", "consumptions"}) {
            assertProblem(post(path(id, "ORE") + "/" + operation, body), 400);
            assertMaterial(get(path(id, "ORE")), id, "ORE", 5);
        }
    }

    @Test
    void insufficientStockAndOverflowReturnConflictWithoutChangingStock() throws Exception {
        var id = createAdventurer();
        post(path(id, "ORE") + "/entries", "{\"amount\":5}");
        post(path(id, "WOOD") + "/entries", "{\"amount\":2147483647}");

        assertProblem(post(path(id, "ORE") + "/consumptions", "{\"amount\":6}"), 409);
        assertProblem(post(path(id, "WOOD") + "/entries", "{\"amount\":1}"), 409);
        assertProblem(post(path(id, "STONE") + "/consumptions", "{\"amount\":1}"), 409);

        assertMaterial(get(path(id, "ORE")), id, "ORE", 5);
        assertMaterial(get(path(id, "WOOD")), id, "WOOD", Integer.MAX_VALUE);
        assertMaterial(get(path(id, "STONE")), id, "STONE", 0);
    }

    @Test
    void unknownAdventurerReturnsNotFoundForEveryOperation() throws Exception {
        var id = UUID.randomUUID();
        assertProblem(get(path(id, "ORE")), 404);
        assertProblem(post(path(id, "ORE") + "/entries", "{\"amount\":1}"), 404);
        assertProblem(post(path(id, "ORE") + "/consumptions", "{\"amount\":1}"), 404);
    }

    @Test
    void invalidUuidReturnsBadRequestForEveryOperation() throws Exception {
        var path = "/api/adventurers/invalid/materials/ORE";
        assertProblem(get(path), 400);
        assertProblem(post(path + "/entries", "{\"amount\":1}"), 400);
        assertProblem(post(path + "/consumptions", "{\"amount\":1}"), 400);
    }

    @Test
    void blankCodeReturnsBadRequestWithoutChangingStock() throws Exception {
        var id = createAdventurer();
        post(path(id, "ORE") + "/entries", "{\"amount\":5}");
        assertProblem(get(path(id, "%20")), 400);
        assertProblem(post(path(id, "%20") + "/entries", "{\"amount\":1}"), 400);
        assertProblem(post(path(id, "%20") + "/consumptions", "{\"amount\":1}"), 400);
        assertMaterial(get(path(id, "ORE")), id, "ORE", 5);
    }

    @Test
    void unsupportedContentTypeDoesNotChangeStock() throws Exception {
        var id = createAdventurer();
        post(path(id, "ORE") + "/entries", "{\"amount\":5}");
        for (var operation : new String[]{"entries", "consumptions"}) {
            assertProblem(send("POST", path(id, "ORE") + "/" + operation, "{\"amount\":1}", "text/plain"), 415);
        }
        assertMaterial(get(path(id, "ORE")), id, "ORE", 5);
    }

    @Test
    void repeatedPostsApplyEachMovementAgain() throws Exception {
        var id = createAdventurer();
        post(path(id, "ORE") + "/entries", "{\"amount\":5}");
        assertMaterial(post(path(id, "ORE") + "/entries", "{\"amount\":5}"), id, "ORE", 10);
        post(path(id, "ORE") + "/consumptions", "{\"amount\":2}");
        assertMaterial(post(path(id, "ORE") + "/consumptions", "{\"amount\":2}"), id, "ORE", 6);
    }

    private UUID createAdventurer() throws Exception {
        var id = UUID.randomUUID();
        var response = post("/api/adventurers", "{\"id\":\"" + id + "\",\"name\":\"Ada\"}");
        assertThat(response.statusCode()).isEqualTo(201);
        return id;
    }

    private static String path(UUID id, String code) {
        return "/api/adventurers/" + id + "/materials/" + code;
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send("GET", path, "", "application/json");
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return send("POST", path, body, "application/json");
    }

    private HttpResponse<String> send(String method, String path, String body, String type) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Idempotency-Key", UUID.randomUUID().toString()).header("Content-Type", type)
                .method(method, HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void assertMaterial(HttpResponse<String> response, UUID id, String code, int quantity) {
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/json");
        var body = json.readTree(response.body());
        assertThat(body.size()).isEqualTo(3);
        assertThat(body.get("adventurerId").asText()).isEqualTo(id.toString());
        assertThat(body.get("materialCode").asText()).isEqualTo(code);
        assertThat(body.get("quantity").asInt()).isEqualTo(quantity);
    }

    private void assertProblem(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
        var body = json.readTree(response.body());
        assertThat(body.size()).isEqualTo(5);
        assertThat(body.get("type").asText()).isEqualTo("urn:idleinventory:problem:http-" + status);
        assertThat(body.get("title").asText()).isNotBlank();
        assertThat(body.get("status").asInt()).isEqualTo(status);
        assertThat(body.get("detail").asText()).isNotBlank();
        assertThat(body.get("instance").asText()).startsWith("urn:uuid:");
        assertThat(response.body()).doesNotContain("java.", "com.idleinventory", "stackTrace");
    }
}
