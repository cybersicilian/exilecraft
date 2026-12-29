package com.cybersicilian.exile.rules.judge;

import com.cybersicilian.exile.rules.JudgeService;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Jev, TypeSafe System One, as the pack's {@link JudgeService} (design bible: Jev, the one judge). Exile Core installs
 * one on the server. Asynchronous and never throwing: every failure (no key, over budget, timeout, HTTP error,
 * an answer outside the schema) completes with an empty answer, which means "use the rules".
 *
 * <p>Pictures are sent as images ({@link JevProtocol}). If System One turns the images down (HTTP 400, 413, 415 or
 * 422) a question supporting text-only state is retried once if the budget allows.
 *
 * <p>The key comes from {@code keySource} on every call; it
 * is only ever put in the Authorization header, never logged or stored.
 */
public final class JevJudge implements JudgeService, AutoCloseable {
    private final JevConfig config;
    private final Supplier<String> keySource;
    private final HttpClient http;
    private final AnswerCache cache;
    private final DailyBudget budget;
    private final Consumer<String> log;
    private final Map<String, CompletableFuture<Optional<Map<String, String>>>> inFlight = new ConcurrentHashMap<>();

    /**
     * @param keySource returns the API key, or null/blank when there is none
     * @param log       one-line notes on failures (status codes and reasons only, never the key)
     */
    public JevJudge(JevConfig config, Supplier<String> keySource, HttpClient http, LongSupplier clockMs,
                    Consumer<String> log) {
        this.config = config;
        this.keySource = keySource;
        this.http = http;
        this.cache = new AnswerCache(config.cacheSize(), config.cacheTtlMs(), clockMs);
        this.budget = new DailyBudget(config.dailyBudget(), clockMs);
        this.log = log == null ? s -> {} : log;
    }

    /** The production judge: system clock, the environment's key, a fresh HTTP client. */
    public static JevJudge fromEnvironment(JevConfig config, Consumer<String> log) {
        return create(config, () -> System.getenv(JevConfig.KEY_ENV), log);
    }

    public static JevJudge create(JevConfig config, Supplier<String> key, Consumer<String> log) {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(config.connectTimeoutMs()))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        return new JevJudge(config, key, http, System::currentTimeMillis, log);
    }

    /** True when the environment holds a key (it is not read further). */
    public static boolean keyPresent() {
        String k = System.getenv(JevConfig.KEY_ENV);
        return k != null && !k.isBlank();
    }

    @Override
    public CompletableFuture<Optional<Map<String, String>>> ask(String question, String summary,
                                                               Map<String, Set<String>> schema) {
        return ask(question, summary, schema, List.of());
    }

    @Override
    public CompletableFuture<Optional<Map<String, String>>> ask(String question, String summary,
                                                               Map<String, Set<String>> schema, List<View> views) {
        try {
            List<View> pics = config.sendImages() && views != null ? List.copyOf(views) : List.of();
            String key = JevProtocol.cacheKey(question, summary, schema, pics);
            Optional<Map<String, String>> cached = cache.get(key);
            if (cached != null) {
                return CompletableFuture.completedFuture(cached);
            }
            CompletableFuture<Optional<Map<String, String>>> running = inFlight.get(key);
            if (running != null) {
                return running;
            }
            String apiKey = keySource.get();
            if (apiKey == null || apiKey.isBlank()) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            Optional<JevProtocol.Body> body = JevProtocol.build(config.model(), question, summary, schema, pics);
            if (body.isEmpty()) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            CompletableFuture<Optional<Map<String, String>>> call = new CompletableFuture<>();
            CompletableFuture<Optional<Map<String, String>>> other = inFlight.putIfAbsent(key, call);
            if (other != null) {
                return other;
            }
            send(apiKey.strip(), body.get(), question, summary, schema)
                    .exceptionally(t -> {
                        log.accept("Jev call failed: " + t.getClass().getSimpleName());
                        return null;
                    })
                    .thenAccept(answer -> {
                        // null = no usable reply (network, HTTP error, budget): not cached, asked again later.
                        if (answer != null) {
                            cache.put(key, answer);
                        }
                        inFlight.remove(key);
                        call.complete(answer == null ? Optional.empty() : answer);
                    });
            return call;
        } catch (RuntimeException e) {
            log.accept("Jev request not built: " + e.getClass().getSimpleName());
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }

    /**
     * The question with each choice's confidence ({@link JudgeService#askScored}). One call, taken from the daily
     * budget, read whatever {@code min_confidence} is set to (the asker has its own bar), and not cached. Never
     * throws: no key, no budget, a timeout or an answer outside the schema is an empty answer.
     */
    @Override
    public CompletableFuture<Optional<Map<String, Scored>>> askScored(String question, String summary,
                                                                     Map<String, Set<String>> schema) {
        try {
            String apiKey = keySource.get();
            if (apiKey == null || apiKey.isBlank()) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            Optional<JevProtocol.Body> body = JevProtocol.build(config.model(), question, summary, schema, List.of());
            if (body.isEmpty()) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            return this.<Optional<Map<String, Scored>>>send(apiKey.strip(), body.get(), question, summary, schema,
                            reply -> JevProtocol.parseScored(reply, schema))
                    .exceptionally(t -> {
                        log.accept("Jev call failed: " + t.getClass().getSimpleName());
                        return null;
                    })
                    .thenApply(answer -> answer == null ? Optional.<Map<String, Scored>>empty() : answer);
        } catch (RuntimeException e) {
            log.accept("Jev request not built: " + e.getClass().getSimpleName());
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }

    public int usedToday() {
        return budget.usedToday();
    }

    /** Stops the HTTP client; calls still running complete empty. */
    @Override
    public void close() {
        http.shutdownNow();
    }

    @Override public boolean canCompareImages() {
        return config.sendImages() && checksRemaining() > 0;
    }

    @Override public int checksRemaining() {
        if (usedToday() >= dailyBudget()) return 0;
        try {
            String key = keySource.get();
            return key == null || key.isBlank() ? 0 : Math.max(0, dailyBudget() - usedToday());
        } catch (RuntimeException unavailable) {
            return 0;
        }
    }

    public int dailyBudget() {
        return budget.cap();
    }

    /** Completes with the parsed answer, or null when there was no usable reply. */
    private CompletableFuture<Optional<Map<String, String>>> send(String apiKey, JevProtocol.Body body, String question,
                                                                 String summary, Map<String, Set<String>> schema) {
        return send(apiKey, body, question, summary, schema,
                reply -> JevProtocol.parse(reply, schema, config.minConfidence()));
    }

    /** {@link #send}, with the reply read by {@code parse}; null when there was no usable reply. */
    private <T> CompletableFuture<T> send(String apiKey, JevProtocol.Body body, String question, String summary,
                                          Map<String, Set<String>> schema, java.util.function.Function<String, T> parse) {
        if (!budget.tryTake()) {
            log.accept("Jev daily budget spent (" + budget.cap() + ")");
            return CompletableFuture.completedFuture(null);
        }
        HttpRequest.Builder req = HttpRequest.newBuilder(config.endpoint())
                .timeout(Duration.ofMillis(config.timeoutMs()))
                .header("Authorization", "Bearer " + apiKey)
                .header("Accept", "application/json")
                .header("Content-Type", body.contentType())
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.bytes()));
        if (body.images() > 0) {
            req.header(JevProtocol.IMAGES_HEADER, "true");
        }
        return http.sendAsync(req.build(), HttpResponse.BodyHandlers.ofString())
                .orTimeout(config.timeoutMs() + 1_000, TimeUnit.MILLISECONDS)
                .thenCompose(res -> {
                    int code = res.statusCode();
                    if (code == 200) {
                        return CompletableFuture.completedFuture(parse.apply(res.body()));
                    }
                    log.accept("Jev answered HTTP " + code + (body.images() > 0 ? " (with images)" : ""));
                    if (body.images() > 0 && (code == 400 || code == 413 || code == 415 || code == 422)) {
                        Optional<JevProtocol.Body> text = JevProtocol.build(config.model(), question, summary, schema,
                                List.of());
                        return text.isPresent() ? send(apiKey, text.get(), question, summary, schema, parse)
                                : CompletableFuture.<T>completedFuture(null);
                    }
                    return CompletableFuture.<T>completedFuture(null);
                });
    }
}
