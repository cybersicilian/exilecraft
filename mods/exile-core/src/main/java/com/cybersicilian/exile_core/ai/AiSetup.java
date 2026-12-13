package com.cybersicilian.exile_core.ai;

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
import java.util.function.Function;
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
 * {@link #installJudge} puts another in. The live writer is plugged in by its adapter ({@link #installWriter}): the
 * Claude adapter is not in yet, so until it is the service is off and every text is its template, with one info line
 * in the log. With a writer and no Jev key no piece passes the second pass, so every text is still its template.
 */
public final class AiSetup {
    public static final String KEY_ENV = "ANTHROPIC_API_KEY";

    private static ModConfigSpec.BooleanValue ENABLED;
    private static ModConfigSpec.ConfigValue<String> MODEL;
    private static ModConfigSpec.IntValue PER_DAY;
    private static ModConfigSpec.IntValue PER_WORLD;
    private static ModConfigSpec.IntValue TIMEOUT_MS;

    /** What an adapter is given to build its writer. The key is not here: the adapter reads the environment itself. */
    public record Config(String model, int timeoutMs) {
    }

    private static volatile Function<Config, Writer> writers = c -> Writer.NONE;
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
        b.pop();
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> start(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> ExileServices.installAi(AiService.NONE));
    }

    /** The Claude adapter registers itself here at mod construction; null puts the service back to off. */
    public static void installWriter(Function<Config, Writer> factory) {
        writers = factory == null ? c -> Writer.NONE : factory;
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
        Writer writer = writers.apply(new Config(MODEL.get(), TIMEOUT_MS.get()));
        if (writer == null || writer == Writer.NONE) {
            ExileCore.LOGGER.info("Writer off: no writer adapter installed");
            return;
        }
        AiStore store = AiStore.get(server);
        Budget budget = new Budget(PER_DAY.get(), PER_WORLD.get(), store.calls(), System::currentTimeMillis);
        store.count(budget::usedInWorld);
        Scribe scribe = new Scribe(MODEL.get(), writer, claimJudge, budget, store);
        ExileServices.installAi(new AiService() {
            @Override public CompletableFuture<Scribe.Written> write(Sheet sheet, String brief, String template) {
                return scribe.write(sheet, brief, template).whenComplete((w, err) -> store.setDirty());
            }

            @Override public boolean on() { return true; }

            @Override public int usedToday() { return budget.usedToday(); }

            @Override public int usedInWorld() { return budget.usedInWorld(); }
        });
        ExileCore.LOGGER.info("Writer on ({}; {} calls a day, {} a world, {} spent, {} answers kept)", MODEL.get(),
                PER_DAY.get(), PER_WORLD.get(), store.calls(), store.size());
    }
}
