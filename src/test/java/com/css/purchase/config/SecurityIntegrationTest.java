package com.css.purchase.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Real Tomcat, real filter order. Needs PostgreSQL only for the health check. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityIntegrationTest {

    @Autowired
    TestRestTemplate rest;

    @Autowired
    TokenService tokens;

    private ResponseEntity<String> call(HttpMethod method, String path, HttpHeaders headers) {
        return rest.exchange(path, method, new HttpEntity<>(headers), String.class);
    }

    @Test
    void anonymousCallIs401WithTheCallersCorrelationId() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Correlation-Id", "purch-4421");

        ResponseEntity<String> response =
                call(HttpMethod.GET, "/api/v1/purchase-requests/" + UUID.randomUUID(), headers);

        assertEquals(401, response.getStatusCode().value());
        assertEquals("purch-4421", response.getHeaders().getFirst("X-Correlation-Id"));
        assertTrue(response.getBody().contains("\"correlationId\":\"purch-4421\""));
        assertTrue(response.getBody().contains("UNAUTHENTICATED"));
    }

    @Test
    void anonymousCallWithoutHeaderGetsOneGeneratedId() {
        ResponseEntity<String> response =
                call(HttpMethod.GET, "/api/me", new HttpHeaders());

        assertEquals(401, response.getStatusCode().value());
        String id = response.getHeaders().getFirst("X-Correlation-Id");
        assertNotNull(id);
        assertTrue(response.getBody().contains("\"correlationId\":\"" + id + "\""));
    }

    @Test
    void juniorOnLockedActionIs403WithTheSameId() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(tokens.issue("employee", List.of("EMPLOYEE")));
        headers.set("X-Correlation-Id", "purch-4422");

        ResponseEntity<String> response = call(HttpMethod.POST,
                "/api/v1/purchase-requests/" + UUID.randomUUID() + "/approve", headers);

        assertEquals(403, response.getStatusCode().value());
        assertTrue(response.getBody().contains("FORBIDDEN"));
        assertTrue(response.getBody().contains("\"correlationId\":\"purch-4422\""));
    }

    @Test
    void badTokenIs401() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("not.a.token");

        ResponseEntity<String> response = call(HttpMethod.GET, "/api/me", headers);

        assertEquals(401, response.getStatusCode().value());
        assertTrue(response.getBody().contains("valid token required"));
    }

    @Test
    void healthIsOpenWithoutToken() {
        ResponseEntity<String> response = call(HttpMethod.GET, "/actuator/health", new HttpHeaders());

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().contains("UP"));
    }

    @Test
    void envAndHeapdumpAndMetricsAreNotExposed() {
        assertEquals(404, call(HttpMethod.GET, "/actuator/env", new HttpHeaders()).getStatusCode().value());
        assertEquals(404, call(HttpMethod.GET, "/actuator/heapdump", new HttpHeaders()).getStatusCode().value());
        assertEquals(404, call(HttpMethod.GET, "/actuator/metrics", new HttpHeaders()).getStatusCode().value());
    }

    @Test
    void authPageIsServedWithoutToken() {
        ResponseEntity<String> response = call(HttpMethod.GET, "/", new HttpHeaders());

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().contains("Purchase Requests"));
    }
}
