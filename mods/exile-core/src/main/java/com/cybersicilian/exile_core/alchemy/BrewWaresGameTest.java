package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gear.Wares;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #755: a draught or flask made as goods ({@link Wares#make}) carries its kind's earliest brew, not an empty bottle. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BrewWaresGameTest {
    private BrewWaresGameTest() {}

    @GameTest(template = "empty")
    public static void goodsDraughtsAndFlasksCarryABrew(GameTestHelper helper) {
        ItemStack draught = Wares.make(AlchemyRegistry.DRAUGHT.get(), 3);
        AlchemyComponents.Brew d = draught.get(AlchemyRegistry.BREW.get());
        if (d == null || d.effects().isEmpty()) helper.fail("a goods draught has no brew");
        if (!"draught".equals(d.kind())) helper.fail("a goods draught's brew is a " + d.kind());
        if (draught.getCount() != 3) helper.fail("count " + draught.getCount() + ", not 3");
        AlchemyComponents.Brew f = Wares.make(AlchemyRegistry.FLASK.get(), 1).get(AlchemyRegistry.BREW.get());
        if (f == null || f.effects().isEmpty()) helper.fail("a goods flask has no brew");
        if (f.maxCharges() <= 0 || f.charges() != f.maxCharges()) helper.fail("a goods flask comes full: " + f.charges() + "/" + f.maxCharges());
        helper.succeed();
    }
}
