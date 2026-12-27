package com.cybersicilian.exile_core.ai;

import com.cybersicilian.exile.rules.ai.BatchWriter;
import com.cybersicilian.exile.rules.ai.Budget;
import com.cybersicilian.exile.rules.ai.ClaimJudge;
import com.cybersicilian.exile.rules.ai.JevClaims;
import com.cybersicilian.exile.rules.ai.Scribe;
import com.cybersicilian.exile.rules.ai.Sheet;
import com.cybersicilian.exile.rules.ai.Writer;
import com.cybersicilian.exile.rules.ai.ClaudeHttpWriter;
import com.cybersicilian.exile.rules.ai.OpenAiWriter;
import com.cybersicilian.exile_core.keys.WorldKeys;
import com.cybersicilian.exile_core.keys.WorldKeys.Provider;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.AiService;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.concurrent.CompletableFuture;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server writer. Exile Writer enables environment-based startup. An explicit selection in API Keys
 * also opts the host in, including an integrated server without that optional jar. Both use the
 * same world budget and Jev claim checks. Only the server supplies credentials.
 */
public final class AiSetup {
    private static ModConfigSpec.ConfigValue<String> OPENAI_MODEL;
    private static Budget budget;
    private static Provider active;

    private static ModConfigSpec.BooleanValue ENABLED;
    private static ModConfigSpec.ConfigValue<String> MODEL;
    private static ModConfigSpec.IntValue PER_DAY;
    private static ModConfigSpec.IntValue PER_WORLD;
    private static ModConfigSpec.IntValue TIMEOUT_MS;
    private static ModConfigSpec.ConfigValue<String> EFFORT;
    private static final List<String> EFFORTS = List.of("low", "medium", "high", "xhigh", "max");

    public record Config(Provider provider, String model, String effort, int timeoutMs, Supplier<String> bible,
                         Supplier<String> key) {
        public Writer create() {
            return provider == Provider.OPENAI ? new OpenAiWriter(model, timeoutMs, bible, key)
                    : ClaudeHttpWriter.create(model, effort, timeoutMs, bible, key, ExileCore.LOGGER::info);
        }
    }

    /** No implicit writer without the host adapter. */
    private static final Function<Config, Writer> NONE = c -> Writer.NONE;
    private static volatile Function<Config, Writer> writers = NONE;
    /** The writer of the running server, closed when it stops. */
    private static volatile Writer live = Writer.NONE;
    /** Jev's claim check over whichever judge is installed now. */
    private static final ClaimJudge JEV = new JevClaims(ExileServices::judge);
    private static volatile ClaimJudge claimJudge = JEV;

    private AiSetup() {}

    /** Adds the {@code [ai]} section to the server spec; JevSetup calls it while it builds that spec. */
    public static void define(ModConfigSpec.Builder b) {
        b.comment("Choose a writer in Esc > API Keys. Keep credentials out of this synced file.")
                .push("ai");
        OPENAI_MODEL = b.comment("OpenAI Responses model with structured outputs.").define("openai_model", "gpt-5-mini");
        ENABLED = b.comment("False turns the writer off whatever the environment holds.").define("enabled", true);
        MODEL = b.comment("Writer model.").define("writer_model", "claude-opus-5-5");
        PER_DAY = b.comment("Writer calls allowed per UTC day; an answer read from the world save is free.")
                .defineInRange("calls_per_day", 40, 0, 10_000);
        PER_WORLD = b.comment("Writer calls allowed over the whole life of a world.")
                .defineInRange("calls_per_world", 600, 0, 1_000_000);
        TIMEOUT_MS = b.comment("Whole-request timeout, ms.").defineInRange("timeout_ms", 120_000, 1_000, 600_000);
        EFFORT = b.comment("How hard the writer thinks: low, medium, high, xhigh or max. Higher costs more a call.")
                .define("writer_effort", "high", v -> v instanceof String e && EFFORTS.contains(e));
        b.pop();
    }

    /**
     * The writer adapter: Exile Writer installs the host factory as it loads, a test its own; null leaves none. Takes effect at
     * the next server start.
     */
    public static void installWriter(Function<Config, Writer> factory) {
        writers = factory == null ? NONE : factory;
    }

    /** Another claim judge in Jev's place (a test's); null puts Jev's claim check back. */
    public static void installJudge(ClaimJudge judge) {
        claimJudge = judge == null ? JEV : judge;
    }

    /**
     * A sheet for a piece only this player reads: the same sheet with their character's dialogue tags on it
     * (docs/exile-ai.md § fact sheet, #2121), so the writer may colour the text for a soldier or a mage as talk
     * does. A piece everyone reads keeps its sheet untagged.
     */
    public static Sheet forPlayer(Sheet sheet, ServerPlayer player) {
        List<String> tags = new ArrayList<>(com.cybersicilian.exile_core.character.CharacterTags.of(player));
        java.util.Collections.sort(tags);   // sorted, so the request hashes the same every time
        return new Sheet(sheet.kind(), sheet.names(), sheet.facts(), sheet.teller(), sheet.voice(), tags);
    }

    /**
     * Where the world's bible ({@code WorldBible}) is kept, while it has none: empty once one is kept, so whoever would
     * build one need not. Ask on the server thread; the keeper itself may be called from any thread, as the answers
     * are kept. A kept bible is never replaced, so the writer's prefix stays the same bytes for the world's life; it is
     * kept with the writer off too, ready for when it is on.
     */
    public static Optional<Consumer<String>> bibleKeeper(MinecraftServer server) {
        AiStore store = AiStore.get(server);
        if (!store.bible().isEmpty()) return Optional.empty();
        return Optional.of(text -> {
            if (store.keepBible(text)) ExileCore.LOGGER.info("The writer's world bible is kept ({} characters)", text.length());
        });
    }

    public static String model(Provider provider) {
        return provider == Provider.OPENAI ? OPENAI_MODEL.get() : MODEL.get();
    }

    public static boolean enabled() { return ENABLED.get(); }
    public static Provider active() { return active; }

    /** Key rotations need no new client. Switching providers never resets the day or world cap. */
    public static void refresh(MinecraftServer server, WorldKeys keys) {
        Provider provider = keys.writer();
        if (!enabled() || keys.key(provider).isBlank() || (writers == NONE && !keys.selected())) {
            closeWriter();
            return;
        }
        if (active == provider) return;
        closeWriter();
        String model = model(provider);
        AiStore store = AiStore.get(server);
        Writer writer;
        try {
            Config config = new Config(provider, model, EFFORT.get(), TIMEOUT_MS.get(), store::bible,
                    () -> keys.key(provider));
            writer = writers == NONE ? config.create() : writers.apply(config);
        } catch (RuntimeException | LinkageError e) {
            ExileCore.LOGGER.warn("Writer adapter failed to start");
            return;
        }
        if (writer == null || writer == Writer.NONE) return;
        live = writer;
        active = provider;
        if (budget == null) {
            budget = new Budget(PER_DAY.get(), PER_WORLD.get(), store.usage(), System::currentTimeMillis);
            store.count(budget::snapshot);
        }
        Budget shared = budget;
        // Persist the debit even when the world closes while an ordinary draft or rewrite is in flight.
        Writer charged = (sheet, brief, notes) -> {
            server.execute(store::setDirty);
            return writer.write(sheet, brief, notes);
        };
        Scribe scribe = new Scribe(model, charged, claimJudge, shared, store);
        ExileServices.installAi(new AiService() {
            @Override public CompletableFuture<Scribe.Written> write(Sheet sheet, String brief, String template) {
                var result = scribe.write(sheet, brief, template);
                result.whenComplete((w, err) -> server.execute(store::setDirty));
                return result.copy();
            }

            @Override public List<CompletableFuture<Scribe.Written>> writeLater(List<Scribe.Request> requests) {
                if (!(writer instanceof BatchWriter batch))
                    return AiService.super.writeLater(requests);
                BatchWriter background = work -> CompletableFuture.supplyAsync(() -> batch.write(work)).thenCompose(f -> f);
                var answers = scribe.writeLater(requests, background, true);
                store.setDirty(); // Keep the debit even if the server closes before results arrive.
                CompletableFuture.allOf(answers.toArray(CompletableFuture[]::new))
                        .whenComplete((v, error) -> server.execute(store::setDirty));
                return answers;
            }

            @Override public boolean on() { return true; }

            @Override public int usedToday() { return shared.usedToday(); }

            @Override public int usedInWorld() { return shared.usedInWorld(); }
        });
        ExileCore.LOGGER.info("Writer on ({}, {} calls a day, {} a world)", provider, PER_DAY.get(), PER_WORLD.get());
    }

    public static void stop() {
        closeWriter();
        budget = null;
    }

    private static void closeWriter() {
        active = null;
        ExileServices.installAi(AiService.NONE);
        Writer writer = live;
        live = Writer.NONE;
        if (writer instanceof AutoCloseable closeable) {
            try {
                closeable.close();
            } catch (Exception e) {
                ExileCore.LOGGER.debug("Writer client did not close cleanly");
            }
        }
    }
}
