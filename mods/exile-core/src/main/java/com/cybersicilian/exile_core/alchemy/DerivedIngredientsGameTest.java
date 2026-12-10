package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.MakeupPath;
import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Paths from makeup (#976): an item the roster doesn't list brews by what it is made of. Bread (starch and protein,
 * restorative) heads north; gunpowder (saltpetre and sulphur, volatile) heads west; both run the full length, and the
 * ids they brew under resolve back for the solver and remembered recipes.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DerivedIngredientsGameTest {
    private DerivedIngredientsGameTest() {}

    @GameTest(template = "empty")
    public static void restorativeHeadsNorthVolatileHeadsWest(GameTestHelper h) {
        AlchemyTables.Ingredient bread = AlchemyTables.ingredientFor(new ItemStack(Items.BREAD));
        h.assertTrue(bread != null, "bread has a path from its makeup");
        Vec3 north = bread.rules().end();
        h.assertTrue(north.y() > 1.9 && Math.abs(north.x()) < 1e-6, "bread heads north the full length: " + north);

        AlchemyTables.Ingredient powder = AlchemyTables.ingredientFor(new ItemStack(Items.GUNPOWDER));
        h.assertTrue(powder != null, "gunpowder has a path from its makeup");
        Vec3 west = powder.rules().end();
        h.assertTrue(west.x() < -1.9 && Math.abs(west.y()) < 1e-6, "gunpowder heads west the full length: " + west);
        h.assertTrue(Math.abs(west.length() - MakeupPath.LENGTH) < 1e-6, "a derived path runs the roster's length");

        h.assertTrue(AlchemyTables.ingredient(bread.rules().id()) != null
                        && AlchemyTables.ingredientRules().containsKey(powder.rules().id()),
                "derived ids resolve for the solver");
        h.assertTrue(AlchemyTables.ingredientFor(new ItemStack(Items.PAPER)) == null, "paper (cellulose) doesn't steer: no path");
        h.succeed();
    }
}
