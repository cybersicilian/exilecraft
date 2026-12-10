package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.judge.Json;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SpacetimeDB over plain HTTP: an identity, reducer calls, and reads of public views by SQL (there is no Java SDK).
 * Whole numbers come back exact, 64-bit ones too; doubles may lose bits, so a database it reads sends none that matter.
 */
public final class SpacetimeLink implements SimWire {
    private static final Duration CONNECT = Duration.ofSeconds(10);
    private static final Duration REQUEST = Duration.ofSeconds(60);
    private static final int OK = 200;
    private static final int REDUCER_REFUSED = 530;
    /** No such reducer (or database): an older module than the call. */
    private static final int NO_SUCH = 404;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(CONNECT)
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final String base;
    private final String database;
    private final String token;

    /** @param token what {@link #token()} gave before, or blank for an identity made now */
    public SpacetimeLink(String base, String database, String token) throws IOException {
        this.base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        this.database = database;
        this.token = token.isBlank() ? newIdentity() : token;
    }

    private String newIdentity() throws IOException {
        HttpResponse<String> r = send(HttpRequest.newBuilder(URI.create(base + "/v1/identity")), "");
        if (r.statusCode() != OK) throw new IOException("no identity: HTTP " + r.statusCode());
        return (String) object(json(r.body())).get("token");
    }

    @Override
    public String token() {
        return token;
    }

    @Override
    public Answer call(String reducer, List<Object> args) throws IOException {
        HttpResponse<String> r = send(asMe("/call/" + reducer), Json.write(args));
        int status = r.statusCode();
        if (status == OK) return Answer.DONE;
        // 530 is also a proxy's "no origin", which answers with a page.
        boolean said = status == REDUCER_REFUSED ? !r.body().stripLeading().startsWith("<") : status / 100 == 4
                && status != 408 && status != 429;
        if (!said) throw new IOException(reducer + ": HTTP " + status);
        return new Answer(r.body().isBlank() ? "HTTP " + status : r.body(), status == NO_SUCH);
    }

    @Override
    public List<Map<String, Object>> rows(String view) throws IOException {
        HttpResponse<String> r = send(asMe("/sql"), "SELECT * FROM " + view);
        if (r.statusCode() != OK) throw new IOException(view + ": HTTP " + r.statusCode());
        Map<String, Object> answer = object(list(json(r.body())).get(0));
        List<String> names = new ArrayList<>();
        for (Object e : list(object(answer.get("schema")).get("elements"))) {
            names.add((String) object(object(e).get("name")).get("some"));
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object row : list(answer.get("rows"))) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (int i = 0; i < names.size(); i++) m.put(names.get(i), list(row).get(i));
            out.add(m);
        }
        return out;
    }

    @Override
    public void close() {
        http.shutdownNow();
    }

    /**
     * Publishes a module to {@code database}: made if new, updated in place if not (a breaking schema change is refused).
     * Maincloud makes and updates databases only for a SpacetimeDB account, so {@code accountToken} is an account's
     * ({@link SpacetimeLogin}); the database is that account's.
     */
    public static void publish(String base, String database, byte[] wasm, String accountToken) throws IOException {
        String at = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(CONNECT)
                .followRedirects(HttpClient.Redirect.NEVER).build();
        try {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(at + "/v1/database/" + database))
                    .timeout(Duration.ofMinutes(3)).header("Authorization", "Bearer " + accountToken)
                    .header("Content-Type", "application/wasm").PUT(HttpRequest.BodyPublishers.ofByteArray(wasm)).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() / 100 != 2) {
                String why = r.body().strip();
                throw new IOException("publish: HTTP " + r.statusCode() + (why.isEmpty() ? "" : ": " + why));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        } finally {
            http.shutdownNow();
        }
    }

    private HttpRequest.Builder asMe(String path) {
        return HttpRequest.newBuilder(URI.create(base + "/v1/database/" + database + path))
                .header("Authorization", "Bearer " + token).header("Content-Type", "application/json");
    }

    private HttpResponse<String> send(HttpRequest.Builder b, String body) throws IOException {
        try {
            return http.send(b.timeout(REQUEST).POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                    HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        }
    }

    private static Object json(String text) throws IOException {
        try {
            return Json.parse(text);
        } catch (IllegalArgumentException e) {
            throw new IOException("not an answer", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object o) throws IOException {
        if (o instanceof Map<?, ?> m) return (Map<String, Object>) m;
        throw new IOException("not an answer");
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object o) throws IOException {
        if (o instanceof List<?> l) return (List<Object>) l;
        throw new IOException("not an answer");
    }
}
