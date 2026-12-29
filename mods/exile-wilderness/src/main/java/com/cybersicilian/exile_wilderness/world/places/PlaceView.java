package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.judge.Json;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** A named area shared by the client album and the server's independently checked arrival. */
public record PlaceView(String dimension, Kind kind, String name) {
    public static final int WIDTH = 512, HEIGHT = 288, MAX_BYTES = 610_000;
    public enum Kind {
        PLACE(160), WATER(512), REGION(2048);

        public final int reach;
        Kind(int reach) { this.reach = reach; }
    }

    public static PlaceView of(String dim, PlaceSync sync) {
        if (!sync.place().isBlank()) return new PlaceView(dim, Kind.PLACE, sync.place());
        if (!sync.water().isBlank()) return new PlaceView(dim, Kind.WATER, sync.water());
        if (!sync.region().isBlank() && sync.building().none()) return new PlaceView(dim, Kind.REGION, sync.region());
        return null;
    }

    public String id() {
        return UUID.nameUUIDFromBytes((dimension + "|" + kind + "|" + name).getBytes(StandardCharsets.UTF_8)).toString();
    }

    public static boolean accepts(byte[] png) {
        if (png == null || png.length < 45 || png.length > MAX_BYTES) return false;
        var header = ByteBuffer.wrap(png);
        return header.getLong(0) == 0x89504E470D0A1A0AL && header.getLong(8) == 0x0000000D49484452L
                && header.getInt(16) == WIDTH && header.getInt(20) == HEIGHT
                && header.getLong(png.length - 8) == 0x49454E44AE426082L;
    }

    /** A tie, invalid answer, timeout or unavailable judge always leaves the incumbent in place. */
    public CompletableFuture<Boolean> prefersNew(JudgeService judge, byte[] prior, byte[] candidate) {
        if (!judge.canCompareImages() || !accepts(prior) || !accepts(candidate) || Arrays.equals(prior, candidate)) {
            return CompletableFuture.completedFuture(false);
        }
        String state = "{\"location_name\":" + Json.quote(name) + ",\"kind\":" + Json.quote(kind.name())
                + ",\"dimension\":" + Json.quote(dimension) + "}";
        var views = List.of(new JudgeService.View("A", prior), new JudgeService.View("B", candidate));
        return judge.ask(JudgeService.MAP_THUMBNAIL, state, Map.of("winner", Set.of("A", "B", "tie")), views)
                .thenApply(reply -> reply.map(answer -> "B".equals(answer.get("winner"))).orElse(false))
                .exceptionally(error -> false);
    }
}
