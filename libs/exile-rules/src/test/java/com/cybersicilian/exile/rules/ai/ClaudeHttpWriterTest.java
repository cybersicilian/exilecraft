package com.cybersicilian.exile.rules.ai;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.judge.Json;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The writer against a stub of the Messages API on localhost: no network, no key. */
class ClaudeHttpWriterTest {
    record Seen(String method, String path, String key, String version, String contentType, String body) {
    }

    static final String KEY = "test-key-not-real";
    static final Sheet SHEET = new Sheet("site", List.of("Harn"),
            List.of(new Sheet.Fact("event:1", "Harn kept the ford", "the 3rd year")), Optional.empty(), "plain",
            List.of());

    HttpServer server;
    final List<Seen> seen = Collections.synchronizedList(new ArrayList<>());
    final List<String> log = Collections.synchronizedList(new ArrayList<>());
    /** Status codes for the calls in order; the last repeats. */
    volatile List<Integer> statuses = List.of(200);
    volatile String reply = ClaudeWireTest.reply("end_turn", ClaudeWireTest.WRITTEN);
    volatile String retryAfter = "0";
    volatile List<String> replies = List.of();
    volatile long delayMs = 0;
    final AtomicInteger calls = new AtomicInteger();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            seen.add(new Seen(ex.getRequestMethod(), ex.getRequestURI().getPath(),
                    ex.getRequestHeaders().getFirst("x-api-key"), ex.getRequestHeaders().getFirst("anthropic-version"),
                    ex.getRequestHeaders().getFirst("Content-Type"), body));
            try {
                if (delayMs > 0) Thread.sleep(delayMs);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            int n = calls.getAndIncrement();
            int code = statuses.get(Math.min(n, statuses.size() - 1));
            String error = code == 429 ? "rate_limit_error" : code == 401 ? "authentication_error" : "api_error";
            String payload = replies.isEmpty() ? reply : replies.get(Math.min(n, replies.size() - 1));
            byte[] out = (code == 200 ? payload
                    : "{\"type\":\"error\",\"error\":{\"type\":\"" + error + "\",\"message\":\"secret detail\"}}")
                    .getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            if (code != 200 && retryAfter != null) ex.getResponseHeaders().add("retry-after", retryAfter);
            ex.sendResponseHeaders(code, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    ClaudeHttpWriter writer(String key, long timeoutMs, String bible) {
        URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/messages");
        return new ClaudeHttpWriter("writer-model", "medium", timeoutMs, () -> bible, () -> key,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build(), endpoint,
                System::currentTimeMillis, log::add);
    }

    static Optional<Piece> get(java.util.concurrent.CompletableFuture<Optional<Piece>> f) throws Exception {
        return f.get(15, TimeUnit.SECONDS);
    }

    @Test
    void oneBatchPollsByIdAndMatchesUnorderedPartialResults() throws Exception {
        String row = "{\"custom_id\":\"b\",\"result\":{\"type\":\"succeeded\",\"message\":" + reply + "}}";
        replies = List.of("{\"id\":\"batch1\",\"processing_status\":\"in_progress\"}",
                "{\"id\":\"batch1\",\"processing_status\":\"ended\",\"results_url\":\"https://invalid.invalid/\"}",
                row + "\nbad\n{\"custom_id\":\"a\",\"result\":{\"type\":\"errored\"}}");
        try (HttpClient http = HttpClient.newHttpClient();
             ClaudeBatches batch = new ClaudeBatches(http, URI.create("http://127.0.0.1:" + server.getAddress().getPort()
                     + "/v1/messages"), "writer-model", "medium", () -> "Bible", () -> KEY, 5000, 10)) {
            var results = batch.write(List.of(new BatchWriter.Request("a", SHEET, "One"),
                    new BatchWriter.Request("b", SHEET, "Two"))).get(10, TimeUnit.SECONDS);
            assertEquals("Old {name} kept the ford.", results.get("b").orElseThrow().text());
            assertEquals(Optional.empty(), results.get("a"));
            assertEquals(List.of("POST", "GET", "GET"), seen.stream().map(Seen::method).toList());
            assertEquals(List.of("/v1/messages/batches", "/v1/messages/batches/batch1",
                    "/v1/messages/batches/batch1/results"), seen.stream().map(Seen::path).toList());
            assertEquals(2, ((List<?>) ((Map<?, ?>) Json.parse(seen.getFirst().body())).get("requests")).size());
            assertTrue(ClaudeBatches.pieces(java.util.Set.of("b"), row + "\n" + row).get("b").isEmpty());
        }
    }

    @Test
    void transientBatchReadsRetryWithoutRepeatingTheSubmission() throws Exception {
        statuses = List.of(200, 503, 200, 429, 200);
        replies = List.of("{\"id\":\"b\",\"processing_status\":\"in_progress\"}", "",
                "{\"id\":\"b\",\"processing_status\":\"ended\"}", "",
                "{\"custom_id\":\"a\",\"result\":{\"type\":\"succeeded\",\"message\":" + reply + "}}");
        try (HttpClient http = HttpClient.newHttpClient(); ClaudeBatches batch = localBatch(http)) {
            var results = batch.write(List.of(new BatchWriter.Request("a", SHEET, "One"))).get(10, TimeUnit.SECONDS);
            assertEquals("Old {name} kept the ford.", results.get("a").orElseThrow().text());
            assertEquals(List.of("POST", "GET", "GET", "GET", "GET"), seen.stream().map(Seen::method).toList());
        }
    }

    private ClaudeBatches localBatch(HttpClient http) {
        return new ClaudeBatches(http, URI.create("http://127.0.0.1:" + server.getAddress().getPort()
                + "/v1/messages"), "writer-model", "medium", () -> "Bible", () -> KEY, 5000, 10);
    }

    @Test
    void failedBatchSubmissionIsNeverRetried() throws Exception {
        statuses = List.of(503);
        try (HttpClient http = HttpClient.newHttpClient(); ClaudeBatches batch = localBatch(http)) {
            assertTrue(batch.write(List.of(new BatchWriter.Request("a", SHEET, "One"))).get(10, TimeUnit.SECONDS).isEmpty());
            assertEquals(1, calls.get());
        }
    }

    @Test
    void batchStopLeavesTemplatesAndNeverResubmits() throws Exception {
        reply = "{\"id\":\"batch1\",\"processing_status\":\"in_progress\"}";
        ClaudeHttpWriter w = writer(KEY, 5000, "");
        var pending = w.write(List.of(new BatchWriter.Request("one", SHEET, "One")));
        for (int i = 0; calls.get() == 0 && i < 200; i++) Thread.sleep(10);
        w.close();
        assertEquals(Map.of(), pending.get(2, TimeUnit.SECONDS));
        assertEquals(1, calls.get());
    }

    @Test
    void oneCallSendsTheWireFormatAndReadsThePiece() throws Exception {
        Optional<Piece> piece = get(writer(KEY, 5_000, "The bible.").write(SHEET, "One sentence.", ""));
        assertEquals("Old {name} kept the ford.", piece.orElseThrow().text());
        assertEquals(1, seen.size());
        Seen s = seen.get(0);
        assertEquals("POST", s.method());
        assertEquals("/v1/messages", s.path());
        assertEquals(KEY, s.key());
        assertEquals(ClaudeWire.VERSION, s.version());
        assertEquals("application/json", s.contentType());
        assertEquals(ClaudeWire.body("writer-model", "medium", "The bible.",
                WriterPrompt.request(SHEET, "One sentence.", "")), s.body());
        Map<?, ?> body = (Map<?, ?>) Json.parse(s.body());
        assertEquals("writer-model", body.get("model"));
        assertFalse(s.body().contains(KEY), "the key is a header, never in the body");
    }

    @Test
    void theKeyIsStrippedAndNeverLogged() throws Exception {
        statuses = List.of(401);
        assertTrue(get(writer("  " + KEY + "\n", 5_000, "").write(SHEET, "b", "")).isEmpty());
        assertEquals(KEY, seen.get(0).key());
        assertEquals(List.of("Writer call failed: HTTP 401 (authentication_error)"), log);
        statuses = List.of(200);
        get(writer(KEY, 5_000, "").write(SHEET, "b", ""));
        for (String line : log) {
            assertFalse(line.contains(KEY), line);
            assertFalse(line.contains("secret detail"), "an error's message is not logged");
            assertFalse(line.contains("ford"), "no written text is logged");
        }
    }

    @Test
    void noKeyMakesNoCall() throws Exception {
        for (String none : new String[] {null, "", "   "}) {
            assertTrue(get(writer(none, 5_000, "").write(SHEET, "b", "")).isEmpty());
        }
        assertEquals(0, seen.size());
        assertEquals(List.of(), log);
    }

    @Test
    void anAnsweredCallLogsItsTokenCounts() throws Exception {
        get(writer(KEY, 5_000, "").write(SHEET, "b", ""));
        assertEquals(List.of("Writer call: 412 input tokens, 1100 read from the cache, 0 written to it, 96 output"),
                log);
    }

    @Test
    void aRefusalIsAnEmptyAnswerAndIsNotTriedAgain() throws Exception {
        reply = ClaudeWireTest.reply("refusal", ClaudeWireTest.WRITTEN);
        assertTrue(get(writer(KEY, 5_000, "").write(SHEET, "b", "")).isEmpty());
        assertEquals(1, seen.size());
        assertTrue(log.get(0).endsWith("; no piece (refusal)"), log.get(0));
    }

    @Test
    void aBadRequestIsNotTriedAgain() throws Exception {
        statuses = List.of(400);
        assertTrue(get(writer(KEY, 5_000, "").write(SHEET, "b", "")).isEmpty());
        assertEquals(1, seen.size());
    }

    @Test
    void aRateLimitAndAServerErrorAreTriedAgain() throws Exception {
        statuses = List.of(429, 529, 200);
        assertTrue(get(writer(KEY, 10_000, "").write(SHEET, "b", "")).isPresent());
        assertEquals(3, seen.size());
        assertEquals(seen.get(0).body(), seen.get(2).body(), "the same request each time");
    }

    @Test
    void retriesStopAfterTwo() throws Exception {
        statuses = List.of(500);
        assertTrue(get(writer(KEY, 10_000, "").write(SHEET, "b", "")).isEmpty());
        assertEquals(1 + ClaudeHttpWriter.RETRIES, seen.size());
        assertEquals(List.of("Writer call failed: HTTP 500 (api_error)"), log);
    }

    @Test
    void aRetryThatWouldPassTheTimeoutIsNotMade() throws Exception {
        statuses = List.of(429);
        retryAfter = "30";
        assertTrue(get(writer(KEY, 3_000, "").write(SHEET, "b", "")).isEmpty());
        assertEquals(1, seen.size());
    }

    @Test
    void aSlowAnswerTimesOutEmpty() throws Exception {
        delayMs = 1_500;
        long t0 = System.currentTimeMillis();
        assertTrue(get(writer(KEY, 300, "").write(SHEET, "b", "")).isEmpty());
        assertTrue(System.currentTimeMillis() - t0 < 1_400, "did not wait for the answer");
        assertEquals(1, log.size());
        assertTrue(log.get(0).startsWith("Writer call failed: "), log.get(0));
    }

    @Test
    void aDeadEndpointIsAnEmptyAnswer() throws Exception {
        ClaudeHttpWriter w = writer(KEY, 2_000, "");
        server.stop(0);
        assertTrue(get(w.write(SHEET, "b", "")).isEmpty());
    }

    @Test
    void theCallDoesNotRunOnTheCallersThread() throws Exception {
        delayMs = 300;
        long t0 = System.currentTimeMillis();
        var future = writer(KEY, 5_000, "").write(SHEET, "b", "");
        assertTrue(System.currentTimeMillis() - t0 < 250, "write() returned before the answer");
        assertFalse(future.isDone());
        assertTrue(get(future).isPresent());
    }

    @Test
    void backoffFollowsRetryAfterWithinACap() {
        assertEquals(1_000, ClaudeHttpWriter.backoff(0, ""));
        assertEquals(2_000, ClaudeHttpWriter.backoff(1, ""));
        assertEquals(0, ClaudeHttpWriter.backoff(0, "0"));
        assertEquals(2_500, ClaudeHttpWriter.backoff(0, " 2.5 "));
        assertEquals(ClaudeHttpWriter.MAX_BACKOFF_MS, ClaudeHttpWriter.backoff(0, "3600"));
        assertEquals(1_000, ClaudeHttpWriter.backoff(0, "Wed, 21 Oct 2026 07:28:00 GMT"));
        assertEquals(1_000, ClaudeHttpWriter.backoff(0, "-4"));
    }

    @Test
    void closedWriterAnswersEmpty() throws Exception {
        ClaudeHttpWriter w = writer(KEY, 2_000, "");
        w.close();
        assertTrue(get(w.write(SHEET, "b", "")).isEmpty());
    }
}
