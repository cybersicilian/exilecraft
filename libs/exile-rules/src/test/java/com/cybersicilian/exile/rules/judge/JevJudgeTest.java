package com.cybersicilian.exile.rules.judge;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.JudgeService;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JevJudgeTest {
    /** What the stub endpoint saw. */
    record Seen(String path, String contentType, String auth, String imagesHeader, byte[] body) {
        String text() { return new String(body, StandardCharsets.ISO_8859_1); }
    }

    static final byte[] PNG_A = png(1);
    static final byte[] PNG_B = png(2);
    static final String KEY = "test-key-not-real";
    static final Map<String, Set<String>> SCHEMA = Map.of(
            "type", Set.of("kitchen", "bedroom", "workshop"),
            "second", Set.of("kitchen", "bedroom", "workshop"),
            "reason", Set.of(),
            "name", Set.of());
    static final String SUMMARY = "{\"room\":{\"volume\":40},\"rules_guess\":\"kitchen\"}";
    static final String GOOD = "{\"model\":\"jev-latest\",\"answers\":{"
            + "\"type\":{\"type\":\"choice\",\"choice\":\"workshop\",\"confidence\":0.8,\"probabilities\":{}},"
            + "\"second\":{\"type\":\"choice\",\"choice\":\"kitchen\",\"confidence\":0.6,\"probabilities\":{}}},"
            + "\"usage\":{\"input_tokens\":10,\"output_tokens\":2}}";

    HttpServer server;
    final List<Seen> seen = Collections.synchronizedList(new ArrayList<>());
    volatile int status = 200;
    volatile String reply = GOOD;
    volatile long delayMs = 0;
    volatile int rejectImagesWith = 0;
    final AtomicLong clock = new AtomicLong(1_000_000_000L);

    static byte[] png(int seed) {
        byte[] b = {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 13, 'I', 'H', 'D', 'R', (byte) seed, 0, (byte) 0xff, 1};
        return b;
    }

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            byte[] body = ex.getRequestBody().readAllBytes();
            Seen s = new Seen(ex.getRequestURI().getPath(), ex.getRequestHeaders().getFirst("Content-Type"),
                    ex.getRequestHeaders().getFirst("Authorization"),
                    ex.getRequestHeaders().getFirst(JevProtocol.IMAGES_HEADER), body);
            seen.add(s);
            try {
                if (delayMs > 0) Thread.sleep(delayMs);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            int code = rejectImagesWith != 0 && s.imagesHeader() != null ? rejectImagesWith : status;
            byte[] out = (code == 200 ? reply : "{\"error\":\"no\"}").getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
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

    JevJudge judge(JevConfig c, String key) {
        return new JevJudge(c, () -> key, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build(),
                clock::get, s -> {});
    }

    JevConfig config() {
        return config(50, 0.0, 5_000);
    }

    JevConfig config(int budget, double minConf, long timeoutMs) {
        return new JevConfig("http://127.0.0.1:" + server.getAddress().getPort() + "/", "jev-latest", timeoutMs,
                2_000, budget, 64, 60_000, minConf, true);
    }

    static Optional<Map<String, String>> get(java.util.concurrent.CompletableFuture<Optional<Map<String, String>>> f)
            throws Exception {
        return f.get(10, TimeUnit.SECONDS);
    }

    @Test
    void thumbnailsRequireBothImagesEvenWhenTheProviderRejectsThem() throws Exception {
        var schema = Map.of("winner", Set.of("A", "B", "tie"));
        var a = new JudgeService.View("A", PNG_A);
        var b = new JudgeService.View("B", PNG_B);
        String q = JudgeService.MAP_THUMBNAIL;
        assertFalse(judge(config(), "").canCompareImages());
        assertFalse(judge(config(0, 0, 5000), KEY).canCompareImages());
        var off = new JevConfig(config().baseUrl(), "jev-latest", 5000, 2000, 5, 0, 0, 0, false);
        assertFalse(judge(off, KEY).canCompareImages());
        assertTrue(get(judge(off, KEY).ask(q, SUMMARY, schema, List.of(a,b))).isEmpty());
        try (var j = judge(config(4, .6, 5000), KEY)) {
            assertTrue(j.canCompareImages());
            for (var pics : List.of(List.<JudgeService.View>of(), List.of(a), List.of(a,a)))
                assertTrue(get(j.ask(q, SUMMARY, schema, pics)).isEmpty());
            assertTrue(seen.isEmpty());
            rejectImagesWith = 422;
            assertTrue(get(j.ask(q, SUMMARY, schema, List.of(a,b))).isEmpty());
            assertEquals(1, seen.size());
            assertTrue(seen.getFirst().text().contains("summary.location_name"));
            assertTrue(seen.getFirst().text().contains("asset-1"));
            rejectImagesWith = 0;
            reply = "{\"answers\":{\"winner\":{\"choice\":\"B\",\"confidence\":0.83}}}";
            assertEquals("B", get(j.ask(q, SUMMARY, schema, List.of(a,b))).orElseThrow().get("winner"));
            assertEquals("B", get(j.ask(q, SUMMARY, schema, List.of(a,b))).orElseThrow().get("winner"));
            assertEquals(2, seen.size());
            reply = reply.replace("0.83", "0.15");
            assertTrue(get(j.ask(q, SUMMARY, schema, List.of(b,a))).isEmpty());
            assertEquals(3, seen.size());
        }
    }

    @Test
    void textOnlyCallSendsJsonWithoutImages() throws Exception {
        Optional<Map<String, String>> a = get(judge(config(), KEY).ask("room_type", SUMMARY, SCHEMA));
        assertEquals(Optional.of(Map.of("type", "workshop", "second", "kitchen")), a);
        assertEquals(1, seen.size());
        Seen s = seen.get(0);
        assertEquals("/v1/systemone", s.path());
        assertEquals("application/json", s.contentType());
        assertEquals("Bearer " + KEY, s.auth());
        assertNull(s.imagesHeader());
        Map<?, ?> req = (Map<?, ?>) Json.parse(new String(s.body(), StandardCharsets.UTF_8));
        assertEquals("jev-latest", req.get("model"));
        assertNull(req.get("assets"));
        Map<?, ?> state = (Map<?, ?>) req.get("state");
        assertEquals("room_type", state.get("question"));
        assertEquals("kitchen", ((Map<?, ?>) state.get("summary")).get("rules_guess"));
        assertNull(state.get("views"));
        Map<?, ?> questions = (Map<?, ?>) req.get("questions");
        assertEquals(Set.of("type", "second"), questions.keySet(), "free-text fields are not asked");
        Map<?, ?> type = (Map<?, ?>) questions.get("type");
        assertEquals("choice", type.get("type"));
        assertEquals(Set.of("kitchen", "bedroom", "workshop"), ((Map<?, ?>) type.get("criteria")).keySet());
        assertFalse(s.text().contains("PNG"), "no image bytes in a text-only call");
    }

    @Test
    void callWithViewsSendsImages() throws Exception {
        List<JudgeService.View> views = List.of(new JudgeService.View("view 1 of 2, from the doorway", PNG_A),
                new JudgeService.View("view 2 of 2", PNG_B));
        Optional<Map<String, String>> a = get(judge(config(), KEY).ask("room_type", SUMMARY, SCHEMA, views));
        assertEquals("workshop", a.orElseThrow().get("type"));
        assertEquals(1, seen.size());
        Seen s = seen.get(0);
        assertTrue(s.contentType().startsWith("multipart/form-data; boundary="), s.contentType());
        assertEquals("true", s.imagesHeader());
        assertEquals("Bearer " + KEY, s.auth());
        String body = s.text();
        String boundary = s.contentType().substring(s.contentType().indexOf('=') + 1);
        // request part, two image parts, closing boundary
        assertEquals(4, body.split("--" + boundary, -1).length - 1);
        assertTrue(body.contains("name=\"request\""));
        assertTrue(body.contains("name=\"asset-0\"; filename=\"asset-0\"\r\nContent-Type: image/png"));
        assertTrue(body.contains("name=\"asset-1\"; filename=\"asset-1\"\r\nContent-Type: image/png"));
        assertTrue(body.contains(new String(PNG_A, StandardCharsets.ISO_8859_1)), "first PNG's bytes are sent");
        assertTrue(body.contains(new String(PNG_B, StandardCharsets.ISO_8859_1)), "second PNG's bytes are sent");

        int start = body.indexOf("\r\n\r\n") + 4;
        String json = body.substring(start, body.indexOf("\r\n--" + boundary, start));
        Map<?, ?> req = (Map<?, ?>) Json.parse(json);
        Map<?, ?> assets = (Map<?, ?>) req.get("assets");
        assertEquals(2, assets.size());
        List<?> pics = (List<?>) ((Map<?, ?>) req.get("state")).get("views");
        assertEquals(2, pics.size());
        for (Object p : pics) {
            String ref = (String) ((Map<?, ?>) p).get("image");
            assertTrue(ref.matches("<image:[0-9a-f]{32}>"), ref);
            assertEquals("image", ((Map<?, ?>) assets.get(ref)).get("type"));
        }
    }

    @Test
    void answerOutsideTheSchemaIsEmpty() throws Exception {
        reply = GOOD.replace("\"workshop\"", "\"throne_room\"");
        assertEquals(Optional.empty(), get(judge(config(), KEY).ask("room_type", SUMMARY, SCHEMA)));
        reply = "not json";
        assertEquals(Optional.empty(), get(judge(config(), KEY).ask("room_type", SUMMARY + " ", SCHEMA)));
        reply = "{\"answers\":{\"type\":{\"choice\":\"kitchen\"}}}"; // "second" missing
        assertEquals(Optional.empty(), get(judge(config(), KEY).ask("room_type", SUMMARY + "  ", SCHEMA)));
    }

    @Test
    void lowConfidenceIsEmpty() throws Exception {
        assertEquals(Optional.empty(), get(judge(config(50, 0.7, 5_000), KEY).ask("room_type", SUMMARY, SCHEMA)));
    }

    @Test
    void missingKeyAnswersEmptyWithoutCalling() throws Exception {
        assertEquals(Optional.empty(), get(judge(config(), null).ask("room_type", SUMMARY, SCHEMA)));
        assertEquals(Optional.empty(), get(judge(config(), "  ").ask("room_type", SUMMARY, SCHEMA)));
        assertTrue(seen.isEmpty());
    }

    @Test
    void onlyFreeTextAnswersEmptyWithoutCalling() throws Exception {
        assertEquals(Optional.empty(), get(judge(config(), KEY).ask("room_type", SUMMARY, Map.of("name", Set.of()))));
        assertTrue(seen.isEmpty());
    }

    @Test
    void cachedAnswerCostsNoCall() throws Exception {
        JevJudge j = judge(config(), KEY);
        get(j.ask("room_type", SUMMARY, SCHEMA));
        get(j.ask("room_type", SUMMARY, SCHEMA));
        assertEquals(1, seen.size());
        assertEquals(1, j.usedToday());
        // the same question with pictures is a different question
        get(j.ask("room_type", SUMMARY, SCHEMA, List.of(new JudgeService.View("v", PNG_A))));
        assertEquals(2, seen.size());
    }

    @Test
    void dailyBudgetStopsCallsUntilTomorrow() throws Exception {
        JevJudge j = judge(config(1, 0.0, 5_000), KEY);
        assertTrue(get(j.ask("room_type", SUMMARY, SCHEMA)).isPresent());
        assertEquals(Optional.empty(), get(j.ask("room_type", "{\"other\":1}", SCHEMA)));
        assertEquals(1, seen.size());
        clock.addAndGet(24L * 60 * 60 * 1000);
        assertTrue(get(j.ask("room_type", "{\"other\":1}", SCHEMA)).isPresent());
        assertEquals(2, seen.size());
    }

    @Test
    void httpErrorIsEmptyAndNotCached() throws Exception {
        JevJudge j = judge(config(), KEY);
        status = 500;
        assertEquals(Optional.empty(), get(j.ask("room_type", SUMMARY, SCHEMA)));
        status = 200;
        assertTrue(get(j.ask("room_type", SUMMARY, SCHEMA)).isPresent());
        assertEquals(2, seen.size());
    }

    @Test
    void timeoutIsEmpty() throws Exception {
        delayMs = 1_500;
        assertEquals(Optional.empty(), get(judge(config(50, 0.0, 300), KEY).ask("room_type", SUMMARY, SCHEMA)));
    }

    @Test
    void imagesTurnedDownFallsBackToText() throws Exception {
        rejectImagesWith = 400;
        JevJudge j = judge(config(), KEY);
        Optional<Map<String, String>> a = get(j.ask("room_type", SUMMARY, SCHEMA,
                List.of(new JudgeService.View("v", PNG_A))));
        assertTrue(a.isPresent());
        assertEquals(2, seen.size());
        assertTrue(seen.get(0).contentType().startsWith("multipart/"));
        assertEquals("application/json", seen.get(1).contentType());
        assertEquals(2, j.usedToday());
    }

    @Test
    void nonImageBytesAreDropped() throws Exception {
        get(judge(config(), KEY).ask("room_type", SUMMARY, SCHEMA,
                List.of(new JudgeService.View("junk", "GIF89a".getBytes(StandardCharsets.US_ASCII)))));
        assertEquals("application/json", seen.get(0).contentType());
    }

    @Test
    void concurrentSameQuestionMakesOneCall() throws Exception {
        delayMs = 200;
        JevJudge j = judge(config(), KEY);
        var f1 = j.ask("room_type", SUMMARY, SCHEMA);
        var f2 = j.ask("room_type", SUMMARY, SCHEMA);
        assertEquals(get(f1), get(f2));
        assertEquals(1, seen.size());
    }

    @Test
    void cacheExpires() {
        AnswerCache c = new AnswerCache(2, 100, clock::get);
        c.put("a", Optional.of(Map.of("type", "kitchen")));
        assertNotNull(c.get("a"));
        clock.addAndGet(101);
        assertNull(c.get("a"));
        c.put("a", Optional.empty());
        c.put("b", Optional.empty());
        c.put("c", Optional.empty());
        assertEquals(2, c.size());
        assertNull(c.get("a"), "least recently used drops first");
    }

    @Test
    void jsonParsesAndQuotes() {
        Object v = Json.parse(" {\"a\":[1,-2.5e1,true,false,null],\"b\":\"x\\\"y\\u00e9\\n\"} ");
        Map<?, ?> m = (Map<?, ?>) v;
        assertEquals(List.of(1.0, -25.0, true, false), ((List<?>) m.get("a")).subList(0, 4));
        assertEquals("x\"yé\n", m.get("b"));
        assertEquals("x\"yé\n", Json.parse(Json.quote("x\"yé\n")));
        assertEquals(List.of(-8180130106109805254L, Long.MAX_VALUE, 9.0E15), Json.parse("[-8180130106109805254,9223372036854775807,9.0E15]"));
        assertFalse(Json.isValid("{\"a\":1} trailing"));
        assertFalse(Json.isValid("{\"a\":}"));
    }
}
