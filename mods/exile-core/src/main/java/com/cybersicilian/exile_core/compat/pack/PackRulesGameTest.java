package com.cybersicilian.exile_core.compat.pack;

import com.cybersicilian.exile.rules.CalorieReserve;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The backpack's food and fuel rules (#951), run without Sophisticated Backpacks: the hook points
 * ({@code FeedingUpgradeMealMixin}; the cooking upgrades' {@code CookingLogic.getBurnTime}, which reads
 * {@code ItemStack.getBurnTime} and so the fuel table's {@code FurnaceFuelBurnTimeEvent}) are checked against
 * Sophisticated Core 1.5.43's jar, not here. The placed pack's chest rule is {@link PlacedPacks} (#2647).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PackRulesGameTest {
    private PackRulesGameTest() {}

    /** Two campfire meals, beef first: fresh, the pack's order is kept; once beef was eaten, chicken goes first. */
    @GameTest(template = "empty")
    public static void feedingPicksAVariedMealOverARepeat(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "pack_feeder");
        try {
            PlayerData data = ExileXp.of(p);
            CalorieReserve reserve = data.calories();
            reserve.drain(reserve.calories());
            ItemStackHandler pack = new ItemStackHandler(3);
            pack.setStackInSlot(0, new ItemStack(Items.COOKED_BEEF, 4));
            pack.setStackInSlot(1, new ItemStack(Items.COOKED_CHICKEN, 4));
            pack.setStackInSlot(2, new ItemStack(Items.COBBLESTONE));
            List<Integer> fresh = PackMeals.order(p, pack);
            h.assertTrue(fresh.equals(List.of(0, 1)), "fresh order " + fresh + ", expected [0, 1] (no stone)");
            data.stomach().eat(FoodStacks.food(new ItemStack(Items.COOKED_BEEF)), 1.0);
            List<Integer> after = PackMeals.order(p, pack);
            h.assertTrue(after.equals(List.of(1, 0)), "after beef " + after + ", expected chicken first [1, 0]");
            reserve.eat(reserve.max());
            h.assertTrue(PackMeals.order(p, pack).isEmpty(), "a full reserve still took a meal");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    /**
     * A named fuel (kiln kindling, 50 in {@code exile/fuel/fuel.json}) burns for the table's figure when a smoker asks,
     * as the backpack's smoking upgrade does (it then halves it, as the world's smoker does).
     */
    @GameTest(template = "empty")
    public static void smokingBurnTimeIsTheFuelTables(GameTestHelper h) {
        var kindling = BuiltInRegistries.ITEM.getTag(PotteryRegistry.KINDLING);
        h.assertTrue(kindling.isPresent() && kindling.get().size() > 0, "#exile_core:pottery/kiln_kindling is empty");
        ItemStack fuel = new ItemStack(kindling.get().get(0));
        int expected = EnergyUnits.burnTicksOf(FuelTable.joules(fuel));
        int smoking = fuel.getBurnTime(RecipeType.SMOKING);
        h.assertTrue(smoking == expected, fuel.getItem() + " burns " + smoking + " ticks in a smoker; table says " + expected);
        h.succeed();
    }
}
