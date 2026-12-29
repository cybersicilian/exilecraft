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
import io.github.mortuusars.chalk.Chalk;
import io.github.mortuusars.chalk.Config;
import io.github.mortuusars.chalk.world.item.component.ChalkBoxContents;
import java.util.List;
import net.mehvahdjukaar.supplementaries.common.block.blocks.BlackboardBlock;
import net.mehvahdjukaar.supplementaries.common.block.tiles.BlackboardBlockTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
    @GameTest(template = "empty")
    public static void chalkOnSlate(GameTestHelper h) {
        var mods = net.neoforged.fml.ModList.get();
        if (mods.isLoaded("chalk") && mods.isLoaded("supplementaries")) Slate.check(h);
        h.succeed();
    }

    // Resolve optional types only after checking both mod ids.
    private static final class Slate {
        static ItemStack stick(DyeColor dye) {
            var stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("chalk:chalk")));
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(Config.Server.CHALK_COLORS.get(dye), true));
            return stack;
        }

        static void check(GameTestHelper h) {
            var level = h.getLevel();
            var at = h.absolutePos(new BlockPos(1, 1, 1));
            var board = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("supplementaries:blackboard"));
            var state = board.defaultBlockState();
            level.setBlockAndUpdate(at, state);
            var tile = (BlackboardBlockTile) level.getBlockEntity(at);
            var face = state.getValue(BlackboardBlock.FACING);
            var hit = new BlockHitResult(Vec3.atCenterOf(at), face, at, false);
            var pixel = BlackboardBlock.getHitSubPixel(hit);
            var box = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("chalk:chalk_box")));
            box.set(Chalk.DataComponents.CHALK_BOX_CONTENTS,
                    new ChalkBoxContents(List.of(stick(DyeColor.RED), stick(DyeColor.BLUE)), 0, 1));
            var player = MockPlayers.join(h, "slate_writer");
            try {
                for (DyeColor dye : List.of(DyeColor.RED, DyeColor.BLUE, DyeColor.BLACK)) {
                    var held = dye == DyeColor.BLUE ? box : stick(dye);
                    player.setItemInHand(InteractionHand.MAIN_HAND, held);
                    var result = state.useItemOn(held, level, player, InteractionHand.MAIN_HAND, hit);
                    h.assertTrue(result.consumesAction() && tile.getPixel(pixel.x, pixel.y) == BlackboardBlock.colorToByte(dye),
                            "Board did not draw " + dye);
                }
            } finally {
                MockPlayers.leave(player);
            }
        }
    }

    @GameTest(template = "empty")
    public static void coolTimberKeepsItsShape(GameTestHelper h) {
        var registry = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        if (!net.neoforged.fml.ModList.get().isLoaded("burnt")) {
            h.succeed();
            return;
        }
        var level = h.getLevel();
        var pos = h.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        for (String name : List.of("burnt:burnt_slab", "burnt:burnt_planks", "burnt:burnt_log",
                "burnt:broken_burnt_log", "burnt:stripped_broken_burnt_log", "burnt:stripped_broken_burnt_log_2",
                "immersive_weathering:charred_slab", "immersive_weathering:charred_log")) {
            if (name.startsWith("immersive_weathering:") && !net.neoforged.fml.ModList.get().isLoaded("immersive_weathering")) continue;
            var block = registry.getOptional(net.minecraft.resources.ResourceLocation.parse(name)).orElseThrow();
            boolean broken = name.contains("broken");
            for (int i = 0; i < 64; i++) {
                var state = block.defaultBlockState();
                boolean both = name.endsWith("_slab") && (i & 1) == 1;
                if (both) state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE,
                        net.minecraft.world.level.block.state.properties.SlabType.DOUBLE);
                var loot = net.minecraft.world.level.block.Block.getDrops(state, level, pos, null, player, new ItemStack(Items.IRON_AXE));
                h.assertTrue(loot.size() == 1 && loot.getFirst().is(broken ? Items.CHARCOAL : block.asItem())
                        && loot.getFirst().getCount() == (broken || both ? 2 : 1), name + " returned " + loot);
            }
        }
        h.succeed();
    }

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
