package com.cybersicilian.exile_wilderness.world.atlas;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class PartyMapTest {
    private static final UUID PARTY = UUID.randomUUID(), ME = UUID.randomUUID(), OTHER = UUID.randomUUID();
    private static final String DIM = "minecraft:overworld";
    private static final AtlasPin CAMP = new AtlasPin(DIM, -127, 192, "Camp").estimate(25);

    @Test void navigationBoundsTheActualErrorOnBothSidesOfZero() {
        int[] levels = {0, 19, 20, 25, 44, 45, 69, 70, 98, 99};
        int[] bounds = {32, 32, 16, 16, 16, 8, 8, 4, 4, 0};
        for (int i = 0; i < levels.length; i++) {
            for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++) {
                var pin = new AtlasPin(DIM, x, z, "Home");
                var at = pin.estimate(levels[i]);
                assertEquals(bounds[i], at.radius());
                assertTrue(Math.hypot(x - at.x(), z - at.z()) <= at.radius());
                assertEquals(at, at.estimate(levels[i]));
                if (levels[i] == 99) assertEquals(pin, at);
            }
        }
        // At Waymark the 23-block cell from -138 through -116 has its centre at -127.
        assertEquals(-127, CAMP.x());
        assertEquals(CAMP, new AtlasPin(DIM, -116, 192, "Camp").estimate(25));
        assertNotEquals(CAMP, new AtlasPin(DIM, -115, 192, "Camp").estimate(25));
        assertEquals(-126, new AtlasPin(DIM, -126, 192, "Camp").estimate(99).x());
    }

    @Test void newAndLegacyRadiiSurviveStorageAndTransmission() {
        var pins = List.of(new AtlasPin(DIM, -40, 7, "New").estimate(0),
                new AtlasPin(DIM, 0, 12, "Old", 2), new AtlasPin(DIM, -8, 20, "Shared", 8));
        var json = AtlasPin.CODEC.encodeStart(JsonOps.INSTANCE, pins).getOrThrow();
        assertEquals(pins, AtlasPin.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        var buf = Unpooled.buffer();
        try {
            AtlasPin.STREAM.encode(buf, pins);
            assertEquals(pins, AtlasPin.STREAM.decode(buf));
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }

    @Test void renamingAndSharingPreserveTheReadingAndOldBooksStillLoad() {
        var old = new AtlasPin(DIM, 0, 8, "Old");
        var json = AtlasPin.PIN.encodeStart(JsonOps.INSTANCE, old).getOrThrow();
        assertFalse(json.getAsJsonObject().has("radius"));
        assertEquals(old, AtlasPin.PIN.parse(JsonOps.INSTANCE, json).getOrThrow());
        var renamed = CAMP.change(List.of(CAMP), "Shelter").getFirst();
        assertEquals(CAMP.radius(), renamed.radius());
        assertTrue(CAMP.sameSpot(renamed));
        var map = new PartyMap();
        assertTrue(map.share(PARTY, ME, "A", renamed));
        assertEquals(renamed, map.entries(PARTY).getFirst().pin());
        assertFalse(map.withdraw(PARTY, ME, CAMP));
    }

    @Test void onlyAnAuthorCanWithdrawAndDeparturesPruneInk() {
        var map = new PartyMap();
        map.share(PARTY, ME, "A", CAMP);
        assertFalse(map.withdraw(PARTY, OTHER, CAMP));
        map.share(PARTY, OTHER, "B", CAMP);
        assertEquals(2, map.entries(PARTY).size());
        assertTrue(map.withdraw(PARTY, ME, CAMP));
        assertEquals(OTHER, map.entries(PARTY).getFirst().author());
        map.prune(70, (party, author) -> author.equals(ME));
        assertTrue(map.empty());
    }

    @Test void temporaryPingsExpireAndNeverReachDisk() {
        var map = new PartyMap();
        map.share(PARTY, ME, "A", CAMP);
        assertTrue(map.ping(PARTY, ME, "A", CAMP, 0));
        assertFalse(map.ping(PARTY, ME, "A", CAMP, 39));
        assertTrue(map.ping(PARTY, ME, "A", CAMP, 40));
        assertTrue(map.ping(PARTY, OTHER, "B", CAMP, 41));
        assertEquals(3, map.entries(PARTY).size());
        var copy = PartyMap.load(map.save(new CompoundTag(), null), null);
        assertEquals(List.of(new PartyMap.Entry(ME, "A", CAMP, 0)), copy.entries(PARTY));
        map.prune(339, (a,b) -> true);
        assertEquals(3, map.entries(PARTY).size());
        map.prune(340, (a,b) -> true);
        assertEquals(2, map.entries(PARTY).size());
        map.prune(341, (a,b) -> true);
        assertEquals(copy.entries(PARTY), map.entries(PARTY));
    }

    @Test void fullMapsAllowUpdatesAndPings() {
        var map = new PartyMap();
        for (int i = 0; i < PartyMap.LIMIT; i++) {
            assertTrue(map.share(PARTY, ME, "A", new AtlasPin(DIM, i, i, "Point")));
        }
        assertFalse(map.share(PARTY, ME, "A", CAMP));
        assertTrue(map.share(PARTY, ME, "A", new AtlasPin(DIM, 1, 1, "New")));
        assertTrue(map.ping(PARTY, ME, "A", CAMP, 1));
    }

    @Test void requestAndViewRoundTripWithoutExposingOtherPartiesOrDimensions() {
        var edit = AtlasPin.Edit.from(null, CAMP, "Camp", AtlasPin.Action.SHARE, PARTY);
        var view = new PartySignals(PARTY, DIM, List.of(new PartyMap.Entry(ME, "A", CAMP, 0),
                new PartyMap.Entry(OTHER, "B", new AtlasPin(DIM, 3, 1, "", 4), 300)));
        var buf = Unpooled.buffer();
        try {
            AtlasPin.Edit.CODEC.encode(buf, edit);
            PartySignals.WIRE.encode(buf, view);
            assertEquals(edit, AtlasPin.Edit.CODEC.decode(buf));
            var decoded = PartySignals.WIRE.decode(buf);
            assertFalse(buf.isReadable());
            assertEquals(view.entries(), decoded.forViewer(PARTY, DIM));
            assertTrue(decoded.forViewer(OTHER, DIM).isEmpty());
            assertTrue(decoded.forViewer(PARTY, "other").isEmpty());
        } finally {
            buf.release();
        }
    }
}
