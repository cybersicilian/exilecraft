package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PackedMealsGameTest {
    private PackedMealsGameTest() {}

    @GameTest(template = "empty")
    public static void upkeepHonoursTheWrapAndKeepsTheCook(GameTestHelper h) {
        var stack = new ItemStack(Items.COOKED_BEEF, 6);
        var food = FoodStacks.food(stack);
        h.assertTrue(food != null && food.tier().isDish(), "Cooked beef is a dish");
        var original = FoodStamp.of(3, 2, 17, new Spoilage.Shelf(2, 8, true));
        stack.set(ExileFood.STAMP.get(), original);
        for (boolean bottle : new boolean[]{false, true}) {
            var part = stack.split(bottle ? 1 : 4);
            CookingPerks.pack(part, 4, bottle);
            var restored = ItemStack.parse(h.getLevel().registryAccess(), part.save(h.getLevel().registryAccess())).orElseThrow();
            var current = restored.get(ExileFood.STAMP.get()).withShelf(FoodStacks.shelf(restored, food));
            h.assertTrue(current.shelf().neverSpoils() && current.grade() == 2 && current.cookLevel() == 17,
                    "Container upkeep must not undo packing or promote the original cook");
            h.assertTrue(CookingPerks.canned(restored) == bottle, "Only the bottle extends effects");
            h.assertFalse(CookingPerks.packable(restored, food, 4, true), "No second packing");
        }
        h.assertTrue(stack.getCount() == 1 && original.equals(stack.get(ExileFood.STAMP.get())), "Unpacked remainder");
        h.assertFalse(CookingPerks.packable(stack, food, 20, false), "No recovery of spoiled food");
        h.succeed();
    }
}
