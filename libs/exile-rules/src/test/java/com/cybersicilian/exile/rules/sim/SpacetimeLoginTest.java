package com.cybersicilian.exile.rules.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpacetimeLoginTest {
    @TempDir
    Path dir;

    @Test
    void readsTheCliLogin() throws IOException {
        Path cli = dir.resolve("cli.toml");
        Files.writeString(cli, "default_server = \"maincloud\"\nspacetimedb_token = \"abc.def.ghi\"\n\n[[server_configs]]\n");
        assertEquals(Optional.of("abc.def.ghi"), SpacetimeLogin.fromCli(cli));
    }

    @Test
    void noFileOrNoLoginIsNone() throws IOException {
        assertTrue(SpacetimeLogin.fromCli(dir.resolve("missing.toml")).isEmpty());
        Path cli = dir.resolve("cli.toml");
        Files.writeString(cli, "default_server = \"maincloud\"\n");
        assertTrue(SpacetimeLogin.fromCli(cli).isEmpty());
    }

    @Test
    void aStoredLoginIsOwnerOnlyAndReadBack() throws IOException {
        Path f = dir.resolve("exile-sim.account");
        SpacetimeLogin.store(f, "first");
        SpacetimeLogin.store(f, " second ");
        assertEquals(Optional.of("second"), SpacetimeLogin.fromFile(f));
        if (Files.getFileStore(f).supportsFileAttributeView("posix")) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(f)));
        }
        assertTrue(SpacetimeLogin.fromFile(dir.resolve("none")).isEmpty());
        assertFalse(SpacetimeLogin.forget(f, "other"));
        assertTrue(SpacetimeLogin.forget(f, "second"));
        assertFalse(Files.exists(f));
    }

    @Test
    void readsTheAuthHostsAnswers() throws IOException {
        assertEquals("req", SpacetimeWebLogin.requestToken("{\"success\":true,\"data\":{\"token\":\"req\"}}"));
        assertThrows(IOException.class, () -> SpacetimeWebLogin.requestToken("{\"success\":false}"));
        assertTrue(SpacetimeWebLogin.sessionToken("{\"success\":true,\"data\":{\"approved\":false}}").isEmpty());
        assertEquals(Optional.of("sess"),
                SpacetimeWebLogin.sessionToken("{\"success\":true,\"data\":{\"approved\":true,\"sessionToken\":\"sess\"}}"));
        IOException refused = assertThrows(IOException.class,
                () -> SpacetimeWebLogin.sessionToken("{\"success\":false,\"error\":\"expired\"}"));
        assertTrue(refused.getMessage().contains("expired"));
        assertEquals("acct", SpacetimeWebLogin.accountToken("{\"success\":true,\"data\":{\"token\":\"acct\"}}", 200));
        assertThrows(IOException.class, () -> SpacetimeWebLogin.accountToken("<html>", 502));
    }

    /** The whole flow against a stand-in auth host: request, link, a wait, approval, token trade. */
    @Test
    void signsInLikeTheCli() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        List<String> seen = new CopyOnWriteArrayList<>();
        AtomicInteger polls = new AtomicInteger();
        server.createContext("/", ex -> {
            String path = ex.getRequestURI().getPath();
            seen.add(ex.getRequestMethod() + " " + path);
            String body = switch (path) {
                case "/api/auth/cli/login/request-token" -> "{\"success\":true,\"data\":{\"token\":\"r/1\"}}";
                case "/api/auth/cli/status" -> ex.getRequestURI().getQuery().equals("token=r/1") && polls.incrementAndGet() >= 2
                        ? "{\"success\":true,\"data\":{\"approved\":true,\"sessionToken\":\"sess\"}}"
                        : "{\"success\":true,\"data\":{\"approved\":false}}";
                case "/api/spacetimedb-token" -> "Bearer sess".equals(ex.getRequestHeaders().getFirst("Authorization"))
                        ? "{\"success\":true,\"data\":{\"token\":\"acct\"}}" : "{\"success\":false,\"error\":\"no session\"}";
                default -> "{}";
            };
            byte[] out = body.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, out.length);
            try (OutputStream o = ex.getResponseBody()) {
                o.write(out);
            }
        });
        server.start();
        try {
            String host = "http://127.0.0.1:" + server.getAddress().getPort();
            try (SpacetimeWebLogin login = SpacetimeWebLogin.begin(host + "/")) {
                assertEquals(host + "/login/cli?token=r%2F1", login.link());
                assertEquals("acct", login.await(Duration.ofSeconds(10), Duration.ofMillis(10)));
            }
            assertEquals("POST /api/auth/cli/login/request-token", seen.get(0));
            assertEquals("POST /api/spacetimedb-token", seen.get(seen.size() - 1));
            assertTrue(polls.get() >= 2);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void givesUpWhenNobodySignsIn() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            byte[] out = (ex.getRequestURI().getPath().endsWith("request-token")
                    ? "{\"success\":true,\"data\":{\"token\":\"r\"}}" : "{\"success\":true,\"data\":{\"approved\":false}}")
                    .getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, out.length);
            try (OutputStream o = ex.getResponseBody()) {
                o.write(out);
            }
        });
        server.start();
        try (SpacetimeWebLogin login = SpacetimeWebLogin.begin("http://127.0.0.1:" + server.getAddress().getPort())) {
            IOException e = assertThrows(IOException.class, () -> login.await(Duration.ofMillis(100), Duration.ofMillis(10)));
            assertTrue(e.getMessage().startsWith("nobody signed in"), e.getMessage());
        } finally {
            server.stop(0);
        }
    }
}
