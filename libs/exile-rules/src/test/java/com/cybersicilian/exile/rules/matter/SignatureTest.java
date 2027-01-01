package com.cybersicilian.exile.rules.matter;

import com.cybersicilian.exile.rules.spellcraft.RuneMaterials;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneMaterials.Base.COPPER;

class SignatureTest {
    @Test void hasteBelongsToTheFloor() {
        for (String id:new String[]{"minecraft:copper_block","minecraft:oxidized_copper",
                "minecraft:waxed_copper_block","tconstruct:cobalt_block"})
            assertEquals(COPPER,RuneMaterials.identity(id));
        assertNotEquals(COPPER,RuneMaterials.identity("chemlib:silver_metal_block"));
        assertNotEquals(COPPER,RuneMaterials.identity("invented:conductive_casing"));
    }
}
