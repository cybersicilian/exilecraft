package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.judge.Json;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The writer's wire format on Claude (docs/exile-ai.md § Cost and budgets, #1656): one Messages API request as JSON
 * text, and the reply read back to a {@link Piece}. Pure text in and out, with the rules library's own {@link Json},
 * so it is tested without a network; {@link ClaudeHttpWriter} sends it with the JDK's HTTP client (Ian, 2026-12-14:
 * plain {@code java.net.http}, no new dependency).
 *
 * <p>The request: the house rules ({@link WriterPrompt#RULES}) open the system prompt, then the world's bible
 * ({@link WorldBible}, #3464) when the world has one, with the cache breakpoint on the last of them (the rules alone
 * are under the smallest prefix the API caches). The sheet, brief and rewrite note are the one user turn. The answer
 * is held to {@link #SCHEMA} (structured outputs, {@code output_config.format}), so it parses or it is nothing.
 * Thinking is adaptive; {@code effort} sets its depth. No sampling settings are sent: the API version here turns a
 * request with any of them down.
 */
public final class ClaudeWire {
    /** The Messages API. The key is only ever sent here. */
    public static final URI ENDPOINT = URI.create("https://api.anthropic.com/v1/messages");
    /** The {@code anthropic-version} header. */
    public static final String VERSION = "2026-10-21";
    /** Room for adaptive thinking and a long piece; not streamed, so kept well under what a request can wait for. */
    public static final int MAX_TOKENS = 16_000;

    /** What the answer must be: the text, and its claims, each with the id of the fact it rests on. */
    static final Map<String, Object> SCHEMA = schema();

    private ClaudeWire() {
    }

    /**
     * One request's body.
     *
     * @param model  the writer model, as {@code [ai] writer_model} names it
     * @param effort "low" up to "max"
     * @param bible  the world's bible as the save keeps it; null or blank while it has none
     * @param user   the sheet, brief and rewrite note ({@link WriterPrompt#request})
     */
    public static String body(String model, String effort, String bible, String user) {
        return Json.write(params(model, effort, bible, user));
    }

    static Map<String, Object> params(String model, String effort, String bible, String user) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("max_tokens", MAX_TOKENS);
        body.put("thinking", Map.of("type", "adaptive"));
        Map<String, Object> format = new LinkedHashMap<>();
        format.put("type", "json_schema");
        format.put("schema", SCHEMA);
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("effort", effort);
        output.put("format", format);
        body.put("output_config", output);
        body.put("system", system(bible));
        Map<String, Object> turn = new LinkedHashMap<>();
        turn.put("role", "user");
        turn.put("content", user);
        body.put("messages", List.of(turn));
        return body;
    }

    /** The system blocks: the rules, then the bible when there is one; the cache breakpoint is on the last. */
    static List<Map<String, Object>> system(String bible) {
        List<Map<String, Object>> blocks = new ArrayList<>();
        blocks.add(block(WriterPrompt.RULES));
        if (bible != null && !bible.isBlank()) blocks.add(block(bible));
        blocks.get(blocks.size() - 1).put("cache_control", Map.of("type", "ephemeral"));
        return blocks;
    }

    private static Map<String, Object> block(String text) {
        Map<String, Object> block = new LinkedHashMap<>();
        block.put("type", "text");
        block.put("text", text);
        return block;
    }

    private static Map<String, Object> schema() {
        Map<String, Object> claim = object(Map.of("text", Map.of("type", "string"), "fact", Map.of("type", "string")),
                List.of("text", "fact"));
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("type", "array");
        claims.put("items", claim);
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("text", Map.of("type", "string"));
        properties.put("claims", claims);
        return object(properties, List.of("text", "claims"));
    }

    private static Map<String, Object> object(Map<String, Object> properties, List<String> required) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("type", "object");
        Map<String, Object> ordered = new LinkedHashMap<>();
        for (String key : required) ordered.put(key, properties.get(key));
        o.put("properties", ordered);
        o.put("required", required);
        o.put("additionalProperties", Boolean.FALSE);
        return o;
    }

    /**
     * What one answered call held.
     *
     * @param piece      the piece; empty for a refusal, a cut-off answer, or one that is not the schema's JSON
     * @param stopReason the API's {@code stop_reason}, or empty when the reply had none
     * @param usage      what the call cost
     */
    public record Reply(Optional<Piece> piece, String stopReason, Usage usage) {
        static final Reply NOTHING = new Reply(Optional.empty(), "", Usage.NONE);
    }

    /** Token counts of one call: {@code cacheRead} above zero shows the rules and bible were read from the cache. */
    public record Usage(long input, long cacheRead, long cacheWritten, long output) {
        static final Usage NONE = new Usage(0, 0, 0, 0);
    }

    /**
     * Reads a 200 reply. Never throws: anything that is not a finished answer ({@code stop_reason} "end_turn") whose
     * first text block is the schema's JSON gives no piece, and the template stands.
     */
    public static Reply parse(String reply) {
        try {
            if (!(Json.parse(reply) instanceof Map<?, ?> message)) return Reply.NOTHING;
            String stop = message.get("stop_reason") instanceof String s ? s : "";
            Usage usage = usage(message.get("usage"));
            if (!"end_turn".equals(stop)) return new Reply(Optional.empty(), stop, usage);
            return new Reply(piece(message.get("content")), stop, usage);
        } catch (RuntimeException e) {
            return Reply.NOTHING;
        }
    }

    /** The piece in the first text block (thinking blocks come before it and are passed over). */
    private static Optional<Piece> piece(Object content) {
        if (!(content instanceof List<?> blocks)) return Optional.empty();
        for (Object b : blocks) {
            if (b instanceof Map<?, ?> block && "text".equals(block.get("type"))
                    && block.get("text") instanceof String text) {
                return written(text);
            }
        }
        return Optional.empty();
    }

    /** The model's own JSON, read to a piece; empty when it is not an object with a text. */
    static Optional<Piece> written(String json) {
        try {
            if (!(Json.parse(json) instanceof Map<?, ?> o) || !(o.get("text") instanceof String text)) {
                return Optional.empty();
            }
            List<Piece.Claim> claims = new ArrayList<>();
            if (o.get("claims") instanceof List<?> list) {
                for (Object c : list) {
                    if (c instanceof Map<?, ?> claim) {
                        claims.add(new Piece.Claim(string(claim.get("text")), string(claim.get("fact"))));
                    }
                }
            }
            return Optional.of(new Piece(text, claims));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private static Usage usage(Object o) {
        if (!(o instanceof Map<?, ?> u)) return Usage.NONE;
        return new Usage(count(u.get("input_tokens")), count(u.get("cache_read_input_tokens")),
                count(u.get("cache_creation_input_tokens")), count(u.get("output_tokens")));
    }

    private static long count(Object o) {
        return o instanceof Number n ? n.longValue() : 0L;
    }

    private static String string(Object o) {
        return o instanceof String s ? s : "";
    }

    /**
     * The API's error type in a failed reply's body (e.g. "rate_limit_error"), for one log line; empty when the body
     * names none. Only a plain lower-case word is passed on, never the body's message.
     */
    public static String errorType(String body) {
        try {
            if (Json.parse(body) instanceof Map<?, ?> o && o.get("error") instanceof Map<?, ?> error
                    && error.get("type") instanceof String type && type.matches("[a-z_]{1,40}")) {
                return type;
            }
        } catch (RuntimeException e) {
            // not JSON: no type
        }
        return "";
    }
}
