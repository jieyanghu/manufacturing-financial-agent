package com.example.financeagent.application;

import com.example.financeagent.domain.SourceRef;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class DocumentServiceClientTest {
    public static void main(String[] args) throws Exception {
        sendsParseRequestAndDecodesResponse();
        reportsStructuredErrorForNonSuccessfulResponse();
    }

    private static void sendsParseRequestAndDecodesResponse() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/parse", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 200, "{\"records\":[]}");
        });
        server.start();
        try {
            Path root = Files.createTempDirectory("document-client");
            Path file = Files.writeString(root.resolve("quotation.txt"), "test");
            DocumentResponseDecoder decoder = (json, role) -> List.of(new ParsedDocumentRecord(
                    "供应商A", "M-01", "10x20", new BigDecimal("1.00"),
                    LocalDate.of(2026, 8, 30),
                    new SourceRef(file.getFileName().toString(), file, null, null, Map.of(), BigDecimal.ONE)
            ));
            DocumentServiceClient client = new DocumentServiceClient(
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                    Duration.ofSeconds(2),
                    decoder
            );

            List<ParsedDocumentRecord> records = client.parse(file, DocumentRole.QUOTATION, root);

            assertEquals(1, records.size(), "HTTP 响应必须交给解码器转换");
            assertTrue(requestBody.get().contains("\"document_role\":\"quotation\""), "请求必须包含文档角色");
            assertTrue(requestBody.get().contains("\"allowed_root\""), "请求必须包含授权目录");
        } finally {
            server.stop(0);
        }
    }

    private static void reportsStructuredErrorForNonSuccessfulResponse() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/parse", exchange -> respond(exchange, 503, "service unavailable"));
        server.start();
        try {
            Path root = Files.createTempDirectory("document-client-error");
            Path file = Files.writeString(root.resolve("quotation.txt"), "test");
            DocumentServiceClient client = new DocumentServiceClient(
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                    Duration.ofSeconds(2),
                    (json, role) -> List.of()
            );

            try {
                client.parse(file, DocumentRole.QUOTATION, root);
                throw new AssertionError("非成功响应必须抛出 DocumentServiceException");
            } catch (DocumentServiceException error) {
                assertEquals(503, error.statusCode(), "异常必须保留 HTTP 状态码");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(message + "，期望=" + expected + "，实际=" + actual);
        }
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}