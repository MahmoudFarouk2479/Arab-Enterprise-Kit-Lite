package com.enterprise.starter.kit.shared.email;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SequenzyEmailClientTest {

    @Test
    void postsTransactionalHtmlPayload() throws Exception {
        AtomicReference<String> capturedAuth = new AtomicReference<>();
        AtomicReference<String> capturedBody = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/send", exchange -> {
            capturedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = "{\"success\":true,\"emailSendId\":\"send_123\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/send";
            SequenzyEmailClient client = new SequenzyEmailClient(url);
            String response = client.sendHtmlEmail(
                    "sq_test_key",
                    "noreply@example.com",
                    "user@example.com",
                    "Welcome",
                    "<p>Hello</p>"
            );
            assertTrue(response.contains("send_123"));
            assertEquals("Bearer sq_test_key", capturedAuth.get());
            assertTrue(capturedBody.get().contains("\"to\":\"user@example.com\""));
            assertTrue(capturedBody.get().contains("\"body\":\"<p>Hello</p>\""));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void throwsOnErrorWithoutLeakingApiKey() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/send", exchange -> {
            byte[] resp = "{\"success\":false,\"error\":\"Invalid key\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(401, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/send";
            SequenzyEmailClient client = new SequenzyEmailClient(url);
            IOException err = assertThrows(IOException.class, () ->
                    client.sendHtmlEmail("sq_secret_token", "a@b.com", "c@d.com", "Fail", "<p>Fail</p>"));
            assertTrue(err.getMessage().contains("401"));
            assertFalse(err.getMessage().contains("sq_secret_token"));
        } finally {
            server.stop(0);
        }
    }
}
