package com.cybersicilian.exile.rules.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * The writer on Claude over the JDK's own HTTP client (docs/exile-ai.md § Cost and budgets, #1656; Ian, 2026-12-14:
 * plain {@code java.net.http} with no new dependency, not the SDK jar). One Messages API call a piece, in
 * {@link ClaudeWire}'s format. Exile Writer, the host-only jar (#3465), installs it as Exile Core's writer adapter, so
 * only the machine that runs the world ever calls the API.
 *
 * <p>Asynchronous and never throwing ({@link Writer}: off is a mode). The call runs on the HTTP client's threads, not
 * the caller's. No key, a failed or timed-out call, an HTTP error, a refusal, a cut-off answer or one that won't parse
 * is an empty answer, and the {@code Scribe} shows the template. A rate limit, an overloaded API, a server error or a
 * dropped connection is tried again, twice at most and only inside the one whole-call timeout.
 *
 * <p>The key comes from {@code keySource} on every call (in the mod: {@code System.getenv("ANTHROPIC_API_KEY")}); it
 * is only ever put in the {@code x-api-key} header of a request to {@code endpoint}, never logged or stored.
 * Redirects are not followed, so it goes nowhere else. The log gets one line for each answered call (token counts)
 * and one for each failure (a status code and the API's error type); never text, a body or the key.
 */
public final class ClaudeHttpWriter implements Writer, BatchWriter, AutoCloseable {
    private final ClaudeBatches batches;
    /** Tries after the first, for a failure worth trying again. */
    static final int RETRIES = 2;
    /** The longest wait before a retry, whatever {@code retry-after} asks. */
    static final long MAX_BACKOFF_MS = 20_000;

    private final String model;
    private final String effort;
    private final long timeoutMs;
    private final Supplier<String> bible;
    private final Supplier<String> keySource;
    private final HttpClient http;
    private final URI endpoint;
    private final LongSupplier clockMs;
    private final Consumer<String> log;

    /**
     * @param effort    "low" up to "max"
     * @param timeoutMs the whole call, retries included
     * @param bible     the world's bible, read at each call: empty until the world keeps one
     * @param keySource returns the API key, or null/blank when there is none
     * @param log       one-line notes (token counts, status codes), never the key
     */
    public ClaudeHttpWriter(String model, String effort, long timeoutMs, Supplier<String> bible,
                            Supplier<String> keySource, HttpClient http, URI endpoint, LongSupplier clockMs,
                            Consumer<String> log) {
        batches = new ClaudeBatches(http, endpoint, model, effort, bible, keySource, Math.max(1, timeoutMs), 60_000);
        this.model = model;
        this.effort = effort;
        this.timeoutMs = Math.max(1, timeoutMs);
        this.bible = bible;
        this.keySource = keySource;
        this.http = http;
        this.endpoint = endpoint;
        this.clockMs = clockMs;
        this.log = log == null ? s -> {} : log;
    }

    /** The production writer: the Messages API, the system clock, a fresh HTTP client. */
    public static ClaudeHttpWriter create(String model, String effort, long timeoutMs, Supplier<String> bible,
                                          Supplier<String> keySource, Consumer<String> log) {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        return new ClaudeHttpWriter(model, effort, timeoutMs, bible, keySource, http, ClaudeWire.ENDPOINT,
                System::currentTimeMillis, log);
    }

    @Override
    public CompletableFuture<Optional<Piece>> write(Sheet sheet, String brief, String notes) {
        try {
            String key = keySource.get();
            if (key == null || key.isBlank()) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            String body = ClaudeWire.body(model, effort, bible.get(), WriterPrompt.request(sheet, brief, notes));
            long deadline = clockMs.getAsLong() + timeoutMs;
            return attempt(key.strip(), body, deadline, 0)
                    .orTimeout(timeoutMs + 1_000, TimeUnit.MILLISECONDS)
                    .exceptionally(t -> {
                        log.accept("Writer call failed: " + cause(t).getClass().getSimpleName());
                        return Optional.empty();
                    });
        } catch (RuntimeException e) {
            log.accept("Writer request not built: " + e.getClass().getSimpleName());
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }

    /** One try, and the next after a failure worth it; completes empty when there is no usable answer. */
    private CompletableFuture<Optional<Piece>> attempt(String key, String body, long deadline, int tried) {
        long left = deadline - clockMs.getAsLong();
        if (left <= 0) {
            log.accept("Writer call failed: out of time");
            return CompletableFuture.completedFuture(Optional.empty());
        }
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofMillis(left))
                .header("x-api-key", key)
                .header("anthropic-version", ClaudeWire.VERSION)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .handle((response, error) -> {
                    if (error != null) {
                        // A dropped connection is worth another try; a timeout has spent the call's time.
                        String what = cause(error).getClass().getSimpleName();
                        return again(key, body, deadline, tried, backoff(tried, ""), what);
                    }
                    int code = response.statusCode();
                    if (code == 200) {
                        return CompletableFuture.completedFuture(read(response.body()));
                    }
                    String type = ClaudeWire.errorType(response.body());
                    String what = "HTTP " + code + (type.isEmpty() ? "" : " (" + type + ")");
                    if (code == 408 || code == 409 || code == 429 || code >= 500) {
                        String after = response.headers().firstValue("retry-after").orElse("");
                        return again(key, body, deadline, tried, backoff(tried, after), what);
                    }
                    log.accept("Writer call failed: " + what);
                    return CompletableFuture.completedFuture(Optional.<Piece>empty());
                })
                .thenCompose(next -> next);
    }

    private CompletableFuture<Optional<Piece>> again(String key, String body, long deadline, int tried, long waitMs,
                                                     String what) {
        if (tried >= RETRIES || clockMs.getAsLong() + waitMs >= deadline) {
            log.accept("Writer call failed: " + what);
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return CompletableFuture.supplyAsync(() -> attempt(key, body, deadline, tried + 1),
                        CompletableFuture.delayedExecutor(waitMs, TimeUnit.MILLISECONDS))
                .thenCompose(next -> next);
    }

    /** How long to wait before try {@code tried + 2}: what {@code retry-after} asks in seconds, else 1 s, then 2 s. */
    static long backoff(int tried, String retryAfter) {
        try {
            double seconds = Double.parseDouble(retryAfter.strip());
            if (seconds >= 0) return Math.min(MAX_BACKOFF_MS, (long) (seconds * 1_000));
        } catch (NumberFormatException e) {
            // no header, or a date: fall through to the fixed wait
        }
        return Math.min(MAX_BACKOFF_MS, 1_000L << Math.min(tried, 4));
    }

    private Optional<Piece> read(String reply) {
        ClaudeWire.Reply answer = ClaudeWire.parse(reply);
        ClaudeWire.Usage u = answer.usage();
        log.accept("Writer call: " + u.input() + " input tokens, " + u.cacheRead() + " read from the cache, "
                + u.cacheWritten() + " written to it, " + u.output() + " output"
                + (answer.piece().isPresent() ? "" : "; no piece ("
                + (answer.stopReason().matches("[a-z_]{1,40}") ? answer.stopReason() : "unreadable") + ")"));
        return answer.piece();
    }

    private static Throwable cause(Throwable t) {
        return t instanceof java.util.concurrent.CompletionException && t.getCause() != null ? t.getCause() : t;
    }

    /** Stops the HTTP client; calls still running complete empty. */
    @Override
    public CompletableFuture<Map<String, Optional<Piece>>> write(List<BatchWriter.Request> requests) {
        return batches.write(requests);
    }

    @Override
    public void close() {
        batches.close();
        http.shutdownNow();
    }
}
