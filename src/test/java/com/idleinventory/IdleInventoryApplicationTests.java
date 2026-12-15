package com.idleinventory;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IdleInventoryApplicationTests {

    @Test
    void defaultHttpConfigurationReportsTemporaryStorage() {
        var response = RestClient.create("http://localhost:" + port)
                .get().uri("/api/config").retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(response).containsOnlyKeys("persistent").containsEntry("persistent", false);
    }

	@LocalServerPort
	private int port;

	@Test
	void healthEndpointReportsUp() {
		var response = RestClient.create("http://localhost:" + port)
				.get().uri("/actuator/health").accept(MediaType.APPLICATION_JSON)
				.retrieve().toEntity(new ParameterizedTypeReference<Map<String, Object>>() {});

		assertThat(response.getStatusCode().value()).isEqualTo(200);
		assertThat(response.getHeaders().getContentType()).isNotNull();
		assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_JSON)).isTrue();
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().get("status")).isEqualTo("UP");
		assertThat(response.getBody().containsKey("components")).isFalse();
	}

}
