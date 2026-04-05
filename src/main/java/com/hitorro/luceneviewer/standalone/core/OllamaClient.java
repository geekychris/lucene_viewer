package com.hitorro.luceneviewer.standalone.core;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal HTTP client for the Ollama embedding API. Zero external dependencies.
 */
public class OllamaClient {

    private final String baseUrl;
    private final HttpClient httpClient;

    public OllamaClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public boolean isAvailable() {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            return resp.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    public List<String> listModels() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/tags"))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new RuntimeException("Ollama returned HTTP " + resp.statusCode() + ": " + resp.body());
        }

        // Parse model names from {"models":[{"name":"...","...},...]}
        List<String> names = new ArrayList<>();
        Pattern p = Pattern.compile("\"name\"\\s*:\\s*\"([^\"]+)\"");
        Matcher m = p.matcher(resp.body());
        while (m.find()) {
            names.add(m.group(1));
        }
        return names;
    }

    public float[] embed(String model, String text) throws Exception {
        // Build JSON request body manually
        String jsonBody = "{\"model\":" + jsonString(model) + ",\"input\":" + jsonString(text) + "}";

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/embed"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new RuntimeException("Ollama embed returned HTTP " + resp.statusCode() + ": " + resp.body());
        }

        return parseEmbedding(resp.body());
    }

    /**
     * Parse the first embedding vector from the Ollama response.
     * Response format: {"model":"...","embeddings":[[0.1, -0.2, ...]]}
     */
    static float[] parseEmbedding(String json) {
        // Find the inner array: the first occurrence of [[...]]
        int embStart = json.indexOf("\"embeddings\"");
        if (embStart < 0) {
            throw new RuntimeException("No 'embeddings' field in Ollama response");
        }

        // Find the first '[' after "embeddings", then the second '[' for the inner array
        int outerBracket = json.indexOf('[', embStart);
        if (outerBracket < 0) throw new RuntimeException("Malformed embeddings response");
        int innerBracket = json.indexOf('[', outerBracket + 1);
        if (innerBracket < 0) {
            // Maybe it's a flat array (older Ollama format with "embedding" key)
            innerBracket = outerBracket;
        }
        int innerEnd = json.indexOf(']', innerBracket);
        if (innerEnd < 0) throw new RuntimeException("Malformed embeddings response");

        String arrayContent = json.substring(innerBracket + 1, innerEnd).trim();
        if (arrayContent.isEmpty()) {
            throw new RuntimeException("Empty embedding vector returned");
        }

        String[] parts = arrayContent.split(",");
        float[] vec = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vec[i] = Float.parseFloat(parts[i].trim());
        }
        return vec;
    }

    /**
     * Parse a user-provided vector string. Accepts formats:
     * [0.1, -0.2, 0.3] or 0.1, -0.2, 0.3 or 0.1 -0.2 0.3
     */
    public static float[] parseVector(String input) {
        String s = input.strip();
        // Strip surrounding brackets
        if (s.startsWith("[")) s = s.substring(1);
        if (s.endsWith("]")) s = s.substring(0, s.length() - 1);
        s = s.strip();
        if (s.isEmpty()) throw new IllegalArgumentException("Empty vector");

        // Split by comma or whitespace
        String[] parts = s.split("[,\\s]+");
        float[] vec = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String token = parts[i].strip();
            if (token.isEmpty()) continue;
            vec[i] = Float.parseFloat(token);
        }
        return vec;
    }

    private static String jsonString(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c);
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
