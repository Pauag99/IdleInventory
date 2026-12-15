package com.idleinventory.adapter.in.rest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "POSTGRES_TESTS", matches = "true")
@ActiveProfiles("postgres")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PostgresHttpTest {

    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbc;
    private final UUID id = UUID.randomUUID();
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @AfterEach
    void removeTestData() {
        jdbc.update("DELETE FROM material_stocks WHERE adventurer_id = ?", id);
        jdbc.update("DELETE FROM adventurers WHERE id = ?", id);
    }

    @Test
    void fullHttpFlowPersistsChangesAndPreservesDataOnRejections() throws Exception {
        var body = "{\"id\":\"" + id + "\",\"name\":\"Ada\"}";
        assertThat(request("POST", "/api/adventurers", body).statusCode()).isEqualTo(201);
        assertThat(request("POST", "/api/adventurers", body).statusCode()).isEqualTo(409);
        var material = "/api/adventurers/" + id + "/materials/ORE";
        assertThat(request("POST", material + "/entries", "{\"amount\":5}").statusCode()).isEqualTo(200);
        assertThat(request("POST", material + "/consumptions", "{\"amount\":3}").statusCode()).isEqualTo(200);
        assertThat(request("POST", material + "/consumptions", "{\"amount\":3}").statusCode()).isEqualTo(409);
        assertThat(json.readTree(request("GET", material, "").body()).get("quantity").asInt()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT quantity FROM material_stocks WHERE adventurer_id = ? AND material_code = ?",
                Integer.class, id, "ORE")).isEqualTo(2);
        assertThat(request("POST", material + "/consumptions", "{\"amount\":2}").statusCode()).isEqualTo(200);
        var inventory = json.readTree(request("GET", "/api/adventurers/" + id + "/materials", "").body());
        assertThat(inventory.get("materials").size()).isZero();
    }

    @Test
    void reportsOnlyPersistentFlagWithoutConnectionDetails() throws Exception {
        var response = request("GET", "/api/config", "");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json.readTree(response.body())).isEqualTo(json.readTree("{\"persistent\":true}"));
    }

    private HttpResponse<String> request(String method, String path, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Idempotency-Key", UUID.randomUUID().toString()).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
