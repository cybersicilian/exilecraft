package com.cybersicilian.exile.rules.judge;

import java.net.URI;

/**
 * The judge's tunables (design bible: Jev, the one judge; HANDOFF decision of 2026-11-28: about 50 calls a day).
 * Exile Core fills this from its server config. The API key is never here: the host supplies it at call time.
 *
 * @param baseUrl        API root; requests go to {@code <baseUrl>/v1/systemone}
 * @param model          model name, e.g. {@code jev-latest}
 * @param timeoutMs      whole-request timeout
 * @param connectTimeoutMs connection timeout
 * @param dailyBudget    HTTP calls allowed per UTC day (cache hits are free)
 * @param cacheSize      answers kept, least recently used dropped first
 * @param cacheTtlMs     how long an answer stays good
 * @param minConfidence  a choice below this confidence counts as no answer (0 accepts any)
 * @param sendImages     false sends every question as text only, even with pictures
 */
public record JevConfig(String baseUrl, String model, long timeoutMs, long connectTimeoutMs, int dailyBudget,
                        int cacheSize, long cacheTtlMs, double minConfidence, boolean sendImages) {

    public static final String KEY_ENV = "TYPESAFE_API_KEY";
    public static final String PATH = "/v1/systemone";

    public static final JevConfig DEFAULTS = new JevConfig(
            "https://api.typesafe.ai",
            "jev-latest",
            20_000,
            5_000,
            50,
            512,
            7L * 24 * 60 * 60 * 1000,
            0.0,
            true);

    public JevConfig {
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://api.typesafe.ai";
        }
        baseUrl = baseUrl.strip();
        while (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        if (model == null || model.isBlank()) {
            model = "jev-latest";
        }
        timeoutMs = Math.max(1, timeoutMs);
        connectTimeoutMs = Math.max(1, connectTimeoutMs);
        dailyBudget = Math.max(0, dailyBudget);
        cacheSize = Math.max(0, cacheSize);
        cacheTtlMs = Math.max(0, cacheTtlMs);
    }

    /** The System One endpoint. */
    public URI endpoint() {
        return URI.create(baseUrl + PATH);
    }
}
