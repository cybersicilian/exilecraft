package com.cybersicilian.exile_core.accessory;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Combinations on a real level: matching, the host kept, parts flattened through a chain. Vanilla items stand in. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AccessoryGameTest {
    private static final ResourceLocation BOOTS = ResourceLocation.withDefaultNamespace("leather_boots");
    private static final ResourceLocation FEATHER = ResourceLocation.withDefaultNamespace("feather");
    private static final ResourceLocation STRING = ResourceLocation.withDefaultNamespace("string");
    private static final ResourceLocation FIRST = AccessoryRegistry.id("combo/test_first");
    private static final ResourceLocation SECOND = AccessoryRegistry.id("combo/test_second");

    private AccessoryGameTest() {}

    private static CraftingInput grid(ItemStack... stacks) {
        return CraftingInput.of(2, 2, List.of(stacks));
    }

    @GameTest(template = "empty")
    public static void combinationsJoinAndChain(GameTestHelper helper) {
        var level = helper.getLevel();
        var first = new AccessoryComboRecipe(FIRST, List.of(BOOTS, FEATHER), List.of(Ingredient.of(Items.GOLD_NUGGET)));
        ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
        boots.setDamageValue(7);
        CraftingInput laid = grid(new ItemStack(Items.FEATHER), new ItemStack(Items.GOLD_NUGGET), boots, ItemStack.EMPTY);
        helper.assertTrue(first.matches(laid, level), "boots, feather and a nugget make the first combination");
        helper.assertFalse(first.matches(grid(new ItemStack(Items.FEATHER), boots, ItemStack.EMPTY, ItemStack.EMPTY), level),
                "no combination without its cost");
        helper.assertFalse(first.matches(grid(new ItemStack(Items.FEATHER), new ItemStack(Items.GOLD_NUGGET), boots,
                new ItemStack(Items.STICK)), level), "no combination with something extra laid out");

        ItemStack made = first.assemble(laid, level.registryAccess());
        Fused fused = made.get(AccessoryRegistry.FUSED.get());
        helper.assertTrue(made.is(Items.LEATHER_BOOTS) && made.getDamageValue() == 7, "the host keeps its item and wear");
        helper.assertTrue(fused != null && fused.combo().equals(FIRST) && fused.parts().size() == 1
                && fused.parts().get(0).is(Items.FEATHER), "the host holds the feather");
        helper.assertTrue(made.has(DataComponents.ITEM_NAME), "the result is named for its combination");
        helper.assertFalse(first.matches(grid(new ItemStack(Items.FEATHER), new ItemStack(Items.GOLD_NUGGET), made,
                ItemStack.EMPTY), level), "a combined accessory counts as its combination, not its item");

        var second = new AccessoryComboRecipe(SECOND, List.of(FIRST, STRING), List.of());
        CraftingInput chain = grid(new ItemStack(Items.STRING), made, ItemStack.EMPTY, ItemStack.EMPTY);
        helper.assertTrue(second.matches(chain, level), "a combination takes a combined accessory by its combination");
        helper.assertFalse(second.matches(grid(new ItemStack(Items.STRING), boots, ItemStack.EMPTY, ItemStack.EMPTY), level),
                "plain boots are not the first combination");
        ItemStack chained = second.assemble(chain, level.registryAccess());
        Fused flat = chained.get(AccessoryRegistry.FUSED.get());
        helper.assertTrue(flat != null && flat.combo().equals(SECOND)
                && flat.parts().stream().map(s -> s.getItem()).toList().equals(List.of(Items.FEATHER, Items.STRING)),
                "a chain holds the plain parts, flat: feather, then string");
        helper.assertTrue(Fused.plain(chained).get(AccessoryRegistry.FUSED.get()) == null
                && !Fused.plain(chained).has(DataComponents.ITEM_NAME), "plain() takes the combination off");
        helper.succeed();
    }
}
