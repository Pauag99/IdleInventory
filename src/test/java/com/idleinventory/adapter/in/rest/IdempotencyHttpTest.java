package com.idleinventory.adapter.in.rest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IdempotencyHttpTest {
    @LocalServerPort private int port;
    @Autowired private ObjectProvider<JdbcTemplate> jdbc;
    private final UUID id = UUID.randomUUID();
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();
    @BeforeEach void create() throws Exception {
        assertThat(client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/adventurers"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(
                        "{\"id\":\"" + id + "\",\"name\":\"Ada\"}")).build(), HttpResponse.BodyHandlers.ofString())
                .statusCode()).isEqualTo(201);
    }
    @AfterEach void cleanup() {
        var template = jdbc.getIfAvailable();
        if (template != null) {
            template.update("DELETE FROM material_stocks WHERE adventurer_id = ?", id);
            template.update("DELETE FROM adventurers WHERE id = ?", id);
        }
    }
    @Test void repeatsOriginalResponseAfterLaterChangesAndRejectsIncompatibleReuse() throws Exception {
        var key = UUID.randomUUID().toString();
        var original = send("ORE", "entries", 5, key);
        assertThat(original.statusCode()).isEqualTo(200);
        assertThat(send("ORE", "consumptions", 3, UUID.randomUUID().toString()).statusCode()).isEqualTo(200);
        var repeated = send("ORE", "entries", 5, key);
        assertThat(repeated.statusCode()).isEqualTo(original.statusCode());
        assertThat(repeated.body()).isEqualTo(original.body());
        for (var response : List.of(send("ORE", "entries", 6, key), send("ore", "entries", 5, key),
                send("ORE", "consumptions", 5, key))) {
            assertThat(response.statusCode()).isEqualTo(409);
            assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
            assertThat(json.readTree(response.body()).get("type").asString())
                    .isEqualTo("urn:idleinventory:problem:idempotency-conflict");
        }
        assertQuantity(2);
    }
    @ParameterizedTest @NullAndEmptySource
    @ValueSource(strings = {"invalid", "1-1-1-1-1", "550e8400-e29b-41d4-a716-446655440000,550e8400-e29b-41d4-a716-446655440000"})
    void requiresCanonicalUuidKeyWithoutChangingStock(String key) throws Exception {
        assertThat(send("ORE", "entries", 5, key).statusCode()).isEqualTo(400);
        assertThat(send("ORE", "consumptions", 5, key).statusCode()).isEqualTo(400);
        assertQuantity(0);
    }
    @Test void rejectedConsumptionCanBeResentWithSameKeyAfterStockArrives() throws Exception {
        var key = UUID.randomUUID().toString();
        assertThat(send("ORE", "consumptions", 5, key).statusCode()).isEqualTo(409);
        assertThat(send("ORE", "entries", 5, UUID.randomUUID().toString()).statusCode()).isEqualTo(200);
        var consumed = send("ORE", "consumptions", 5, key);
        assertThat(consumed.statusCode()).isEqualTo(200);
        assertThat(send("ORE", "consumptions", 5, key).body()).isEqualTo(consumed.body());
        assertQuantity(0);
    }
    @Test void simultaneousRepeatedRequestsReturnSameSuccessfulBody() throws Exception {
        var key = UUID.randomUUID().toString();
        var request = movement("ORE", "entries", 5, key);
        var first = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        var second = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        var a = first.get(20, TimeUnit.SECONDS); var b = second.get(20, TimeUnit.SECONDS);
        assertThat(a.statusCode()).isEqualTo(200); assertThat(b.statusCode()).isEqualTo(200);
        assertThat(a.body()).isEqualTo(b.body());
        assertQuantity(5);
    }
    private void assertQuantity(int quantity) throws Exception {
        var response = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port
                + "/api/adventurers/" + id + "/materials/ORE")).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json.readTree(response.body()).get("quantity").asInt()).isEqualTo(quantity);
    }
    private HttpResponse<String> send(String code, String operation, int amount, String key) throws Exception {
        return client.send(movement(code, operation, amount, key), HttpResponse.BodyHandlers.ofString());
    }
    private HttpRequest movement(String code, String operation, int amount, String key) {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/adventurers/" + id
                + "/materials/" + code + "/" + operation)).header("Content-Type", "application/json");
        if (key != null) builder.header("Idempotency-Key", key);
        return builder.POST(HttpRequest.BodyPublishers.ofString("{\"amount\":" + amount + "}")).build();
    }
}
