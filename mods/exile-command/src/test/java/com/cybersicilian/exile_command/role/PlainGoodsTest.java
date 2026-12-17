package com.cybersicilian.exile_command.role;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlainGoodsTest {
    private static final Set<String> VANILLA = Set.of("oak_planks", "dark_oak_planks", "stone", "stone_bricks", "cobblestone", "deepslate");

    private static Optional<String> base(String path) {
        return PlainGoods.base(path, VANILLA::contains);
    }

    @Test
    void aPatternIsPaidForWithWhatItIsCutFrom() {
        assertEquals(Optional.of("oak_planks"), base("basket_weave_oak_planks"));
        assertEquals(Optional.of("dark_oak_planks"), base("fine_dark_oak_planks"), "the longest name, not a part of it");
        assertEquals(Optional.of("stone_bricks"), base("stone_bricks_running_bond"));
        assertEquals(Optional.of("cobblestone"), base("cobblestone_windmill_weave_path"));
    }

    @Test
    void aNameWithNoPlainBlockInItKeepsItsOwn() {
        assertEquals(Optional.empty(), base("crate_of_apples"));
    }
}
