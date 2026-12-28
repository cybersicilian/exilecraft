package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.net.TrialSample;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.*;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** The native observer handles startup. Only the negotiated game channel carries multiplayer samples. */
final class WindowsTrial {
    private final long start = System.nanoTime(), session;
    private final PlayRequest.Startup startup;
    private final String build;
    private final AtomicReference<Pending> ready = new AtomicReference<>();
    private volatile Visit current;
    private volatile ClientPacketListener joined;
    private volatile boolean stopped;
    private int visits;
    private record Pending(Visit owner, TrialSample sample) {}

    static void start(PlayRequest request) throws IOException {
        if (!request.trial() || !System.getProperty("os.name","").startsWith("Windows")
                || !"amd64".equals(System.getProperty("os.arch"))) return;
        if (matches(FMLPaths.GAMEDIR.get(),request.build())) new WindowsTrial(request);
    }

    static boolean matches(Path game, String build) throws IOException {
        Path receipt = game.toAbsolutePath().normalize().resolveSibling(".exilecraft-release.json");
        if (!Files.isRegularFile(receipt,LinkOption.NOFOLLOW_LINKS) || Files.size(receipt)>65536) return false;
        try (var reader = Files.newBufferedReader(receipt)) {
            return build.equals(JsonParser.parseReader(reader).getAsJsonObject().get("sha256").getAsString());
        }
    }

    static boolean permitted(String address, boolean encrypted, boolean negotiated) {
        return encrypted && negotiated && address != null
                && address.matches("(?i)(?:play[.])?mc[.]iancaltabiano[.]com(:25565)?");
    }

    private static boolean eligible(ClientPacketListener connection) {
        if (connection == null || connection.getServerData() == null) return false;
        var network = connection.getConnection();
        return network.isConnected() && !network.isMemoryConnection()
                && permitted(connection.getServerData().ip,network.isEncrypted(),connection.hasChannel(TrialSample.TYPE));
    }

    private WindowsTrial(PlayRequest request) {
        this.build = request.build();
        session = request.session().isEmpty() ? ThreadLocalRandom.current().nextLong() : Long.parseUnsignedLong(request.session(),16);
        startup = request.session().isEmpty() ? null : new PlayRequest.Startup(FMLPaths.GAMEDIR.get(),request.session());
        if (startup != null) startup.signal("core");
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> leave());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> {
            if (stopped) return;
            leave();
            var mc = Minecraft.getInstance();
            var connection = mc.getConnection();
            if (!eligible(connection)) { stop(); return; }
            joined = connection;
            var visit = new Visit(++visits);
            current = visit;
            CompactPacing.observer = visit::add;
            mc.gui.getChat().addMessage(Component.literal("Windows playtest · Sharing performance with Exilecraft admins. /stopperf ends sharing."));
        });
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent e) ->
                e.getDispatcher().register(Commands.literal("stopperf").executes(ctx -> {
                    stop();
                    ctx.getSource().sendSystemMessage(Component.literal("Performance sharing stopped for this launch."));
                    return 1;
                })));
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> {
            Visit v = current;
            if (v == null || stopped) return;
            var mc = Minecraft.getInstance();
            boolean active = mc.screen == null && mc.getOverlay() == null && mc.isWindowActive()
                    && mc.player != null && mc.player.isAlive() && !mc.player.isSpectator() && !mc.isPaused();
            v.frames.frame(System.nanoTime(), System.currentTimeMillis(),v.number,"game",active,active,true,"remote",false);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Pending next = ready.getAndSet(null);
            if (next == null || next.owner != current || stopped || expired()) return;
            var connection = Minecraft.getInstance().getConnection();
            try {
                if (connection == joined && eligible(connection) && next.sample.valid()) {
                    PacketDistributor.sendToServer(next.sample);
                    if (startup != null) startup.signal("joined");
                } else stop();
            } catch (RuntimeException | LinkageError unavailable) { stop(); }
        });
        Thread.ofPlatform().daemon().name("Exile-WindowsTrial").start(this::watch);
    }

    private void leave() {
        CompactPacing.observer = null;
        current = null;
        joined = null;
        ready.set(null);
    }

    private void stop() {
        stopped = true;
        if (startup != null) startup.signal("stopped");
        leave();
    }
    private boolean expired() { return System.nanoTime()-start >= 1_800_000_000_000L; }

    private void watch() {
        int sequence = 0;
        WindowsMemory counters = null;
        try { counters = new WindowsMemory(); }
        catch (RuntimeException | LinkageError unavailable) {
            com.cybersicilian.exile_core.ExileCore.LOGGER.warn("Windows playtest counters unavailable");
        }
        boolean readable = counters != null;
        try (var windows = counters) {
            while (!stopped && !expired()) {
                Visit visit = current;
                Map<String,Object> fields = new HashMap<>();
                if (startup != null) startup.heap();
                if (readable) {
                    try { windows.sample(fields); }
                    catch (RuntimeException | LinkageError unavailable) {
                        readable = false;
                        fields.clear();
                    }
                }
                if (visit != null && current == visit && !stopped) {
                    int elapsed = (int)((System.nanoTime()-start)/1_000_000_000L);
                    ready.set(new Pending(visit,visit.take(build,session,++sequence,elapsed,fields)));
                }
                Thread.sleep(5000);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } finally {
            // A dying JVM must leave the external observer alive to report its exit.
            if (expired()) stop();
        }
    }

    static final class Visit {
        final int number;
        final PlayFrames frames = new PlayFrames();
        private int pressure = -1, cap;
        private long gc, layers, spares, meshes, uploads, particles;

        Visit(int number) { this.number = number; }

        synchronized void add(CompactPacing.Reading r) {
            pressure = Math.max(pressure,r.level());
            gc += r.gc();
            layers += r.layers();
            spares += r.spares();
            meshes += r.meshes();
            uploads += r.uploads();
            particles += r.particles();
            cap = Math.max(cap,r.cap());
        }

        private static long value(Map<String,Object> fields, String key) {
            return fields.get(key) instanceof Number n ? n.longValue() : -1;
        }

        synchronized TrialSample take(String build, long session, int sequence, int elapsed, Map<String,Object> fields) {
            int p99 = -1;
            for (var w = frames.ready.poll(); w != null; w = frames.ready.poll())
                if (w.view().focused() && w.frames() > 0) p99 = Math.max(p99,(int)((w.p99Us()+999)/1000));
            var sample = new TrialSample(build,session,sequence,elapsed,number,PerfProfiles.compact(),
                    (int)(Runtime.getRuntime().maxMemory() >> 20),value(fields,"workingSetBytes"),
                    value(fields,"peakWorkingSetBytes"),value(fields,"availableBytes"),value(fields,"pagesInputPerSec"),
                    value(fields,"gpuDedicatedBytes"),value(fields,"gpuSharedBytes"),p99,pressure,pressure < 0 ? -1 : gc,
                    layers,spares,meshes,uploads,particles,cap);
            pressure = -1;
            cap = 0;
            gc = layers = spares = meshes = uploads = particles = 0;
            return sample;
        }
    }
}
