package com.cybersicilian.exile_wilderness.world.atlas;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

class AtlasNavigationTest {
    private static final String HERE = "minecraft:overworld";
    private static final AtlasPin EMPTY = new AtlasPin(HERE, -128, 4, "");
    private static final int[] FRAME = {10, 20, 234, 144};

    @Test void panZoomAndNegativeBlocksRoundTrip() {
        for (float scale : new float[]{0.0625f, 0.5f, 1, 4}) {
            var view = new AtlasView(FRAME, -119.25, 9.5, scale);
            assertEquals(-128, view.blockX(view.x(-127.5)));
            assertEquals(4, view.blockZ(view.y(4.5)));
            assertEquals(-1, view.blockX(view.x(-0.1)));
            assertEquals(122, view.x(view.cx()));
            assertEquals(82, view.y(view.cz()));
        }
    }

    @Test void fitUsesBothAxesAndDistantBearingsStayOnTheFrame() {
        float[] scales = {0.0625f, 0.25f, 0.5f, 1, 2};
        assertEquals(2, AtlasView.fit(FRAME, 400, 200, scales));
        assertEquals(1, AtlasView.fit(FRAME, 400, 201, scales));
        assertEquals(0, AtlasView.fit(FRAME, 50000, 0, scales));
        var view = new AtlasView(FRAME, -20, 7, 0.5f);
        var edge = view.locate(9980, -4993, 8);
        assertFalse(edge.inside());
        assertEquals(226, edge.x());
        assertEquals(30, edge.y());
        assertTrue(view.locate(-20, 7, 8).inside());
    }

    @Test void nearbyPinsArePickedByDistanceInTheRightDimension() {
        var view = new AtlasView(FRAME, -127.5, 4.5, 1);
        var a = new AtlasPin(HERE, -128, 4, "Home");
        var b = new AtlasPin(HERE, -125, 4, "Well");
        var c = new AtlasPin("minecraft:the_nether", -128, 4, "Gate");
        var pins = List.of(a, b, c);
        assertEquals(a, view.hit(pins, HERE, 122, 82));
        assertEquals(b, view.hit(pins, HERE, 125, 82));
        assertEquals(c, view.hit(pins, c.dimension(), 122, 82));
        assertEquals(b, view.hit(pins, HERE, 130, 75));
        assertNull(view.hit(pins, HERE, 160, 82));
    }

    @Test void editsDoNotMutateCopiesOrReplaceLaterNames() {
        var first = EMPTY.change(List.of(), "Bridge");
        var renamed = first.getFirst().change(first, "Ford");
        assertEquals("Bridge", first.getFirst().name());
        assertEquals("Ford", renamed.getFirst().name());
        assertSame(renamed, EMPTY.change(renamed, "Old road"));
        assertSame(renamed, first.getFirst().change(renamed, ""));
        assertTrue(renamed.getFirst().change(renamed, "").isEmpty());
        assertEquals(2, new AtlasPin("other", -128, 4, "").change(renamed, "Gate").size());
    }

    @Test void invalidNamesAndExtraPinsAreRejectedButAFullBookCanBeEdited() {
        List<AtlasPin> pins = List.of();
        for (String invalid : List.of("", "  ", "a\nb", "§c", "a".repeat(AtlasPin.LENGTH + 1))) {
            assertSame(pins, EMPTY.change(pins, invalid));
        }
        for (int i = 0; i < AtlasPin.LIMIT; i++) pins = new AtlasPin(HERE, i, i, "").change(pins, "Camp");
        assertEquals(AtlasPin.LIMIT, pins.size());
        assertSame(pins, EMPTY.change(pins, "Extra"));
        assertEquals("Renamed", pins.getFirst().change(pins, "Renamed").getFirst().name());
        assertEquals(AtlasPin.LIMIT - 1, pins.getFirst().change(pins, "").size());
    }

    @Test void saveAndNetworkCarryDimensionAndName() {
        var pins = EMPTY.change(List.of(), "Café · 西");
        var json = AtlasPin.CODEC.encodeStart(JsonOps.INSTANCE, pins).getOrThrow();
        assertEquals(pins, AtlasPin.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        var buffer = Unpooled.buffer();
        try {
            AtlasPin.STREAM.encode(buffer, pins);
            assertEquals(pins, AtlasPin.STREAM.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }

    @Test void sameBearingAndCoincidentMembersKeepAllNames() {
        record Point(String name, int x, int z) {}
        var points = List.of(new Point("A", 20, 0), new Point("B", 20, 0), new Point("C", 500, 20),
                new Point("D", 1000, 40), new Point("E", -400, 0));
        var groups = new AtlasView(FRAME, 0, 0, 1).groups(points, Point::x, Point::z, 8);
        assertEquals(3, groups.size());
        assertEquals(points.subList(0, 2), groups.getFirst().members());
        assertEquals(points.subList(2, 4), groups.get(1).members());
        assertFalse(groups.get(1).at().inside());
        assertEquals("E", groups.getLast().members().getFirst().name());
    }
}
