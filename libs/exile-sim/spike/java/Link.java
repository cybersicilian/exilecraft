import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** The smallest link to SpacetimeDB from plain Java: an identity, reducer calls over HTTP, rows over the JSON WebSocket. */
final class Link {
    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    final String host, db, token, identity;

    Link(String host, String db) throws Exception {
        this.host = host;
        this.db = db;
        HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create("http://" + host + "/v1/identity"))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
        identity = o.get("identity").getAsString();
        token = o.get("token").getAsString();
    }

    HttpResponse<String> call(String reducer, Object... args) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create("http://" + host + "/v1/database/" + db + "/call/" + reducer))
                .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(new Gson().toJson(args))).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    WebSocket subscribe(Consumer<String> onMessage, String... queries) throws Exception {
        return subscribeAs("v1.json.spacetimedb", onMessage, queries);
    }

    WebSocket subscribeAs(String protocol, Consumer<String> onMessage, String... queries) throws Exception {
        WebSocket ws = HTTP.newWebSocketBuilder().subprotocols(protocol).header("Authorization", "Bearer " + token)
                .buildAsync(URI.create("ws://" + host + "/v1/database/" + db + "/subscribe?compression=None"),
                        new WebSocket.Listener() {
                            final StringBuilder buf = new StringBuilder();
                            public CompletionStage<?> onText(WebSocket w, CharSequence d, boolean last) {
                                buf.append(d);
                                if (last) { onMessage.accept(buf.toString()); buf.setLength(0); }
                                w.request(1);
                                return null;
                            }
                            public CompletionStage<?> onClose(WebSocket w, int c, String why) {
                                onMessage.accept("CLOSED " + c + " " + why);
                                return null;
                            }
                            public void onError(WebSocket w, Throwable t) { onMessage.accept("ERROR " + t); }
                        }).get(10, TimeUnit.SECONDS);
        JsonObject sub = new JsonObject(), body = new JsonObject();
        JsonArray q = new JsonArray();
        for (String s : queries) q.add(s);
        body.add("query_strings", q);
        body.addProperty("request_id", 1);
        sub.add("Subscribe", body);
        ws.sendText(sub.toString(), true);
        return ws;
    }
}
