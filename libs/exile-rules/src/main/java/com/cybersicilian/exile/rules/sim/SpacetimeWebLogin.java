package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.judge.Json;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Signs a machine in to a SpacetimeDB account the way {@code spacetime login} does (SpacetimeDB CLI 2.4.1,
 * {@code crates/cli/src/subcommands/login.rs}), for a server that has no CLI login: ask the auth host for a request
 * token, hand a person the sign-in {@link #link()}, wait until the host says they approved it, then trade the web
 * session for the account's SpacetimeDB token. The tokens it receives are never put in an exception's message, so a
 * caller may log what it throws; the link holds only the one-time request token.
 */
public final class SpacetimeWebLogin implements AutoCloseable {
    /** spacetime login's default --auth-host. */
    public static final String AUTH_HOST = "https://spacetimedb.com";
    private static final Duration CONNECT = Duration.ofSeconds(10);
    private static final Duration REQUEST = Duration.ofSeconds(30);

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(CONNECT)
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final String host;
    private final String request;

    private SpacetimeWebLogin(String host) throws IOException {
        this.host = host.endsWith("/") ? host.substring(0, host.length() - 1) : host;
        try {
            this.request = requestToken(send(HttpRequest.newBuilder(URI.create(this.host + "/api/auth/cli/login/request-token"))
                    .POST(HttpRequest.BodyPublishers.noBody())).body());
        } catch (IOException e) {
            http.shutdownNow();
            throw e;
        }
    }

    /** Asks {@code authHost} for a sign-in request. */
    public static SpacetimeWebLogin begin(String authHost) throws IOException {
        return new SpacetimeWebLogin(authHost);
    }

    /** Where a person signs in to approve this request. */
    public String link() {
        return host + "/login/cli?token=" + URLEncoder.encode(request, StandardCharsets.UTF_8);
    }

    /**
     * Waits for the sign-in, asking every {@code every}, and gives the account's SpacetimeDB token. Blocks: never on a
     * game thread. A status check that fails on the way (network, a busy host) is tried again until {@code within}.
     *
     * @throws IOException when nobody signs in within {@code within}, or the host refuses
     */
    public String await(Duration within, Duration every) throws IOException {
        long deadline = System.nanoTime() + within.toNanos();
        String status = host + "/api/auth/cli/status?token=" + URLEncoder.encode(request, StandardCharsets.UTF_8);
        Optional<String> session = Optional.empty();
        while (session.isEmpty()) {
            if (System.nanoTime() > deadline) {
                throw new IOException("nobody signed in within " + within.toMinutes() + " minutes");
            }
            sleep(every);
            HttpResponse<String> r;
            try {
                r = send(HttpRequest.newBuilder(URI.create(status)).GET());
            } catch (IOException e) {
                continue;
            }
            if (r.statusCode() / 100 == 5) continue;
            session = sessionToken(r.body());
        }
        HttpResponse<String> r = send(HttpRequest.newBuilder(URI.create(host + "/api/spacetimedb-token"))
                .header("Authorization", "Bearer " + session.get()).POST(HttpRequest.BodyPublishers.noBody()));
        return accountToken(r.body(), r.statusCode());
    }

    @Override
    public void close() {
        http.shutdownNow();
    }

    /** The request token in {@code {"success":true,"data":{"token":...}}}. */
    static String requestToken(String body) throws IOException {
        Map<String, Object> answer = object(body);
        if (!Boolean.TRUE.equals(answer.get("success"))) throw new IOException("the auth host gave no sign-in request");
        Object token = data(answer).get("token");
        if (!(token instanceof String s) || s.isBlank()) throw new IOException("the auth host gave no sign-in request");
        return s;
    }

    /** The web session once approved; empty while the sign-in waits. */
    static Optional<String> sessionToken(String body) throws IOException {
        Map<String, Object> answer = object(body);
        if (!Boolean.TRUE.equals(answer.get("success"))) throw new IOException("sign-in refused: " + error(answer));
        Map<String, Object> data = data(answer);
        if (!Boolean.TRUE.equals(data.get("approved"))) return Optional.empty();
        if (!(data.get("sessionToken") instanceof String s) || s.isBlank()) {
            throw new IOException("the auth host approved the sign-in but sent no session");
        }
        return Optional.of(s);
    }

    /** The SpacetimeDB token in {@code {"success":true,"data":{"token":...}}}. */
    static String accountToken(String body, int status) throws IOException {
        Map<String, Object> answer;
        try {
            answer = object(body);
        } catch (IOException e) {
            throw new IOException("no SpacetimeDB token: HTTP " + status);
        }
        if (!Boolean.TRUE.equals(answer.get("success"))) throw new IOException("no SpacetimeDB token: " + error(answer));
        Object token = data(answer).get("token");
        if (!(token instanceof String s) || s.isBlank()) throw new IOException("no SpacetimeDB token in the answer");
        return s;
    }

    private static String error(Map<String, Object> answer) {
        return answer.get("error") instanceof String s && !s.isBlank() ? s : "unknown error";
    }

    private HttpResponse<String> send(HttpRequest.Builder b) throws IOException {
        try {
            return http.send(b.timeout(REQUEST).build(), HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        }
    }

    private static void sleep(Duration d) throws IOException {
        try {
            Thread.sleep(d.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        }
    }

    private static Map<String, Object> object(String body) throws IOException {
        try {
            return cast(Json.parse(body));
        } catch (IllegalArgumentException e) {
            throw new IOException("the auth host's answer is not JSON");
        }
    }

    private static Map<String, Object> data(Map<String, Object> answer) throws IOException {
        return cast(answer.get("data"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object o) throws IOException {
        if (o instanceof Map<?, ?> m) return (Map<String, Object>) m;
        throw new IOException("the auth host's answer is missing its data");
    }
}
