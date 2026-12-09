package com.cybersicilian.exile.rules.judge;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JevLiveCheckTest {
    static final String KEY = "sk-live-check-not-real";

    HttpServer server;
    final List<String> imageHeaders = Collections.synchronizedList(new ArrayList<>());
    volatile int status = 200;
    volatile String reply = JevJudgeTest.GOOD;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            ex.getRequestBody().readAllBytes();
            imageHeaders.add(String.valueOf(ex.getRequestHeaders().getFirst(JevProtocol.IMAGES_HEADER)));
            byte[] out = reply.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(status, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private int run(Map<String, String> env, List<String> args, StringBuilder printed) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int code = JevLiveCheck.run(env, args, HttpClient.newHttpClient(), new PrintStream(bytes, true, StandardCharsets.UTF_8));
        printed.append(bytes.toString(StandardCharsets.UTF_8));
        return code;
    }

    private Map<String, String> env() {
        return Map.of(JevConfig.KEY_ENV, KEY, "TYPESAFE_BASE_URL", "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Test
    void validChoicesWithAndWithoutPicturesPass() throws IOException {
        StringBuilder out = new StringBuilder();
        assertEquals(0, run(env(), List.of(), out));
        assertEquals(List.of("null", "true"), imageHeaders, "text first, then the drawn room as an image");
        assertTrue(out.toString().contains("PASS"));
        assertFalse(out.toString().contains(KEY));
    }

    @Test
    void aRefusalFailsAndNeverEchoesTheKey() throws IOException {
        status = 422;
        reply = "{\"error\":\"bad key " + KEY + "\"}";
        StringBuilder out = new StringBuilder();
        assertEquals(1, run(env(), List.of("--probe-rejection"), out));
        assertEquals(3, imageHeaders.size(), "text, pictures, and the corrupt-picture probe");
        assertTrue(out.toString().contains("HTTP 422"));
        assertFalse(out.toString().contains(KEY));
    }

    @Test
    void noKeyMeansNoCall() throws IOException {
        StringBuilder out = new StringBuilder();
        assertEquals(2, run(Map.of(), List.of(), out));
        assertTrue(imageHeaders.isEmpty());
    }

    @Test
    void theDrawnRoomIsAPng() throws IOException {
        assertEquals("image/png", JevProtocol.imageType(JevLiveCheck.drawnRoom()));
    }
}
