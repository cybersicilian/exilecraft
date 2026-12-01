package io.github.stainlessstasis.satiscraftory;

import io.github.stainlessstasis.satiscraftory.factory_component.miner.OreChoice;
import io.github.stainlessstasis.satiscraftory.factory_component.miner.OreRichness;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OreChoiceTest {
    private static final List<String> GROUND = OreChoice.offered(Map.of("iron", 40, "coal", 12, "tin", 12, "gold", 3));

    @Test
    void kindsTooLeanToMineAreNotOfferedAndTheRestRunCommonestFirst() {
        assertEquals(List.of("iron", "coal", "tin"), GROUND, "gold under the minimum is left out; ties go by name");
        assertEquals(List.of(), OreChoice.offered(Map.of("gold", OreRichness.MIN_ORE - 1)));
    }

    @Test
    void anUnsetMinerMinesTheCommonestAsBefore() {
        assertEquals("iron", OreChoice.resolve(GROUND, null));
        assertEquals(OreRichness.dominant(Map.of("iron", 40, "coal", 12)).kind(), OreChoice.resolve(GROUND, null));
    }

    @Test
    void thePlayersPickHoldsWhileTheGroundOffersIt() {
        assertEquals("tin", OreChoice.resolve(GROUND, "tin"));
        assertEquals("iron", OreChoice.resolve(GROUND, "gold"), "a pick the rescan no longer offers falls back");
        assertNull(OreChoice.resolve(List.of(), "tin"), "nothing offered: the miner idles");
    }

    @Test
    void cyclingWalksTheOfferedKindsAndWraps() {
        assertEquals("coal", OreChoice.next(GROUND, "iron"));
        assertEquals("tin", OreChoice.next(GROUND, "coal"));
        assertEquals("iron", OreChoice.next(GROUND, "tin"));
        assertEquals("iron", OreChoice.next(GROUND, "gold"), "from a kind no longer offered, start at the commonest");
        assertEquals("iron", OreChoice.next(List.of("iron"), "iron"), "one kind cycles to itself");
        assertNull(OreChoice.next(List.of(), null));
    }
}
