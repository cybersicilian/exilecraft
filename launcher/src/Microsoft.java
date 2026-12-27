package exile;

import com.google.gson.*;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Public desktop OAuth client, system browser and a short-lived loopback listener.
 * Microsoft tokens never reach the desktop. Exilecraft sessions live only in memory. */
final class Microsoft {
    interface Browser { void open(URI uri) throws Exception; }
    private static final SecureRandom RNG = new SecureRandom();
    private final HttpClient client;
    private final URI endpoint;
    private final String expectedClient;
    final String mode;
    private volatile String session;
    private volatile long expires;
    private volatile CompletableFuture<String> waiting;

    Microsoft(HttpClient client, URI origin, JsonObject data) throws IOException {
        this.client = client;
        endpoint = origin.resolve("/v1/auth/");
        expectedClient = data.has("client") ? data.get("client").getAsString() : "";
        mode = data.has("mode") ? data.get("mode").getAsString() : "";
        if (!expectedClient.matches("[a-f0-9A-F-]{36}") || !Set.of("minecraft","microsoft").contains(mode))
            throw new IOException("Set the registered app client and identity mode in delivery.json");
    }
    boolean signedIn() { return session!=null && expires>System.currentTimeMillis(); }
    void clear() { session=null; expires=0; }
    void cancel() { var f=waiting; if(f!=null) f.cancel(false); }
    String token() throws IOException {
        if (!signedIn()) throw new IOException("Sign in with Microsoft to check this channel.");
        return session;
    }
    private static String challenge(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    private static String random() {
        byte[] bytes = new byte[32];
        RNG.nextBytes(bytes);
        return challenge(bytes);
    }
    private static String encode(String value) { return URLEncoder.encode(value,UTF_8); }

    private JsonObject call(String path, Map<String,Object> grant) throws IOException, InterruptedException {
        var req=HttpRequest.newBuilder(endpoint.resolve(path)).timeout(Duration.ofSeconds(35));
        if (path.equals("logout") && session!=null) req.header("Authorization","Bearer "+session);
        if (grant!=null) req.header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(Release.JSON.toJson(grant)));
        var reply=client.send(req.build(),HttpResponse.BodyHandlers.ofInputStream());
        var data=Release.parse(reply.body(),8192);
        if (reply.statusCode()==403 && data.has("subject"))
            throw new IOException("This verified "+(mode.equals("minecraft") ? "Minecraft Java UUID" : "Microsoft ID")+
                    " is not on the friends list.\n"+data.get("subject").getAsString());
        if (reply.statusCode()!=200) throw new IOException("Cannot verify "+(mode.equals("minecraft") ?
                "Minecraft Java ownership and profile." : "Microsoft identity."));
        return data;
    }
    void logout() throws IOException, InterruptedException {
        try { if (session!=null) call("logout",Map.of()); }
        finally { clear(); }
    }
    void signIn(Browser browser) throws Exception {
        clear();
        var config=call("config",null);
        String scope=mode.equals("minecraft") ? "XboxLive.signin" : "https://graph.microsoft.com/User.Read";
        if (!mode.equals(config.get("kind").getAsString()) || !expectedClient.equals(config.get("client").getAsString())
                || !scope.equals(config.get("scope").getAsString())) throw new IOException("Registration or access mode changed");
        String state=random(), verifier=random();
        String proof=challenge(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(UTF_8)));
        var pending = new CompletableFuture<String>();
        HttpServer local=HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(),0),4);
        int port=local.getAddress().getPort();
        String callback="http://localhost:"+port+"/";
        local.createContext("/",exchange -> {
            try (exchange) {
                Map<String,String> fields=new HashMap<>();
                String raw=exchange.getRequestURI().getRawQuery();
                if (raw!=null && raw.length()<8192) for (String pair:raw.split("&")) {
                    int eq=pair.indexOf('=');
                    if (eq>0) fields.put(pair.substring(0,eq),URLDecoder.decode(pair.substring(eq+1),UTF_8));
                }
                boolean match=exchange.getRequestMethod().equals("GET") && exchange.getRequestURI().getPath().equals("/")
                        && state.equals(fields.get("state")) && exchange.getRemoteAddress().getAddress().isLoopbackAddress();
                byte[] text=(match ? "Return to Exilecraft. You can close this tab." : "Invalid sign-in response.").getBytes(UTF_8);
                exchange.getResponseHeaders().add("Cache-Control","no-store");
                exchange.getResponseHeaders().add("Referrer-Policy","no-referrer");
                exchange.getResponseHeaders().add("Content-Type","text/plain; charset=utf-8");
                exchange.sendResponseHeaders(match ? 200 : 400,text.length);
                exchange.getResponseBody().write(text);
                if (match) pending.complete(fields.get("code"));
            }
        });
        waiting=pending;
        local.start();
        String code;
        try {
            browser.open(URI.create("https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize?client_id="+
                    expectedClient+"&response_type=code&response_mode=query&redirect_uri="+encode(callback)+
                    "&scope="+encode(scope)+"&state="+state+"&code_challenge_method=S256&code_challenge="+proof));
            code=pending.get(180,TimeUnit.SECONDS);
        } catch (TimeoutException | CancellationException e) { throw new IOException("Sign-in cancelled or expired"); }
        finally { local.stop(0); waiting=null; }
        if (code==null) throw new IOException("Sign-in cancelled");
        var result=call("exchange",Map.of("code",code,"port",port,"verifier",verifier));
        if (!mode.equals(result.get("kind").getAsString())) throw new IOException("Unexpected identity mode");
        expires=result.get("expires").getAsLong();
        session=result.get("token").getAsString();
    }
}
