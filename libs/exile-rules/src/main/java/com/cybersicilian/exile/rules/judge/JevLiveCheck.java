package com.cybersicilian.exile.rules.judge;

import com.cybersicilian.exile.rules.JudgeService;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Checks Jev's wire shape against the live endpoint (#79 item 5), on the server host with the real key. It sends a
 * room question through {@link JevProtocol} twice, as text and with room pictures, both uncompressed (the JDK has no
 * zstd), and reports each status, request id and whether the answer is a valid choice. {@code --probe-rejection}
 * spends a third call on a corrupt picture to learn which code System One refuses images with. Each run spends two or
 * three calls of the key's quota; Exile Core's daily budget is not involved.
 *
 * <p>Run from the server's mods folder (Exile Core's jar holds these classes):
 * {@code java -cp exile_core-<version>.jar com.cybersicilian.exile.rules.judge.JevLiveCheck [--image room.png]...
 * [--model jev-latest] [--probe-rejection]}. The key is read from {@code TYPESAFE_API_KEY} and only ever put in the
 * Authorization header; nothing here prints it. Exit 0 when both questions came back with a valid choice.
 */
public final class JevLiveCheck {
    static final String QUESTION = "room_type";
    static final Set<String> TYPES = Set.of("kitchen", "bedroom", "workshop", "storeroom");
    static final Map<String, Set<String>> SCHEMA = Map.of("type", TYPES, "second", TYPES);
    static final String SUMMARY = "{\"room\":{\"volume\":48,\"furniture\":{\"stove\":1,\"table\":1,\"bed\":1,"
            + "\"storage\":2}},\"rules_guess\":\"kitchen\",\"rules_second\":\"bedroom\"}";

    private JevLiveCheck() {}

    public static void main(String[] args) throws IOException {
        System.exit(run(System.getenv(), List.of(args), HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build(), System.out));
    }

    /** The whole check; returns the exit code. {@code env} supplies the key and an optional base URL. */
    static int run(Map<String, String> env, List<String> args, HttpClient http, PrintStream out) throws IOException {
        String key = env.get(JevConfig.KEY_ENV);
        if (key == null || key.isBlank()) {
            out.println("No " + JevConfig.KEY_ENV + " in the environment: nothing sent.");
            return 2;
        }
        String model = JevConfig.DEFAULTS.model();
        boolean probe = false;
        List<JudgeService.View> views = new ArrayList<>();
        for (int i = 0; i < args.size(); i++) {
            switch (args.get(i)) {
                case "--model" -> model = args.get(++i);
                case "--image" -> {
                    Path p = Path.of(args.get(++i));
                    views.add(new JudgeService.View(p.getFileName().toString(), Files.readAllBytes(p)));
                }
                case "--probe-rejection" -> probe = true;
                default -> {
                    out.println("Unknown argument " + args.get(i)
                            + "; use --image <png|jpg>, --model <name>, --probe-rejection");
                    return 2;
                }
            }
        }
        if (views.isEmpty()) {
            views.add(new JudgeService.View("view 1 of 1, a drawn test room", drawnRoom()));
        }
        JevConfig config = new JevConfig(env.get("TYPESAFE_BASE_URL"), model, 60_000, 10_000, 0, 0, 0, 0, true);
        out.println("Endpoint " + config.endpoint() + ", model " + model + ", key present (not shown)");

        boolean text = ask(http, config, key.strip(), "text only", List.of(), out);
        boolean pictures = ask(http, config, key.strip(), views.size() + " picture(s)", views, out);
        if (probe) {
            byte[] corrupt = {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0, 'n', 'o', 'p', 'e'};
            ask(http, config, key.strip(), "corrupt picture (expect a refusal)",
                    List.of(new JudgeService.View("corrupt", corrupt)), out);
        }
        out.println(text && pictures ? "PASS: both questions returned a valid choice" : "FAIL: see above");
        return text && pictures ? 0 : 1;
    }

    /** One call; prints what came back, and returns true for a valid choice. */
    private static boolean ask(HttpClient http, JevConfig config, String key, String what,
                               List<JudgeService.View> views, PrintStream out) {
        Optional<JevProtocol.Body> body = JevProtocol.build(config.model(), QUESTION, SUMMARY, SCHEMA, views);
        if (body.isEmpty()) {
            out.println("[" + what + "] request not built");
            return false;
        }
        HttpRequest.Builder req = HttpRequest.newBuilder(config.endpoint())
                .timeout(Duration.ofMillis(config.timeoutMs()))
                .header("Authorization", "Bearer " + key)
                .header("Accept", "application/json")
                .header("Content-Type", body.get().contentType())
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.get().bytes()));
        if (body.get().images() > 0) {
            req.header(JevProtocol.IMAGES_HEADER, "true");
        }
        try {
            HttpResponse<String> res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
            String id = res.headers().firstValue("x-typesafe-request-id").orElse("-");
            Optional<Map<String, String>> answer = res.statusCode() == 200
                    ? JevProtocol.parse(res.body(), SCHEMA, 0) : Optional.empty();
            out.println("[" + what + "] HTTP " + res.statusCode() + ", " + body.get().bytes().length
                    + " bytes sent, request id " + id + ", "
                    + answer.map(a -> "valid choice " + a).orElse("no valid choice"));
            if (answer.isEmpty()) {
                out.println("  reply: " + clip(res.body().replace(key, "<key>")));
            }
            return answer.isPresent();
        } catch (IOException | InterruptedException e) {
            out.println("[" + what + "] failed: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /** A small PNG of a room: floor, back wall, a stove and a bed, so the picture is plausible, not blank. */
    static byte[] drawnRoom() throws IOException {
        BufferedImage img = new BufferedImage(128, 96, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x8a6a44));
        g.fillRect(0, 0, 128, 96);
        g.setColor(new Color(0x5b4a3a));
        g.fillRect(0, 60, 128, 36);
        g.setColor(new Color(0x444444));
        g.fillRect(12, 34, 26, 26);
        g.setColor(new Color(0xff8a2a));
        g.fillRect(18, 46, 14, 8);
        g.setColor(new Color(0xb22222));
        g.fillRect(78, 48, 40, 14);
        g.dispose();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bytes);
        return bytes.toByteArray();
    }

    private static String clip(String s) {
        String one = s.replaceAll("\\s+", " ").strip();
        return one.length() > 300 ? one.substring(0, 300) + "..." : one;
    }
}
