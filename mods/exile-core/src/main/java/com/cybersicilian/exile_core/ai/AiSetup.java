package com.cybersicilian.exile_core.ai;

import com.cybersicilian.exile.rules.ai.BatchWriter;
import com.cybersicilian.exile.rules.ai.Budget;
import com.cybersicilian.exile.rules.ai.ClaimJudge;
import com.cybersicilian.exile.rules.ai.JevClaims;
import com.cybersicilian.exile.rules.ai.Scribe;
import com.cybersicilian.exile.rules.ai.Sheet;
import com.cybersicilian.exile.rules.ai.Writer;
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
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Installs the writer service as {@code ExileServices.ai()} when a server starts and removes it when the server stops
 * (docs/exile-ai.md § Phases 2 and § Cost and budgets, #1656), the way {@code JevSetup} does the judge. Tunables are
 * the {@code [ai]} section of {@code serverconfig/exile_core-server.toml}; the section lives in the one server spec
 * JevSetup registers ({@link #define}). The key is read from the server environment ({@code ANTHROPIC_API_KEY}) and
 * is never in config, logs, the pack or the repo.
 *
 * <p>The claim judge is Jev ({@link JevClaims} over {@code ExileServices.judge()}, read on every call), unless
 * {@link #installJudge} puts another in. Exile Core installs no writer of its own: the live one, Claude over the JDK's
 * HTTP client (exile-rules' {@code ClaudeHttpWriter}; Ian, 2026-12-14: plain {@code java.net.http}, no new
 * dependency), is installed here through {@link #installWriter} by Exile Writer ({@code exile_writer}), a host-only
 * jar, as it loads (#3465), so only the machine that runs the world calls the API. Without that jar the
 * writer is off and every text is its template. With a writer and no Jev key no piece passes the second pass, so every
 * text is still its template. The writer's client is closed when the server stops.
 *
 * <p>The world's bible (#3464) is kept in the world's {@link AiStore} by whoever holds the ledger (Exile Legends, through
 * {@link #bibleKeeper}), once, and the writer reads it from there at each call as its cached prefix.
 */
public final class AiSetup {
    public static final String KEY_ENV = "ANTHROPIC_API_KEY";

    private static ModConfigSpec.BooleanValue ENABLED;
    private static ModConfigSpec.ConfigValue<String> MODEL;
    private static ModConfigSpec.IntValue PER_DAY;
    private static ModConfigSpec.IntValue PER_WORLD;
    private static ModConfigSpec.IntValue TIMEOUT_MS;
    private static ModConfigSpec.ConfigValue<String> EFFORT;
    private static final List<String> EFFORTS = List.of("low", "medium", "high", "xhigh", "max");

    /**
     * What an adapter is given to build its writer. The key is not here: the adapter reads the environment itself.
     * {@code bible} is the world's bible as the save keeps it, empty until one is kept.
     */
    public record Config(String model, String effort, int timeoutMs, Supplier<String> bible) {
    }

    /** No writer until Exile Writer (or a test) installs one. */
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
        b.comment("The writer (Claude). The API key is NOT set here: it is read from the server's ANTHROPIC_API_KEY",
                "environment variable. Without it, or past a cap, every written piece is its template.")
                .push("ai");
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

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> start(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> stop());
    }

    /**
     * The writer adapter: Exile Writer installs Claude as it loads, a test its own; null leaves none. Takes effect at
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

    /** True when the server environment holds a writer key. */
    public static boolean keyPresent() {
        String key = System.getenv(KEY_ENV);
        return key != null && !key.isBlank();
    }

    private static void start(MinecraftServer server) {
        ExileServices.installAi(AiService.NONE);
        if (!ENABLED.get()) {
            ExileCore.LOGGER.info("Writer off: disabled in the [ai] config");
            return;
        }
        if (!keyPresent()) {
            ExileCore.LOGGER.info("Writer off: no {} in the server environment", KEY_ENV);
            return;
        }
        AiStore store = AiStore.get(server);
        Writer writer;
        try {
            writer = writers.apply(new Config(MODEL.get(), EFFORT.get(), TIMEOUT_MS.get(), store::bible));
        } catch (RuntimeException | LinkageError e) {
            ExileCore.LOGGER.info("Writer off: the writer adapter did not start ({})", e.toString());
            return;
        }
        if (writer == null || writer == Writer.NONE) {
            ExileCore.LOGGER.info("Writer off: no writer adapter installed (Exile Writer is not in this install)");
            return;
        }
        live = writer;
        Budget budget = new Budget(PER_DAY.get(), PER_WORLD.get(), store.usage(), System::currentTimeMillis);
        store.count(budget::snapshot);
        // Persist the debit even when the world closes while an ordinary draft or rewrite is in flight.
        Writer charged = (sheet, brief, notes) -> {
            server.execute(store::setDirty);
            return writer.write(sheet, brief, notes);
        };
        Scribe scribe = new Scribe(MODEL.get(), charged, claimJudge, budget, store);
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

            @Override public int usedToday() { return budget.usedToday(); }

            @Override public int usedInWorld() { return budget.usedInWorld(); }
        });
        ExileCore.LOGGER.info("Writer on ({}, effort {}; {} calls a day, {} a world, {} spent, {} answers kept, bible {})",
                MODEL.get(), EFFORT.get(), PER_DAY.get(), PER_WORLD.get(), store.calls(), store.size(),
                store.bible().isEmpty() ? "not yet kept" : store.bible().length() + " characters");
    }

    private static void stop() {
        ExileServices.installAi(AiService.NONE);
        Writer writer = live;
        live = Writer.NONE;
        if (writer instanceof AutoCloseable closeable) {
            try {
                closeable.close();
            } catch (Exception e) {
                ExileCore.LOGGER.debug("Writer client did not close cleanly", e);
            }
        }
    }
}
