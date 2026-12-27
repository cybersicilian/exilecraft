package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.judge.Json;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** OpenAI Responses. Share the same piece schema, fact sheets and Scribe admission as the Claude adapter. */
public final class OpenAiWriter implements Writer, BatchWriter, AutoCloseable {
    public static final URI ENDPOINT = URI.create("https://api.openai.com/v1/responses");
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final String model;
    private final long timeoutMs;
    private final Supplier<String> bible;
    private final Supplier<String> key;

    public OpenAiWriter(String model, long timeoutMs, Supplier<String> bible, Supplier<String> key) {
        this.model = model;
        this.timeoutMs = timeoutMs;
        this.bible = bible;
        this.key = key;
    }

    static String body(String model, String bible, String request) {
        return Json.write(Map.of("model", model, "store", false, "max_output_tokens", 16000,
                "instructions", WriterPrompt.RULES + "\n\n" + bible, "input", request,
                "text", Map.of("format", Map.of("type", "json_schema", "name", "piece",
                        "strict", true, "schema", ClaudeWire.SCHEMA))));
    }

    static Optional<Piece> parse(String json) {
        try {
            if (Json.parse(json) instanceof Map<?, ?> response && "completed".equals(response.get("status"))
                    && response.get("output") instanceof List<?> output) {
                for (Object value : output) {
                    if (value instanceof Map<?, ?> item && "message".equals(item.get("type"))
                            && item.get("content") instanceof List<?> parts && parts.size() == 1
                            && parts.getFirst() instanceof Map<?, ?> part && "output_text".equals(part.get("type"))
                            && part.get("text") instanceof String text) return ClaudeWire.written(text);
                }
            }
        } catch (IllegalArgumentException ignored) {
            // An invalid response leaves the template in place.
        }
        return Optional.empty();
    }

    @Override public CompletableFuture<Optional<Piece>> write(Sheet sheet, String brief, String notes) {
        try {
            String token = key.get();
            if (token == null || token.isBlank()) return CompletableFuture.completedFuture(Optional.empty());
            String data = body(model, bible.get(), WriterPrompt.request(sheet, brief, notes));
            HttpRequest request = HttpRequest.newBuilder(ENDPOINT).timeout(Duration.ofMillis(timeoutMs))
                    .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(data)).build();
            return http.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                    .orTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                    .thenApply(r -> r.statusCode() == 200 ? parse(r.body()) : Optional.<Piece>empty())
                    .exceptionally(error -> Optional.empty());
        } catch (RuntimeException ignored) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }

    /** Background drafts use regular Responses pricing. Serialize them to bound the load per submission. */
    @Override public CompletableFuture<Map<String, Optional<Piece>>> write(List<Request> requests) {
        Map<String, Optional<Piece>> results = new HashMap<>();
        CompletableFuture<Void> tail = CompletableFuture.completedFuture(null);
        for (Request r : requests) {
            tail = tail.thenCompose(v -> write(r.sheet(), r.brief(), "")
                    .thenAccept(piece -> results.put(r.id(), piece)));
        }
        return tail.thenApply(v -> results);
    }

    @Override public void close() { http.shutdownNow(); }
}
