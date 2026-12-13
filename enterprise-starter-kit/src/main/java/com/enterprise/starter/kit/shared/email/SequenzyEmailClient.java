package com.enterprise.starter.kit.shared.email;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Zero-dependency JDK HttpClient adapter for the Sequenzy transactional email API.
 */
public class SequenzyEmailClient {

    public static final String DEFAULT_API_URL =
            "https://api.sequenzy.com/api/v1/transactional/send";

    private final HttpClient httpClient;
    private final String apiUrl;

    public SequenzyEmailClient() {
        this(DEFAULT_API_URL);
    }

    public SequenzyEmailClient(String apiUrl) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.apiUrl = (apiUrl == null || apiUrl.isBlank()) ? DEFAULT_API_URL : apiUrl.trim();
    }

    public String sendHtmlEmail(String apiKey, String from, String to, String subject, String htmlBody)
            throws IOException, InterruptedException {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("Sequenzy API key is required");
        }
        String jsonPayload = "{"
                + "\"to\":" + jsonString(to) + ","
                + "\"from\":" + jsonString(from) + ","
                + "\"subject\":" + jsonString(subject) + ","
                + "\"body\":" + jsonString(htmlBody)
                + "}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        String responseBody = response.body() == null ? "" : response.body();
        if (response.statusCode() < 200 || response.statusCode() >= 300
                || responseBody.contains("\"success\":false")
                || responseBody.contains("\"success\": false")) {
            throw new IOException("Sequenzy API error (" + response.statusCode() + ")");
        }
        return responseBody;
    }

    static String jsonString(String value) {
        if (value == null) {
            return "\"\"";
        }
        StringBuilder sb = new StringBuilder(value.length() + 16);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
