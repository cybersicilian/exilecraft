package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.judge.Json;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** One submission per plan. Only the configured host is queried, even if a result URL is supplied. */
final class ClaudeBatches implements BatchWriter, AutoCloseable {
    private final HttpClient client;
    private final String endpoint, model, effort;
    private final Supplier<String> bible, key;
    private final long timeoutMs, intervalMs;
    private final Set<CompletableFuture<Map<String, Optional<Piece>>>> pending = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    ClaudeBatches(HttpClient client, URI messages, String model, String effort, Supplier<String> bible,
                  Supplier<String> key, long timeoutMs, long intervalMs) {
        this.client = client;
        this.endpoint = messages + "/batches";
        this.model = model;
        this.effort = effort;
        this.bible = bible;
        this.key = key;
        this.timeoutMs = timeoutMs;
        this.intervalMs = intervalMs;
    }

    @Override
    public CompletableFuture<Map<String, Optional<Piece>>> write(List<Request> work) {
        Set<String> ids = new HashSet<>();
        for (Request r : work) {
            if (!r.id().matches("[a-zA-Z0-9_-]{1,64}") || !ids.add(r.id()))
                return CompletableFuture.completedFuture(Map.of());
        }
        if (closed || ids.isEmpty() || client.followRedirects() != HttpClient.Redirect.NEVER)
            return CompletableFuture.completedFuture(Map.of());
        var done = new CompletableFuture<Map<String, Optional<Piece>>>();
        pending.add(done);
        done.completeOnTimeout(Map.of(), 24, TimeUnit.HOURS).whenComplete((v, e) -> pending.remove(done));
        try {
            String prefix = bible.get();
            var requests = work.stream().map(r -> Map.of("custom_id", r.id(), "params",
                    ClaudeWire.params(model, effort, prefix, WriterPrompt.request(r.sheet(), r.brief(), "")))).toList();
            poll(ids, done, null, Json.write(Map.of("requests", requests)));
        } catch (RuntimeException failure) {
            done.complete(Map.of());
        }
        return done;
    }

    private CompletableFuture<String> send(String suffix, String body) {
        return send(suffix, body, body == null ? 2 : 0);
    }

    // Retry transient reads only. A timed-out POST could already have been charged.
    private CompletableFuture<String> send(String suffix, String body, int retries) {
        if (closed) return CompletableFuture.completedFuture("");
        String token = key.get();
        if (token == null || token.isBlank()) return CompletableFuture.completedFuture("");
        var request = HttpRequest.newBuilder(URI.create(endpoint + suffix)).timeout(Duration.ofMillis(timeoutMs))
                .header("anthropic-version", ClaudeWire.VERSION).header("x-api-key", token.strip());
        if (body != null) request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        return client.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString())
                .handle((response, error) -> {
                    int status = error == null ? response.statusCode() : 0;
                    if (status == 200) return CompletableFuture.completedFuture(response.body());
                    if (retries > 0 && !closed && (error != null || status == 408 || status == 429 || status >= 500))
                        return CompletableFuture.supplyAsync(() -> send(suffix, null, retries - 1),
                                CompletableFuture.delayedExecutor(intervalMs, TimeUnit.MILLISECONDS)).thenCompose(f -> f);
                    return CompletableFuture.completedFuture("");
                }).thenCompose(f -> f);
    }

    private void poll(Set<String> ids, CompletableFuture<Map<String, Optional<Piece>>> done, String id, String body) {
        if (done.isDone()) return;
        try {
            send(id == null ? "" : "/" + id, body).thenAccept(reply -> {
                if (done.isDone()) return;
                if (!(Json.parse(reply) instanceof Map<?, ?> batch) || !(batch.get("id") instanceof String name)
                        || !name.matches("[a-zA-Z0-9_-]{1,128}") || (id != null && !id.equals(name))) {
                    done.complete(Map.of());
                } else if ("ended".equals(batch.get("processing_status"))) {
                    send("/" + name + "/results", null).whenComplete((lines, err) ->
                            done.complete(err == null ? pieces(ids, lines) : Map.of()));
                } else if ("in_progress".equals(batch.get("processing_status"))) {
                    CompletableFuture.delayedExecutor(intervalMs, TimeUnit.MILLISECONDS)
                            .execute(() -> poll(ids, done, name, null));
                } else done.complete(Map.of());
            }).exceptionally(err -> {
                done.complete(Map.of());
                return null;
            });
        } catch (RuntimeException failure) {
            done.complete(Map.of());
        }
    }

    static Map<String, Optional<Piece>> pieces(Set<String> ids, String lines) {
        Map<String, Optional<Piece>> byId = new HashMap<>();
        lines.lines().forEach(line -> {
            try {
                if (!(Json.parse(line) instanceof Map<?, ?> row) || !(row.get("custom_id") instanceof String id)
                        || !ids.contains(id)) return;
                Optional<Piece> piece = Optional.empty();
                if (!byId.containsKey(id) && row.get("result") instanceof Map<?, ?> result
                        && "succeeded".equals(result.get("type"))) {
                    piece = ClaudeWire.parse(Json.write(result.get("message"))).piece();
                }
                byId.put(id, piece);
            } catch (RuntimeException malformed) {
                // One damaged JSONL line must not discard other valid answers.
            }
        });
        return Map.copyOf(byId);
    }

    @Override
    public void close() {
        closed = true;
        pending.forEach(f -> f.complete(Map.of()));
    }
}
