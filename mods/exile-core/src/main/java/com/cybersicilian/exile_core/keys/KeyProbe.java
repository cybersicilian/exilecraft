package com.cybersicilian.exile_core.keys;

import com.cybersicilian.exile.rules.ai.ClaudeWire;
import com.cybersicilian.exile.rules.ai.OpenAiWriter;
import com.cybersicilian.exile.rules.judge.JevConfig;
import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile_core.keys.WorldKeys.Provider;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** A fixed diagnostic, never a gameplay request. Only a closed set of outcomes can reach the player. */
public final class KeyProbe {
    public enum Result {
        STATUS, SAVED, CLEARED, SELECTED, VALID, DENIED, INVALID, REJECTED, LIMIT, NETWORK,
        UNEXPECTED, UNAVAILABLE, MODEL, BUSY, STORAGE, CHANGED, INSECURE
    }
    private KeyProbe() {}

    static HttpRequest request(Provider provider, String model, String key) {
        var b = HttpRequest.newBuilder().timeout(Duration.ofSeconds(15)).header("Accept", "application/json");
        if (provider == Provider.JEV) {
            return b.uri(JevConfig.DEFAULTS.endpoint().resolve("/v1/models"))
                    .header("Authorization", "Bearer " + key).GET().build();
        }
        if (!model.matches("[A-Za-z0-9_:-][A-Za-z0-9._:-]{0,159}")) throw new IllegalArgumentException();
        String path = "/v1/models/" + model;
        if (provider == Provider.OPENAI)
            return b.uri(OpenAiWriter.ENDPOINT.resolve(path)).header("Authorization", "Bearer " + key).GET().build();
        return b.uri(ClaudeWire.ENDPOINT.resolve(path)).header("x-api-key", key)
                .header("anthropic-version", ClaudeWire.VERSION).GET().build();
    }

    static Result classify(Provider provider, String name, int code, String body) {
        if (code == 401 || code == 403) return Result.REJECTED;
        if (code == 404) return Result.MODEL;
        if (code == 429) return Result.LIMIT;
        if (code != 200) return Result.UNAVAILABLE;
        try {
            if (!(Json.parse(body) instanceof Map<?, ?> model)) return Result.UNEXPECTED;
            if (provider == Provider.JEV) {
                if (!(model.get("models") instanceof List<?> models)) return Result.UNEXPECTED;
                return models.stream().anyMatch(m -> m instanceof Map<?, ?> item && name.equals(item.get("name")))
                        ? Result.VALID : Result.MODEL;
            }
            if (model.get("id") instanceof String id && !id.isBlank()
                    && "model".equals(model.get(provider == Provider.OPENAI ? "object" : "type"))) return Result.VALID;
        } catch (RuntimeException ignored) {
            // Never return a response body, parsing error or provider message.
        }
        return Result.UNEXPECTED;
    }

    static CompletableFuture<Result> run(HttpClient http, Provider provider, String model, String key) {
        try {
            return http.sendAsync(request(provider, model, key), HttpResponse.BodyHandlers.ofString())
                    .orTimeout(16, TimeUnit.SECONDS)
                    .thenApply(r -> classify(provider, model, r.statusCode(), r.body()))
                    .exceptionally(error -> Result.NETWORK);
        } catch (RuntimeException ignored) {
            return CompletableFuture.completedFuture(Result.UNAVAILABLE);
        }
    }
}
