package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The server-side makeup (#974): the server loaded {@code exile/makeup} on reload, and bone, gunpowder and bread read as
 * their compounds over their element rows.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MakeupGameTest {
    private MakeupGameTest() {}

    @GameTest(template = "empty")
    public static void boneGunpowderBread(GameTestHelper helper) {
        Makeup bone = MakeupData.of(Items.BONE);
        helper.assertTrue(bone.parts("calcium_phosphate") > bone.parts("collagen") && bone.parts("collagen") > 0,
                "bone is mostly calcium phosphate, some collagen: " + bone.parts());
        helper.assertTrue(bone.elements().get(0).equals("Ca") && bone.hasElement("P") && bone.hasElement("N"),
                "bone's elements lead with calcium and include what its collagen adds: " + bone.elements());
        helper.assertTrue(bone.has(Makeup.Flag.PHOSPHORUS) && bone.has(Makeup.Property.RESTORATIVE), "bone feeds phosphorus and mends");

        Makeup powder = MakeupData.of(Items.GUNPOWDER);
        helper.assertTrue(powder.compounds().get(0).id().equals("potassium_nitrate"), "gunpowder is mostly saltpetre: " + powder.parts());
        helper.assertTrue(powder.has(Makeup.Property.VOLATILE) && powder.has(Makeup.Flag.FUEL), "gunpowder is volatile and burns");
        helper.assertTrue(powder.hasElement("K") && powder.hasElement("S"), "gunpowder holds potassium and sulphur: " + powder.elements());

        Makeup bread = MakeupData.of(Items.BREAD);
        helper.assertTrue(bread.compounds().get(0).id().equals("starch"), "bread is mostly starch: " + bread.parts());
        helper.assertTrue(bread.has(Makeup.Property.RESTORATIVE) && !bread.has(Makeup.Property.TOXIC), "bread nourishes, no poison");
        helper.assertTrue(bread.hasElement("C") && bread.hasElement("N"), "bread's elements: " + bread.elements());

        helper.assertTrue(!MakeupData.of(Items.IRON_INGOT).elements().isEmpty() && MakeupData.of(Items.IRON_INGOT).parts().isEmpty(),
                "an item with only an element row keeps its elements");
        helper.succeed();
    }
}
