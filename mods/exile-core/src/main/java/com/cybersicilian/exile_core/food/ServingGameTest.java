package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.gear.BrokenGear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Full pack coverage requires Create Confectionery, Create Addition and Hybrid Birds (#3751). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ServingGameTest {
    private ServingGameTest() {}

    @GameTest(template = "empty")
    public static void aSavedServingReturnsOneBowl(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h,"food_portion");
        try {
            ItemStack dish = new ItemStack(Items.MUSHROOM_STEW);
            var input = java.util.List.of(new ItemStack(Items.RED_MUSHROOM),new ItemStack(Items.BROWN_MUSHROOM),
                    new ItemStack(Items.BOWL));
            var recipe = DishIngredients.collect(input);
            h.assertTrue(recipe.size()==2,"count ingredients, not the vessel");
            DishIngredients.record(dish,recipe);
            h.assertTrue(ItemStack.isSameItemSameComponents(DishIngredients.withoutRecipe(dish),
                    new ItemStack(Items.MUSHROOM_STEW)),"pot can accept another serving");
            var whole = FoodStacks.food(dish);
            ItemStack saved = Portions.save(p,dish);
            h.assertTrue(dish.isEmpty() && saved.is(Items.BOWL) && EatingPerks.isLeftover(saved),"one edible bowl");
            var rest = FoodStacks.food(saved);
            h.assertTrue(whole.firstHalfCalories()+rest.calories()==whole.calories(),"conserve calories");
            h.assertTrue(Portions.save(p,saved).isEmpty(),"no splitting a second time");
            p.getFoodData().setFoodLevel(5);
            ItemStack bowl = saved.finishUsingItem(h.getLevel(),p);
            h.assertTrue(ItemStack.matches(bowl,new ItemStack(Items.BOWL)),"one empty bowl after finishing");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void eachBarPaysOnceAndDisappears(GameTestHelper h) {
        if (!ModList.get().isLoaded("create_confectionery")) {
            ExileCore.LOGGER.info("ServingGameTest: full bars skipped without Create Confectionery");
            h.succeed();
            return;
        }
        ServerPlayer p = MockPlayers.join(h, "food_bars");
        try {
            var reserve = ExileXp.of(p).calories();
            h.assertTrue(BrokenGear.managed(new ItemStack(Items.IRON_PICKAXE)), "lost normal tool protection");
            for (String flavor : new String[]{"", "black_", "white_", "ruby_"}) {
                String id = "create_confectionery:full_" + flavor + "chocolate_bar";
                int kcal = flavor.equals("ruby_") || flavor.equals("white_") ? 1560 : 1500;
                ItemStack bar = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
                h.assertTrue(bar.getMaxDamage() == 16 && !BrokenGear.managed(bar), id + " needs 16 consumable uses");
                for (int i = 0; i < 16; ++i) {
                    reserve.drain(reserve.max());
                    p.getFoodData().setFoodLevel(5);
                    int expected = (i + 1) * kcal / 16 - i * kcal / 16;
                    h.assertTrue(!bar.isEmpty() && bar.getDamageValue() == i, id + " wrong use " + i);
                    var food = FoodStacks.food(bar);
                    h.assertTrue(food != null && food.calories() == expected, id + " preview " + i);
                    bar = EventHooks.onItemUseFinish(p, bar.copy(), 0, bar.finishUsingItem(h.getLevel(), p));
                    h.assertTrue(reserve.calories() == expected, id + " credited " + reserve.calories());
                }
                h.assertTrue(bar.isEmpty(), id + " left a broken bar");
            }
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void placedBitesCreditOnlySuccessfulUses(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "food_places");
        try {
            checkBlock(h, p, Blocks.CAKE, 7, 1400);
            if (ModList.get().isLoaded("createaddition"))
                checkBlock(h, p, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createaddition:honey_cake")), 7, 2400);
            if (ModList.get().isLoaded("hybrid_birds"))
                checkBlock(h, p, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("hybrid_birds:turducken")), 10, 1600);
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    private static void checkBlock(GameTestHelper h, ServerPlayer p, Block block, int bites, int kcal) {
        var level = h.getLevel();
        var reserve = ExileXp.of(p).calories();
        BlockPos pos = h.absolutePos(new BlockPos(1, 2, 1));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        reserve.drain(reserve.max());
        p.getFoodData().setFoodLevel(20);
        level.getBlockState(pos).useWithoutItem(level, p, hit);
        h.assertTrue(reserve.calories() == 0, block + " fed a refused bite");
        for (int i = 0; i < bites; ++i) {
            p.getFoodData().setFoodLevel(5);
            reserve.drain(reserve.max());
            level.getBlockState(pos).useWithoutItem(level, p, hit);
            int expected = (i + 1) * kcal / bites - i * kcal / bites;
            h.assertTrue(reserve.calories() == expected, block + " bite " + i + " credited " + reserve.calories());
        }
        h.assertTrue(level.isEmptyBlock(pos), block + " remains after " + bites + " bites");
    }
}
