package com.example.financeagent.application;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class DocumentServiceClient implements DocumentParser {
    private final URI parseEndpoint;
    private final Duration timeout;
    private final DocumentResponseDecoder decoder;
    private final HttpClient httpClient;

    public DocumentServiceClient(
            URI baseUri,
            Duration timeout,
            DocumentResponseDecoder decoder
    ) {
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.decoder = Objects.requireNonNull(decoder, "decoder");
        this.parseEndpoint = Objects.requireNonNull(baseUri, "baseUri").resolve("/api/v1/parse");
        this.httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    @Override
    public List<ParsedDocumentRecord> parse(
            Path path,
            DocumentRole role,
            Path allowedRoot
    ) throws Exception {
        String body = "{"
                + "\"path\":\"" + escape(path.toAbsolutePath().normalize().toString()) + "\","
                + "\"allowed_root\":\"" + escape(allowedRoot.toAbsolutePath().normalize().toString()) + "\","
                + "\"document_role\":\"" + role.name().toLowerCase(Locale.ROOT) + "\""
                + "}";
        HttpRequest request = HttpRequest.newBuilder(parseEndpoint)
                .timeout(timeout)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new DocumentServiceException(response.statusCode(), response.body());
        }
        return List.copyOf(decoder.decode(response.body(), role));
    }

    private static String escape(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
    }
}
