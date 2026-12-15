package com.idleinventory.adapter.in.rest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.application.port.out.VersionedAdventurer;
import com.idleinventory.domain.Adventurer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(ConcurrentMaterialHttpTest.Configuration.class)
class ConcurrentMaterialHttpTest {
    @LocalServerPort private int port;
    @Autowired private CoordinatedRepository repository;
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void simultaneousMovementsReturnOneSuccessAndOneSpecificConflict() throws Exception {
        var id = UUID.randomUUID();
        assertThat(client.send(post("/api/adventurers", "{\"id\":\"" + id + "\",\"name\":\"Ada\"}"),
                HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(201);
        var path = "/api/adventurers/" + id + "/materials/ORE";
        repository.barrier = new CyclicBarrier(2);
        List<HttpResponse<String>> responses;
        try {
            var first = client.sendAsync(post(path + "/entries", "{\"amount\":3}"), HttpResponse.BodyHandlers.ofString());
            var second = client.sendAsync(post(path + "/entries", "{\"amount\":4}"), HttpResponse.BodyHandlers.ofString());
            responses = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        } finally {
            repository.barrier = null;
        }
        assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 409);
        var conflict = responses.stream().filter(r -> r.statusCode() == 409).findFirst().orElseThrow();
        assertThat(conflict.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
        var problem = json.readTree(conflict.body());
        assertThat(problem.get("type").asString()).isEqualTo("urn:idleinventory:problem:concurrent-modification");
        assertThat(problem.get("status").asInt()).isEqualTo(409);
        assertThat(problem.get("detail").asString()).contains("Refresh");
        assertThat(problem.get("instance").asString()).startsWith("urn:uuid:");
        var success = responses.stream().filter(r -> r.statusCode() == 200).findFirst().orElseThrow();
        var saved = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(saved.statusCode()).isEqualTo(200);
        assertThat(json.readTree(saved.body())).isEqualTo(json.readTree(success.body()));
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(1);
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Idempotency-Key", UUID.randomUUID().toString()).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Configuration {
        @Bean @Primary
        CoordinatedRepository coordinatedRepository(@Qualifier("adventurerRepository") AdventurerRepository delegate) {
            return new CoordinatedRepository(delegate);
        }
    }

    static final class CoordinatedRepository implements AdventurerRepository {
        private final AdventurerRepository delegate;
        volatile CyclicBarrier barrier;
        CoordinatedRepository(AdventurerRepository delegate) { this.delegate = delegate; }
        public void register(Adventurer adventurer) { delegate.register(adventurer); }
        public void update(Adventurer adventurer, long expectedVersion) { delegate.update(adventurer, expectedVersion); }
        public com.idleinventory.application.port.in.MaterialView executeMovement(
                com.idleinventory.application.port.out.MaterialMovement movement,
                java.util.function.Function<VersionedAdventurer, com.idleinventory.application.port.in.MaterialView> change) {
            return delegate.executeMovement(movement, snapshot -> {
                var current = barrier;
                if (current != null) {
                    try { current.await(10, TimeUnit.SECONDS); }
                    catch (Exception exception) { throw new IllegalStateException(exception); }
                }
                return change.apply(snapshot);
            });
        }
        public Optional<VersionedAdventurer> findVersionedById(UUID id) {
            var snapshot = delegate.findVersionedById(id);
            var current = barrier;
            if (current != null) {
                try { current.await(10, TimeUnit.SECONDS); }
                catch (Exception exception) { throw new IllegalStateException("Concurrent reads were not coordinated", exception); }
            }
            return snapshot;
        }
    }
}
