package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Private input to the host's visibility filter. No database or website requests on the game thread. */
@EventBusSubscriber(modid = ExileCommons.MOD_ID)
public final class LiveCaravanMap {
    private static final boolean ENABLED = "1".equals(System.getenv("EXILECRAFT_LIVE_MAP"));
    private static final Gson JSON = new Gson();
    private static CompletableFuture<Void> writing = CompletableFuture.completedFuture(null);
    private static volatile long next;

    private LiveCaravanMap() {}

    record Cart(long id, UUID from, UUID to, String good, double cargo, double progress) {}
    record Frame(long observed, boolean linked, List<Cart> carts) {
        void write(Path logs) throws IOException {
            Path file = Files.createTempFile(logs, ".caravans-", ".tmp");
            try {
                Files.writeString(file, JSON.toJson(this));
                Files.move(file, logs.resolve("exilecraft-caravans.json"),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(file);
            }
        }
    }

    static Frame capture(long now, long tick, long lastRead, List<Caravans.Caravan> moving) {
        // The link reads every 600 ticks. Allow one missed round.
        boolean linked = lastRead > 0 && now >= lastRead && now - lastRead <= 65;
        List<Cart> carts = new ArrayList<>();
        if (linked) for (var c : moving) {
            if (!c.onTheRoad(tick) || !Double.isFinite(c.cargo()) || c.cargo() <= 0) continue;
            carts.add(new Cart(c.id(), c.from(), c.to(), c.good(), c.cargo(), c.progress(tick)));
            if (carts.size() == 512) break;
        }
        return new Frame(now, linked, carts);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (!ENABLED || !server.isDedicatedServer() || !server.usesAuthentication()
                || server.getTickCount() % 20 != 0 || !writing.isDone()) return;
        long now = System.currentTimeMillis() / 1000;
        if (now < next) return;
        var frame = capture(now, server.overworld().getDayTime(), Caravans.lastRead(), Caravans.moving());
        next = now + (frame.carts().isEmpty() ? 6 : 2);
        Path logs = server.getServerDirectory().resolve("logs");
        writing = CompletableFuture.runAsync(() -> {
            try {
                frame.write(logs);
            } catch (IOException | RuntimeException error) {
                next = now + 30;
                ExileCommons.LOG.warn("Could not write caravan observations", error);
            }
        }, Util.ioPool());
    }
}
