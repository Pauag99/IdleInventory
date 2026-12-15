package com.idleinventory.adapter.in.rest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import com.idleinventory.application.port.out.AdventurerRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EquipmentHttpTest {
    @LocalServerPort private int port;
    @Autowired private AdventurerRepository repository;
    @Autowired private ObjectProvider<JdbcTemplate> jdbc;
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID id = UUID.randomUUID();
    private final UUID piece = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID second = UUID.fromString("80000000-0000-0000-0000-000000000002");
    private final Set<UUID> created = new HashSet<>();

    @BeforeEach void createAdventurer() throws Exception { create(id); }
    @AfterEach void cleanup() {
        var template = jdbc.getIfAvailable();
        if (template != null) for (var testId : created) {
            template.update("DELETE FROM material_stocks WHERE adventurer_id = ?", testId);
            template.update("DELETE FROM adventurers WHERE id = ?", testId);
        }
    }

    @Test void completeFlowPreservesMaterialsReceiptsAndVersionSemantics() throws Exception {
        var key = UUID.randomUUID();
        var material = "/api/adventurers/" + id + "/materials/ORE/entries";
        assertThat(materialEntry(material, key).statusCode()).isEqualTo(200);
        assertThat(json.readTree(send("GET", base(id), "").body()).get("equipment").isEmpty()).isTrue();
        var added = send("POST", base(id), body(piece, " SWORD "));
        assertPiece(added, 201, id, piece, " SWORD ", false);
        assertThat(added.headers().firstValue("Location").orElseThrow()).isEqualTo(path(id, piece));
        assertPiece(send("GET", added.headers().firstValue("Location").orElseThrow(), ""), 200, id, piece, " SWORD ", false);
        assertPiece(send("POST", base(id), body(second, " SWORD ")), 201, id, second, " SWORD ", false);
        var listing = json.readTree(send("GET", base(id), "").body());
        assertThat(listing.size()).isEqualTo(2);
        assertThat(listing.get("adventurerId").asString()).isEqualTo(id.toString());
        assertThat(listing.get("equipment").size()).isEqualTo(2);
        assertThat(listing.get("equipment").get(0).get("equipmentId").asString()).isEqualTo(second.toString());
        assertVersion(3);
        assertPiece(send("DELETE", path(id, piece) + "/lock", ""), 200, id, piece, " SWORD ", false);
        assertVersion(3);
        assertPiece(send("PUT", path(id, piece) + "/lock", ""), 200, id, piece, " SWORD ", true);
        assertVersion(4);
        assertPiece(send("PUT", path(id, piece) + "/lock", ""), 200, id, piece, " SWORD ", true);
        assertProblem(send("POST", base(id), body(piece, "OTHER")), 409, "equipment-duplicate");
        assertProblem(send("DELETE", path(id, piece), ""), 409, "equipment-locked");
        assertVersion(4);
        assertPiece(send("GET", path(id, piece), ""), 200, id, piece, " SWORD ", true);
        assertPiece(send("DELETE", path(id, piece) + "/lock", ""), 200, id, piece, " SWORD ", false);
        assertPiece(send("DELETE", path(id, piece) + "/lock", ""), 200, id, piece, " SWORD ", false);
        assertVersion(5);
        var removed = send("DELETE", path(id, piece), "");
        assertThat(removed.statusCode()).isEqualTo(204);
        assertThat(removed.body()).isEmpty();
        assertProblem(send("DELETE", path(id, piece), ""), 404, "equipment-not-found");
        assertVersion(6);
        assertPiece(send("GET", path(id, second), ""), 200, id, second, " SWORD ", false);
        assertThat(materialEntry(material, key).statusCode()).isEqualTo(200);
        assertThat(repository.findById(id).orElseThrow().materialQuantity("ORE")).isEqualTo(5);
        assertVersion(6);
        assertThat(send("DELETE", path(id, second), "").statusCode()).isEqualTo(204);
        assertThat(json.readTree(send("GET", base(id), "").body()).get("equipment").isEmpty()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "", "{", "[]", "true", "123",
            "{\"equipmentCode\":\"SWORD\"}", "{\"equipmentId\":\"$ID\"}",
            "{\"equipmentId\":null,\"equipmentCode\":\"SWORD\"}",
            "{\"equipmentId\":123,\"equipmentCode\":\"SWORD\"}",
            "{\"equipmentId\":true,\"equipmentCode\":\"SWORD\"}",
            "{\"equipmentId\":[],\"equipmentCode\":\"SWORD\"}",
            "{\"equipmentId\":{},\"equipmentCode\":\"SWORD\"}",
            "{\"equipmentId\":\"bad\",\"equipmentCode\":\"SWORD\"}",
            "{\"equipmentId\":\"1-1-1-1-1\",\"equipmentCode\":\"SWORD\"}",
            "{\"equipmentId\":\"$ID\",\"equipmentCode\":null}",
            "{\"equipmentId\":\"$ID\",\"equipmentCode\":123}",
            "{\"equipmentId\":\"$ID\",\"equipmentCode\":true}",
            "{\"equipmentId\":\"$ID\",\"equipmentCode\":[]}",
            "{\"equipmentId\":\"$ID\",\"equipmentCode\":{}}",
            "{\"equipmentId\":\"$ID\",\"equipmentCode\":\"\"}",
            "{\"equipmentId\":\"$ID\",\"equipmentCode\":\" \\t\\n\"}",
            "{\"equipmentId\":\"$ID\",\"equipmentCode\":\"\\u2003\"}"})
    void invalidBodiesNeverChangeExistingEquipmentMaterialsOrVersion(String invalid) throws Exception {
        send("POST", base(id), body(second, "SHIELD"));
        assertThat(materialEntry("/api/adventurers/" + id + "/materials/ORE/entries", UUID.randomUUID()).statusCode()).isEqualTo(200);
        assertProblem(send("POST", base(id), invalid.replace("$ID", piece.toString())), 400, "http-400");
        assertThat(repository.findById(id).orElseThrow().equipmentInventory().keySet()).containsExactly(second);
        assertThat(repository.findById(id).orElseThrow().materialQuantity("ORE")).isEqualTo(5);
        assertVersion(2);
    }

    @ParameterizedTest @ValueSource(strings = {"bad", "1-1-1-1-1"})
    void invalidPathIdentifiersAreRejectedForEveryOperation(String invalid) throws Exception {
        var invalidBase = "/api/adventurers/" + invalid + "/equipment";
        assertProblem(send("GET", invalidBase, ""), 400, "http-400");
        assertProblem(send("POST", invalidBase, body(piece, "SWORD")), 400, "http-400");
        for (var prefix : new String[]{invalidBase + "/" + piece, base(id) + "/" + invalid}) {
            assertProblem(send("GET", prefix, ""), 400, "http-400");
            assertProblem(send("DELETE", prefix, ""), 400, "http-400");
            assertProblem(send("PUT", prefix + "/lock", ""), 400, "http-400");
            assertProblem(send("DELETE", prefix + "/lock", ""), 400, "http-400");
        }
        assertVersion(0);
    }

    @Test void missingAdventurersAndMissingPiecesHaveDistinctProblems() throws Exception {
        var missing = UUID.randomUUID();
        assertProblem(send("GET", base(missing), ""), 404, "http-404");
        assertProblem(send("POST", base(missing), body(piece, "SWORD")), 404, "http-404");
        for (var target : new UUID[]{id, missing}) {
            var type = target.equals(id) ? "equipment-not-found" : "http-404";
            assertProblem(send("GET", path(target, piece), ""), 404, type);
            assertProblem(send("DELETE", path(target, piece), ""), 404, type);
            assertProblem(send("PUT", path(target, piece) + "/lock", ""), 404, type);
            assertProblem(send("DELETE", path(target, piece) + "/lock", ""), 404, type);
        }
        assertVersion(0);
    }

    @Test void adventurersAreIsolatedAndExactCodesArePreserved() throws Exception {
        var other = UUID.randomUUID(); create(other);
        send("POST", base(id), body(piece, "SWORD"));
        assertProblem(send("GET", path(other, piece), ""), 404, "equipment-not-found");
        assertPiece(send("POST", base(other), body(piece, "sword")), 201, other, piece, "sword", false);
        send("PUT", path(id, piece) + "/lock", "");
        assertPiece(send("GET", path(other, piece), ""), 200, other, piece, "sword", false);
        send("DELETE", path(other, piece), "");
        assertPiece(send("GET", path(id, piece), ""), 200, id, piece, "SWORD", true);
    }

    @Test void creationRequiresJsonContentType() throws Exception {
        for (var type : new String[]{"text/plain", "application/octet-stream", null}) {
            var builder = HttpRequest.newBuilder(uri(base(id)));
            if (type != null) builder.header("Content-Type", type);
            assertProblem(client.send(builder.POST(HttpRequest.BodyPublishers.ofString(body(piece, "SWORD"))).build(),
                    HttpResponse.BodyHandlers.ofString()), 415, "http-415");
        }
        assertVersion(0);
    }

    private void create(UUID target) throws Exception {
        created.add(target);
        assertThat(send("POST", "/api/adventurers", json.writeValueAsString(Map.of("id", target, "name", "Ada"))).statusCode()).isEqualTo(201);
    }
    private String base(UUID target) { return "/api/adventurers/" + target + "/equipment"; }
    private String path(UUID target, UUID item) { return base(target) + "/" + item; }
    private URI uri(String path) { return URI.create("http://localhost:" + port + path); }
    private String body(UUID item, String code) { return json.writeValueAsString(Map.of("equipmentId", item, "equipmentCode", code)); }
    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        var builder = HttpRequest.newBuilder(uri(path));
        if (method.equals("POST")) builder.header("Content-Type", "application/json");
        return client.send(builder.method(method, HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
    private HttpResponse<String> materialEntry(String path, UUID key) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json")
                .header("Idempotency-Key", key.toString()).POST(HttpRequest.BodyPublishers.ofString("{\"amount\":5}")).build(),
                HttpResponse.BodyHandlers.ofString());
    }
    private void assertVersion(long expected) { assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(expected); }
    private void assertPiece(HttpResponse<String> response, int status, UUID owner, UUID item, String code, boolean locked) throws Exception {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/json");
        var node = json.readTree(response.body());
        assertThat(node.size()).isEqualTo(4);
        assertThat(node.get("adventurerId").asString()).isEqualTo(owner.toString());
        assertThat(node.get("equipmentId").asString()).isEqualTo(item.toString());
        assertThat(node.get("equipmentCode").asString()).isEqualTo(code);
        assertThat(node.get("locked").asBoolean()).isEqualTo(locked);
    }
    private void assertProblem(HttpResponse<String> response, int status, String type) throws Exception {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
        JsonNode node = json.readTree(response.body());
        assertThat(node.size()).isEqualTo(5);
        assertThat(node.get("status").asInt()).isEqualTo(status);
        assertThat(node.get("type").asString()).isEqualTo("urn:idleinventory:problem:" + type);
        assertThat(node.get("title").asString()).isNotBlank();
        assertThat(node.get("detail").asString()).isNotBlank();
        assertThat(node.get("instance").asString()).startsWith("urn:uuid:");
    }
}
