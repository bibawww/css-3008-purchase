package com.css.purchase.client;

import com.css.purchase.config.DownstreamProperties;
import com.css.purchase.domain.DownstreamRejected;
import com.css.purchase.domain.DownstreamUnavailable;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Real sockets on 127.0.0.1. No Spring context and no PostgreSQL. */
class HttpBudgetCheckerTest {

    private static HttpBudgetChecker checkerFor(HttpServer server, Duration timeout) {
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        RestClient client = DownstreamRestClient.create(
                RestClient.builder(), new DownstreamProperties(baseUrl, timeout));
        return new HttpBudgetChecker(client);
    }

    private static HttpServer answering(int status, AtomicInteger calls) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/budget/check", ex -> {
            calls.incrementAndGet();
            ex.getRequestBody().readAllBytes();
            ex.sendResponseHeaders(status, -1);
            ex.close();
        });
        server.start();
        return server;
    }

    @Test
    void slowServerIsUnavailableAfterTheTimeout() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/budget/check", ex -> {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            ex.sendResponseHeaders(204, -1);
            ex.close();
        });
        server.start();
        try {
            HttpBudgetChecker checker = checkerFor(server, Duration.ofMillis(200));
            assertThrows(DownstreamUnavailable.class, () -> checker.check("PR-1"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void fast503IsUnavailableAndPostedOnce() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = answering(503, calls);
        try {
            HttpBudgetChecker checker = checkerFor(server, Duration.ofSeconds(2));
            assertThrows(DownstreamUnavailable.class, () -> checker.check("PR-1"));
            assertEquals(1, calls.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void fast429IsUnavailableAndPostedOnce() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = answering(429, calls);
        try {
            HttpBudgetChecker checker = checkerFor(server, Duration.ofSeconds(2));
            assertThrows(DownstreamUnavailable.class, () -> checker.check("PR-1"));
            assertEquals(1, calls.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void fast400IsRejectedAndPostedOnce() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = answering(400, calls);
        try {
            HttpBudgetChecker checker = checkerFor(server, Duration.ofSeconds(2));
            assertThrows(DownstreamRejected.class, () -> checker.check("PR-1"));
            assertEquals(1, calls.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void answer204IsSuccess() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = answering(204, calls);
        try {
            HttpBudgetChecker checker = checkerFor(server, Duration.ofSeconds(2));
            assertDoesNotThrow(() -> checker.check("PR-1"));
            assertEquals(1, calls.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void connectionRefusedIsUnavailable() throws Exception {
        HttpServer server = answering(204, new AtomicInteger());
        HttpBudgetChecker checker = checkerFor(server, Duration.ofSeconds(2));
        server.stop(0); // nobody listens on this port any more

        assertThrows(DownstreamUnavailable.class, () -> checker.check("PR-1"));
    }

    @Test
    void statusMapping() {
        assertEquals(DownstreamUnavailable.class, HttpBudgetChecker.map(429).getClass());
        assertEquals(DownstreamUnavailable.class, HttpBudgetChecker.map(500).getClass());
        assertEquals(DownstreamUnavailable.class, HttpBudgetChecker.map(503).getClass());
        assertEquals(DownstreamUnavailable.class, HttpBudgetChecker.map(504).getClass());
        assertEquals(DownstreamRejected.class, HttpBudgetChecker.map(400).getClass());
        assertEquals(DownstreamRejected.class, HttpBudgetChecker.map(401).getClass());
        assertEquals(DownstreamRejected.class, HttpBudgetChecker.map(404).getClass());
        assertEquals(DownstreamRejected.class, HttpBudgetChecker.map(409).getClass());
    }
}
