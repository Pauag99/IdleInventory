package com.idleinventory.adapter.in.rest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import com.idleinventory.domain.EquipmentSlot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(ConcurrentMaterialHttpTest.Configuration.class)
class ConcurrentEquipmentHttpTest {
    @LocalServerPort private int port;
    @Autowired private ConcurrentMaterialHttpTest.CoordinatedRepository repository;
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test void simultaneousAddsReturnOneCreatedAndOneVersionConflictWithoutRetry() throws Exception {
        var id = UUID.randomUUID();
        assertThat(client.send(post("/api/adventurers", "{\"id\":\"" + id + "\",\"name\":\"Ada\"}"),
                HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(201);
        var base = "/api/adventurers/" + id + "/equipment";
        repository.barrier = new CyclicBarrier(2);
        List<HttpResponse<String>> responses;
        try {
            var first = client.sendAsync(post(base, piece(UUID.randomUUID())), HttpResponse.BodyHandlers.ofString());
            var second = client.sendAsync(post(base, piece(UUID.randomUUID())), HttpResponse.BodyHandlers.ofString());
            responses = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        } finally {
            repository.barrier = null;
        }
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
        var conflict = responses.stream().filter(r -> r.statusCode() == 409).findFirst().orElseThrow();
        assertThat(conflict.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
        assertThat(json.readTree(conflict.body()).get("type").asString()).isEqualTo("urn:idleinventory:problem:concurrent-modification");
        var winner = responses.stream().filter(r -> r.statusCode() == 201).findFirst().orElseThrow();
        var queried = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + base)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(queried.statusCode()).isEqualTo(200);
        var items = json.readTree(queried.body()).get("equipment");
        assertThat(items.size()).isEqualTo(1);
        assertThat(items.get(0)).isEqualTo(json.readTree(winner.body()));
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(1);
    }
    @Test void simultaneousEquipsCommitOnlyTheWinningAssignment() throws Exception {
        var id = UUID.randomUUID();
        var base = "/api/adventurers/" + id;
        var handler = HttpResponse.BodyHandlers.ofString();
        assertThat(client.send(post("/api/adventurers", json.writeValueAsString(
                Map.of("id", id, "name", "Ada"))), handler).statusCode()).isEqualTo(201);
        var items = List.of(UUID.randomUUID(), UUID.randomUUID());
        for (var item : items) {
            var body = json.writeValueAsString(Map.of("equipmentId", item, "equipmentCode", "CAP", "type", "HELMET"));
            assertThat(client.send(post(base + "/equipment", body), handler).statusCode()).isEqualTo(201);
        }
        var target = URI.create("http://localhost:" + port + base + "/loadout/HEAD");
        var requests = items.stream().map(item -> HttpRequest.newBuilder(target)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("equipmentId", item))))
                .build()).toList();
        repository.barrier = new CyclicBarrier(2);
        List<HttpResponse<String>> responses;
        try {
            var first = client.sendAsync(requests.get(0), handler);
            var second = client.sendAsync(requests.get(1), handler);
            responses = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        } finally {
            repository.barrier = null;
        }
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(204, 409);
        int winner = responses.get(0).statusCode() == 204 ? 0 : 1;
        var conflict = json.readTree(responses.get(1 - winner).body());
        assertThat(conflict.get("type").asString()).isEqualTo("urn:idleinventory:problem:concurrent-modification");
        var saved = repository.findVersionedById(id).orElseThrow();
        assertThat(saved.version()).isEqualTo(3);
        assertThat(saved.adventurer().equippedAt(EquipmentSlot.HEAD).orElseThrow().id())
                .isEqualTo(items.get(winner));
        assertThat(saved.adventurer().equipmentInventory().keySet()).containsExactly(items.get(1 - winner));
    }

    private String piece(UUID id) { return "{\"equipmentId\":\"" + id + "\",\"equipmentCode\":\"SWORD\"}"; }
    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }
}
