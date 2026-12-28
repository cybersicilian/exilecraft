package com.cybersicilian.exile_core.jev;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.judge.JevConfig;
import com.cybersicilian.exile.rules.judge.JevJudge;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.ai.AiSetup;
import com.cybersicilian.exile_core.keys.KeyNet;
import com.cybersicilian.exile_core.keys.WorldKeys;
import com.cybersicilian.exile_core.keys.WorldKeys.Provider;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Installs Jev (TypeSafe System One) as {@code ExileServices.judge()} when a server starts, dedicated or integrated,
 * and removes it when the server stops (design bible: Jev, the one judge; #62). A client connected to a remote server
 * never has a judge. Keys are resolved on the host.
 *
 * <p>Tunables are in the server config ({@code serverconfig/exile_core-server.toml}, section {@code jev}); the
 * environment variable {@code TYPESAFE_BASE_URL}, when set, overrides the endpoint.
 */
public final class JevSetup {
    private static final ModConfigSpec.ConfigValue<String> BASE_URL;
    private static final ModConfigSpec.ConfigValue<String> MODEL;
    private static final ModConfigSpec.IntValue TIMEOUT_MS;
    private static final ModConfigSpec.IntValue CONNECT_TIMEOUT_MS;
    private static final ModConfigSpec.IntValue DAILY_BUDGET;
    private static final ModConfigSpec.IntValue CACHE_SIZE;
    private static final ModConfigSpec.IntValue CACHE_TTL_HOURS;
    private static final ModConfigSpec.DoubleValue MIN_CONFIDENCE;
    private static final ModConfigSpec.BooleanValue SEND_IMAGES;
    static final ModConfigSpec SPEC;

    static {
        JevConfig d = JevConfig.DEFAULTS;
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Jev, the pack's judge (TypeSafe System One). Use Esc > API Keys or TYPESAFE_API_KEY.",
                "Without it the judge is off and the rules decide.")
                .push("jev");
        BASE_URL = b.comment("API root; requests go to <base_url>/v1/systemone. TYPESAFE_BASE_URL overrides it.")
                .define("base_url", d.baseUrl());
        MODEL = b.comment("Model name.").define("model", d.model());
        TIMEOUT_MS = b.comment("Whole-request timeout, ms.").defineInRange("timeout_ms", (int) d.timeoutMs(), 1_000, 120_000);
        CONNECT_TIMEOUT_MS = b.defineInRange("connect_timeout_ms", (int) d.connectTimeoutMs(), 500, 60_000);
        DAILY_BUDGET = b.comment("HTTP calls allowed per UTC day; cached answers are free.")
                .defineInRange("daily_budget", d.dailyBudget(), 0, 10_000);
        CACHE_SIZE = b.defineInRange("cache_size", d.cacheSize(), 0, 100_000);
        CACHE_TTL_HOURS = b.defineInRange("cache_ttl_hours", (int) (d.cacheTtlMs() / 3_600_000L), 0, 24 * 365);
        MIN_CONFIDENCE = b.comment("A choice below this confidence counts as no answer (0 accepts any).")
                .defineInRange("min_confidence", d.minConfidence(), 0.0, 1.0);
        SEND_IMAGES = b.comment("Send room pictures as images. False asks with text only.")
                .define("send_images", d.sendImages());
        b.pop();
        AiSetup.define(b);  // the [ai] section shares the one server file (#1656)
        SPEC = b.build();
    }

    private static volatile JevJudge live;

    private JevSetup() {}

    public static void init(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC);
        KeyNet.init(modBus);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> start(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> stop());
    }

    private static void start(MinecraftServer server) {
        WorldKeys keys = new WorldKeys(server.getWorldPath(LevelResource.ROOT),
                FMLPaths.GAMEDIR.get().resolve(".exile-keys"), System::getenv);
        JevConfig config = config();
        // A save can change base_url. Never forward a UI credential to a custom host.
        boolean standard = config.baseUrl().equals(JevConfig.DEFAULTS.baseUrl());
        java.util.function.Supplier<String> source = () -> standard ? keys.key(Provider.JEV) : System.getenv(JevConfig.KEY_ENV);
        live = JevJudge.create(config, source, msg -> ExileCore.LOGGER.warn(msg));
        Runnable refresh = () -> {
            String value = source.get();
            ExileServices.installJudge(value == null || value.isBlank() ? JudgeService.NONE : live);
        };
        refresh.run();
        AiSetup.refresh(server, keys);
        KeyNet.start(keys, config, refresh);
    }

    private static void stop() {
        KeyNet.stop();
        AiSetup.stop();
        JevJudge old = live;
        live = null;
        ExileServices.installJudge(JudgeService.NONE);
        if (old != null) old.close();
    }

    /** The judge's live budget use, for the debug command; -1 when the judge is off. */
    public static int usedToday() {
        JevJudge j = live;
        return j == null || ExileServices.judge() == JudgeService.NONE ? -1 : j.usedToday();
    }

    private static JevConfig config() {
        String env = System.getenv("TYPESAFE_BASE_URL");
        String base = env != null && !env.isBlank() ? env : BASE_URL.get();
        return new JevConfig(base, MODEL.get(), TIMEOUT_MS.get(), CONNECT_TIMEOUT_MS.get(), DAILY_BUDGET.get(),
                CACHE_SIZE.get(), CACHE_TTL_HOURS.get() * 3_600_000L, MIN_CONFIDENCE.get(), SEND_IMAGES.get());
    }
}
