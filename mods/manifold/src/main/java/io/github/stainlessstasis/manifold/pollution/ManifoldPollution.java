package io.github.stainlessstasis.manifold.pollution;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Where the engine's air pollution goes. Manifold keeps no air model of its own: a pack installs a sink (the pack's
 * is Exile Core's air, installed by exile-compat), and without one pollution goes nowhere. Components emit in batches
 * ({@link PollutionMeter}), loaded or not; a sink must not load chunks.
 */
public final class ManifoldPollution {
    /** Receives air pollution: {@code amount} air units into the chunk holding {@code pos}, negative scrubs. */
    @FunctionalInterface
    public interface Sink {
        void emit(ServerLevel level, GlobalPos pos, double amount);
    }

    public static final Sink NONE = (level, pos, amount) -> {};

    private static volatile Sink sink = NONE;

    private ManifoldPollution() {}

    /** Installs the sink; null puts back {@link #NONE}. */
    public static void install(Sink newSink) {
        sink = newSink == null ? NONE : newSink;
    }

    public static Sink sink() {
        return sink;
    }

    /** Emits into the level of {@code pos}, if the server and that level are up. */
    public static void emit(GlobalPos pos, double amount) {
        if (amount == 0 || sink == NONE) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ServerLevel level = server == null ? null : server.getLevel(pos.dimension());
        if (level != null) sink.emit(level, pos, amount);
    }
}
