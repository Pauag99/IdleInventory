package com.idleinventory.adapter.in.rest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MaterialInventoryHttpTest {

    @LocalServerPort
    private int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void newAdventurerReturnsEmptyInventory() throws Exception {
        var id = create();
        var body = inventory(id);
        assertThat(body.get("materials").isArray()).isTrue();
        assertThat(body.get("materials").size()).isZero();
    }

    @Test
    void completeFlowReturnsOrderedPositiveStockAndIndependentInventories() throws Exception {
        var id = create();
        var otherId = create();
        add(id, "WOOD", 7);
        add(id, "ORE", 5);
        add(id, "ORE", 2);
        add(id, "ore", 4);
        add(id, "%20ORE%20", 1);
        add(id, "STONE", 3);
        var consumed = request("POST", path(id) + "/STONE/consumptions", "{\"amount\":3}");
        assertThat(consumed.statusCode()).isEqualTo(200);
        add(otherId, "ORE", 9);

        var snapshot = inventory(id);
        assertThat(snapshot.get("materials")).isEqualTo(json.readTree("""
                [{"materialCode":" ORE ","quantity":1},{"materialCode":"ORE","quantity":7},
                 {"materialCode":"WOOD","quantity":7},{"materialCode":"ore","quantity":4}]
                """));
        assertThat(inventory(id)).isEqualTo(snapshot);
        assertThat(inventory(otherId).get("materials")).isEqualTo(json.readTree("""
                [{"materialCode":"ORE","quantity":9}]
                """));
        add(id, "ORE", 1);
        assertThat(snapshot.get("materials").get(1).get("quantity").asInt()).isEqualTo(7);
        assertThat(inventory(id).get("materials").get(1).get("quantity").asInt()).isEqualTo(8);
    }

    @Test
    void unknownAdventurerReturnsProblem() throws Exception {
        assertProblem(request("GET", path(UUID.randomUUID()), ""), 404);
    }

    @Test
    void invalidUuidReturnsProblem() throws Exception {
        assertProblem(request("GET", "/api/adventurers/invalid/materials", ""), 400);
    }

    private UUID create() throws Exception {
        var id = UUID.randomUUID();
        assertThat(request("POST", "/api/adventurers", "{\"id\":\"" + id + "\",\"name\":\"Ada\"}")
                .statusCode()).isEqualTo(201);
        return id;
    }

    private void add(UUID id, String code, int amount) throws Exception {
        assertThat(request("POST", path(id) + "/" + code + "/entries", "{\"amount\":" + amount + "}")
                .statusCode()).isEqualTo(200);
    }

    private JsonNode inventory(UUID id) throws Exception {
        var response = request("GET", path(id), "");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/json");
        var body = json.readTree(response.body());
        assertThat(body.size()).isEqualTo(2);
        assertThat(body.get("adventurerId").asText()).isEqualTo(id.toString());
        assertThat(body.get("materials").isArray()).isTrue();
        return body;
    }

    private void assertProblem(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
        var body = json.readTree(response.body());
        assertThat(body.size()).isEqualTo(5);
        assertThat(body.get("status").asInt()).isEqualTo(status);
        assertThat(body.get("type").asText()).isEqualTo("urn:idleinventory:problem:http-" + status);
        assertThat(body.get("title").asText()).isNotBlank();
        assertThat(body.get("detail").asText()).isNotBlank();
        assertThat(body.get("instance").asText()).startsWith("urn:uuid:");
    }

    private static String path(UUID id) {
        return "/api/adventurers/" + id + "/materials";
    }

    private HttpResponse<String> request(String method, String path, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Idempotency-Key", UUID.randomUUID().toString()).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
