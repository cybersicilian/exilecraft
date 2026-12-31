package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile.rules.district.DistrictKind.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.net.BuildNetwork.Batch;
import com.cybersicilian.exile_command.net.BuildNetwork.Need;
import com.cybersicilian.exile_command.net.DistrictNetwork;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

class MaterialSourceTest {
    private static final Map<String, DistrictKind> GROUND = Map.of("log", WOODLOT, "cobble", MINE, "wheat", FIELD);

    @Test void finishedAndUnknownGoodsNeverSuggestAnotherHarvest() {
        assertNull(MaterialSource.find(null, List.of(), GROUND::get));
        assertNull(MaterialSource.find(new Need("log", 30, 30, false), List.of(), GROUND::get));
        assertNull(MaterialSource.find(new Need("alien:my_log", 3, 0, false), List.of(), GROUND::get));
        for (var e : GROUND.entrySet()) {
            var result = MaterialSource.find(new Need(e.getKey(), 2, 1, false), List.of(), GROUND::get);
            assertEquals(new MaterialSource(e.getValue(), e.getKey()), result);
        }
    }

    @Test void onlyTheNextUnfilledBatchPointsToTheActualShortIngredient() {
        var site = new Need("fitting", 8, 2, true);
        var other = new Batch("fence", 3, List.of(new Need("log", 4, 0, false)));
        var known = new Need("log", 5, 5, false);
        var raw = new Need("cobble", 3, 1, false);
        var kit = new Batch("fitting", 4, List.of(known, raw));
        assertNull(MaterialSource.find(site, List.of(other), GROUND::get));
        assertNull(MaterialSource.find(site, List.of(new Batch("fitting", 1, List.of(known))), GROUND::get));
        var result = MaterialSource.find(site, List.of(other, kit), GROUND::get);
        assertEquals(new MaterialSource(MINE, "cobble"), result);
        assertNull(MaterialSource.find(new Need("fitting", 2, 2, true), List.of(kit), GROUND::get));
        assertNull(MaterialSource.find(new Need("fitting", 2, 0, false), List.of(kit), GROUND::get));
    }

    private static DistrictTray.Shown lot(int id, DistrictKind kind, int priority) {
        return new DistrictTray.Shown(new DistrictNetwork.View(id, kind.id(), "Plot", 1, new long[0],
                "", priority, null), kind, null);
    }

    @Test void useAStableLotAcrossRefreshAndGuidePaintingOnlyWhenMissing() {
        var lots = List.of(lot(4, WOODLOT, 0), lot(3, MINE, 0), lot(9, WOODLOT, 1), lot(7, WOODLOT, 2));
        assertEquals(2, MaterialSource.choice(WOODLOT, 4, lots));
        assertEquals(3, MaterialSource.choice(WOODLOT, 7, lots));
        assertEquals(0, MaterialSource.choice(WOODLOT, 7, lots.reversed()));
        assertEquals(1, MaterialSource.choice(MINE, 7, lots));
        assertEquals(-1, MaterialSource.choice(FIELD, 4, lots));
        assertEquals(-1, MaterialSource.choice(MINE, 3, List.of()));
    }

    @Test void onePressCannotOpenOverviewWhileOpeningZonesOrConfirmAGift() {
        var keys = new CommandKeys();
        for (int key : List.of(GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER,
                GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_P, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_V,
                GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_7, GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD,
                GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_K, GLFW.GLFW_KEY_N)) {
            assertFalse(keys.repeated(key));
            for (int i = 0; i < 20; i++) {
                assertTrue(keys.repeated(key));
                assertFalse(keys.repeated(GLFW.GLFW_KEY_DOWN));
            }
            keys.release(key);
            assertFalse(keys.repeated(key));
        }
    }
}
