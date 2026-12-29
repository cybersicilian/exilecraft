package com.cybersicilian.exile_core.storage.nearby;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

class NearbySnapshotTest {
    private static final ResourceLocation A = ResourceLocation.parse("test:a"), B = ResourceLocation.parse("test:b");
    private static final ResourceLocation C = ResourceLocation.parse("test:c"), D = ResourceLocation.parse("test:d");

    private static Map<ResourceLocation, Long> rows(ResourceLocation... ids) {
        var map = new LinkedHashMap<ResourceLocation, Long>();
        for (var id : ids) map.put(id, 4L);
        return map;
    }

    @Test void idleSendsNothingAndAChangedCountSendsOneEntry() {
        var baseline = NearbySnapshot.EMPTY.apply(NearbySnapshot.EMPTY.update(4, rows(A, B, C)));
        assertNull(baseline.update(4, rows(A, B, C)));
        var now = rows(A, B, C);
        now.put(B, 42L);
        var patch = baseline.update(4, now);
        assertEquals(Map.of(B, 42L), patch.items());
        assertNull(NearbySnapshot.EMPTY.apply(patch));
        assertEquals(now, baseline.apply(patch).items());
        assertEquals(0, baseline.update(8, now).base());
        assertEquals(0, baseline.update(4, rows(B, A, C)).base());
    }

    @Test void deletesAppendAndClearReconstructInOrder() {
        var baseline = new NearbySnapshot(8, 8, rows(A, B, C, D));
        var patch = baseline.update(8, rows(B, C, D));
        assertEquals(Map.of(A, 0L), patch.items());
        var next = baseline.apply(patch);
        var more = next.apply(next.update(8, rows(B, C, D, A)));
        assertEquals(List.of(B, C, D, A), List.copyOf(more.items().keySet()));
        assertTrue(more.apply(more.update(8, Map.of())).items().isEmpty());
    }

    @Test void mixedUpdatesAlwaysReconstructAuthoritativeOrderAndCounts() {
        var random = new java.util.Random(3798);
        var snapshot = NearbySnapshot.EMPTY;
        var now = new LinkedHashMap<ResourceLocation, Long>();
        for (int i = 0; i < 1000; i++) {
            var id = ResourceLocation.parse("test:item" + random.nextInt(24));
            if (random.nextBoolean()) now.put(id, 1L + random.nextInt(999));
            else now.remove(id);
            int reach = i % 31 == 0 ? 8 : 4;
            var message = snapshot.update(reach, now);
            if (message != null) {
                snapshot = snapshot.apply(message);
                now = new LinkedHashMap<>(now);
            }
            assertEquals(reach, snapshot.reach());
            assertEquals(List.copyOf(now.entrySet()), List.copyOf(snapshot.items().entrySet()));
        }
    }

    @Test void combinedSearchAndContentsRoundTripWithoutTrailingBytes() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var look = new NearbyStorage.Look(true);
            var search = new NearbyStorage.Find(List.of(A, B), true);
            var data = new NearbyStorage.Contents(4, rows(A, B), 17, 18);
            NearbyStorage.Look.CODEC.encode(buf, look);
            NearbyStorage.Find.CODEC.encode(buf, search);
            NearbyStorage.Contents.CODEC.encode(buf, data);
            assertEquals(look, NearbyStorage.Look.CODEC.decode(buf));
            assertEquals(search, NearbyStorage.Find.CODEC.decode(buf));
            assertEquals(data, NearbyStorage.Contents.CODEC.decode(buf));
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }
}
