package com.cybersicilian.exile_core.gametest;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.TestFunction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

/**
 * Narrows a GameTest server's run to some batches. Set {@value #ENV} to batch names or prefixes, comma-separated, and
 * only the tests whose batch starts with one of them run: {@code EXILE_GAMETEST_BATCHES=regent_leap ./gradlew
 * :exile-frontier:runGameTestServer} runs {@code regent_leap_lands}, {@code regent_leap_dodge} and
 * {@code regent_leap_wall}. Unset or blank, every test runs.
 *
 * <p>NeoForge narrows a run only by namespace, and a mod's whole suite can take long under load or stall (#2091), so this
 * lets a test being worked on run alone. It is an environment variable so it reaches every mod's
 * {@code runGameTestServer} with no change to its build: Gradle hands its environment to the run. The server's list is
 * trimmed when it is about to start ({@code GameTestServer.initServer} posts that event), before it groups the tests
 * into batches.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class OnlyBatches {
    public static final String ENV = "EXILE_GAMETEST_BATCHES";
    private static final Logger LOG = LogUtils.getLogger();

    private OnlyBatches() {
    }

    @SubscribeEvent
    public static void aboutToStart(ServerAboutToStartEvent event) {
        String only = System.getenv(ENV);
        if (only == null || only.isBlank() || !(event.getServer() instanceof GameTestServer server)) return;
        List<String> prefixes = Arrays.stream(only.split(",")).map(String::trim).filter(p -> !p.isEmpty()).toList();
        try {
            Field field = GameTestServer.class.getDeclaredField("testFunctions");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<TestFunction> tests = (List<TestFunction>) field.get(server);
            int all = tests.size();
            tests.removeIf(t -> prefixes.stream().noneMatch(t.batchName()::startsWith));
            LOG.info("{}={}: running {} of {} GameTests", ENV, only, tests.size(), all);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.warn("{} is set, but the GameTest server's list could not be narrowed; running every test", ENV, e);
        }
    }
}
