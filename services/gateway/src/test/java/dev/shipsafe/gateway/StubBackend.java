package dev.shipsafe.gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** A tiny fake core-service. It answers with the headers it received, and has a slow SSE endpoint. */
class StubBackend {

    final AtomicInteger hits = new AtomicInteger();
    private final HttpServer server;

    StubBackend() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", this::handle);
        server.start();
    }

    int port() {
        return server.getAddress().getPort();
    }

    private void handle(HttpExchange exchange) throws IOException {
        hits.incrementAndGet();
        if (exchange.getRequestURI().getPath().equals("/v1/sdk/stream")) {
            stream(exchange);
            return;
        }
        String body = "{\"path\":\"" + exchange.getRequestURI().getPath() + "\","
                + "\"traceId\":\"" + header(exchange, "X-Trace-Id") + "\","
                + "\"authorization\":\"" + header(exchange, "Authorization") + "\"}";
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    /** First event at once, the second 700 ms later. A gateway that buffers would deliver both together. */
    private void stream(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
        exchange.sendResponseHeaders(200, 0); // 0 = chunked, stays open
        try (OutputStream out = exchange.getResponseBody()) {
            out.write("event: config\nid: 1\ndata: {\"version\":1}\n\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            Thread.sleep(700);
            out.write("event: config\nid: 2\ndata: {\"version\":2}\n\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String header(HttpExchange exchange, String name) {
        String value = exchange.getRequestHeaders().getFirst(name);
        return value == null ? "" : value;
    }
}
