package com.cybersicilian.exile_writer;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.StructuredOutputConfig;
import com.anthropic.models.messages.StructuredTextBlock;
import com.anthropic.models.messages.TextBlockParam;
import com.anthropic.models.messages.Usage;
import com.cybersicilian.exile.rules.ai.Piece;
import com.cybersicilian.exile.rules.ai.Sheet;
import com.cybersicilian.exile.rules.ai.Writer;
import com.cybersicilian.exile.rules.ai.WriterPrompt;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * <b>Not installed any more</b> (Ian, 2026-12-14, #1656: plain {@code java.net.http} with no new dependency, not the
 * SDK jar): {@link ExileWriter} installs exile-rules' {@code ClaudeHttpWriter} instead, which sends the same request.
 * This class and the SDK dependency in {@code build.gradle} are kept only until they are removed together.
 *
 * <p>The writer on Claude (docs/exile-ai.md § Cost and budgets, #1656): one Messages call a piece through the official
 * {@code anthropic-java} SDK, carried jar-in-jar in Exile Writer, the host-only jar (#3465), so players' installs don't
 * carry it. {@link ExileWriter} hands it to Exile Core's {@code AiSetup} as the writer adapter. The house rules ({@link WriterPrompt#RULES}) open every request's
 * system prompt, then the world's bible ({@code WorldBible}, #3464) when the world has one, with the cache breakpoint
 * on the last of them: the rules alone are under the smallest prefix the API caches, the two together are not. The
 * sheet, brief and rewrite note follow as the user turn. The answer comes back to a JSON
 * schema the SDK derives from {@link Reply} (structured outputs, {@code output_config.format}), so it parses or it
 * is nothing. Thinking is adaptive (always on for Claude Opus 5.5); {@code effort} sets its depth.
 *
 * <p>Off is a mode ({@link Writer}): a failed call, a timeout, a refusal, a cut-off answer or one that won't parse is
 * an empty answer, and the {@code Scribe} shows the template. Each answered call logs one line of token counts (input,
 * cache read, cache write, output), so a live run shows the prefix being read from the cache; no text and no key is
 * logged. The key is read by the SDK from the server environment ({@code ANTHROPIC_API_KEY}) and never passes through
 * this class.
 */
public final class ClaudeWriter implements Writer, AutoCloseable {
    /** Room for adaptive thinking and a long piece; non-streaming, so it stays well under the SDK's HTTP timeouts. */
    static final long MAX_TOKENS = 16_000L;

    private final AnthropicClient client;
    private final String model;
    private final OutputConfig.Effort effort;
    /** The world's bible, read at each call: empty until the world keeps one, then the same bytes for its life. */
    private final Supplier<String> bible;

    /** The piece as the model writes it; the SDK derives the output schema from this record. */
    public record Reply(String text, List<ReplyClaim> claims) {
    }

    /** One claim of the reply and the id of the fact it rests on. */
    public record ReplyClaim(String text, String fact) {
    }

    ClaudeWriter(AnthropicClient client, String model, OutputConfig.Effort effort, Supplier<String> bible) {
        this.client = client;
        this.model = model;
        this.effort = effort;
        this.bible = bible;
    }

    /**
     * A writer with its own client from the server environment; {@code effort} is "low" up to "max", {@code bible}
     * the world's bible as the world save keeps it.
     */
    public static ClaudeWriter create(String model, String effort, Duration timeout, Supplier<String> bible) {
        AnthropicClient client = AnthropicOkHttpClient.builder().fromEnv().timeout(timeout).maxRetries(2).build();
        return new ClaudeWriter(client, model, OutputConfig.Effort.of(effort), bible);
    }

    /** The system blocks: the rules, then the bible when there is one; the breakpoint is on the last. */
    static List<TextBlockParam> system(String bible) {
        CacheControlEphemeral cache = CacheControlEphemeral.builder().build();
        if (bible == null || bible.isBlank()) {
            return List.of(TextBlockParam.builder().text(WriterPrompt.RULES).cacheControl(cache).build());
        }
        return List.of(TextBlockParam.builder().text(WriterPrompt.RULES).build(),
                TextBlockParam.builder().text(bible).cacheControl(cache).build());
    }

    @Override
    public CompletableFuture<Optional<Piece>> write(Sheet sheet, String brief, String notes) {
        StructuredMessageCreateParams<Reply> params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(MAX_TOKENS)
                .systemOfTextBlockParams(system(bible.get()))
                .outputConfig(StructuredOutputConfig.<Reply>builder().format(Reply.class).effort(effort).build())
                .addUserMessage(WriterPrompt.request(sheet, brief, notes))
                .build();
        try {
            return client.async().messages().create(params)
                    .handle((message, error) -> {
                        if (error != null) return Optional.<Piece>empty();
                        tokens(message.usage());
                        return piece(message);
                    });
        } catch (RuntimeException e) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }

    /** One line a call: what it cost, and whether the rules and bible were read from the cache (#3464). */
    private static void tokens(Usage u) {
        ExileWriter.LOGGER.info("Writer call: {} input tokens, {} read from the cache, {} written to it, {} output",
                u.inputTokens(), u.cacheReadInputTokens().orElse(0L), u.cacheCreationInputTokens().orElse(0L),
                u.outputTokens());
    }

    /** The piece in a finished answer; empty for a refusal, a cut-off answer or one that won't parse. */
    static Optional<Piece> piece(StructuredMessage<Reply> message) {
        if (!message.stopReason().map(StopReason.END_TURN::equals).orElse(false)) return Optional.empty();
        try {
            return message.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(StructuredTextBlock::text)
                    .findFirst()
                    .map(ClaudeWriter::piece);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    static Piece piece(Reply reply) {
        List<Piece.Claim> claims = reply.claims() == null ? List.of() : reply.claims().stream()
                .filter(c -> c != null)
                .map(c -> new Piece.Claim(orEmpty(c.text()), orEmpty(c.fact())))
                .toList();
        return new Piece(orEmpty(reply.text()), claims);
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    @Override
    public void close() {
        client.close();
    }
}
