package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The hearth (#3438, {@link Hearths}; docs/plans/graded-storage-and-hearths.md § 3): every stove, oven and smoking
 * station in {@code #exile_core:hearths} forms only with a chimney breast of masonry behind its back, the block behind
 * and {@link Hearths#FLUE} above it; a breast in front, or one of planks, does not count; and a lit mouth whose breast
 * goes (by any hand: a player, a piston, an explosion) goes out at its next tick. Mouths whose mods are absent are
 * skipped; the test fails only when no mouth is registered at all.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HearthGameTest {
    private static final BlockPos MOUTH = new BlockPos(2, 1, 2);
    /** Mouths face south here, so the breast stands north of them. */
    private static final Direction FRONT = Direction.SOUTH;
    private static final ResourceLocation STOVE = ResourceLocation.fromNamespaceAndPath("farmersdelight", "stove");

    private HearthGameTest() {}

    @GameTest(template = "empty")
    public static void everyMouthFormsOnlyWithABreastBehindIt(GameTestHelper helper) {
        List<Block> mouths = mouths();
        if (mouths.isEmpty()) {
            helper.fail("no #exile_core:hearths mouth is registered");
            return;
        }
        List<String> faults = new ArrayList<>();
        BlockPos at = helper.absolutePos(MOUTH);
        helper.assertTrue(Hearths.canTick(helper.getLevel(), at, Blocks.CHEST.defaultBlockState()), "ordinary ticker");
        for (Block mouth : mouths) {
            clear(helper);
            helper.setBlock(MOUTH, facing(mouth.defaultBlockState()));
            String id = BuiltInRegistries.BLOCK.getKey(mouth).toString();
            BlockState state = helper.getLevel().getBlockState(at);
            if (Hearths.canTick(helper.getLevel(), at, state)) faults.add(id + " ticked without a breast");
            if (faced(mouth)) {
                BlockPos cold = new BlockPos(-24_000_001, 64, 0);
                BlockState west = state.setValue(HorizontalDirectionalBlock.FACING, Direction.WEST);
                if (Hearths.canTick(helper.getLevel(), cold, west)) faults.add(id + " ticked beside a cold chunk");
                helper.assertTrue(helper.getLevel().getChunkSource().getChunkNow(-1_500_000, 0) == null,
                        "a ticking hearth loaded its neighbour");
            }
            List<BlockPos> gaps = Hearths.gaps(helper.getLevel(), at);
            if (gaps.size() != Hearths.FLUE + 1) faults.add(id + " alone lacks " + gaps.size() + " breast cells");
            if (faced(mouth) && !gaps.contains(helper.absolutePos(MOUTH.relative(FRONT.getOpposite()))))
                faults.add(id + " doesn't look for its breast behind its back");
            if (faced(mouth)) {
                breast(helper, FRONT, Blocks.BRICKS);
                if (Hearths.formed(helper.getLevel(), at)) faults.add(id + " formed with its breast in front of it");
                breast(helper, FRONT, Blocks.AIR);
            }
            breast(helper, FRONT.getOpposite(), Blocks.OAK_PLANKS);
            if (Hearths.formed(helper.getLevel(), at)) faults.add(id + " formed with a breast of planks");
            breast(helper, FRONT.getOpposite(), Blocks.BRICKS);
            if (!Hearths.formed(helper.getLevel(), at)) faults.add(id + " didn't form with a brick breast behind it");
            if (!Hearths.canTick(helper.getLevel(), at, state)) faults.add(id + " formed but did not tick");
            BlockPos middle = MOUTH.relative(FRONT.getOpposite()).above();
            helper.setBlock(middle, Blocks.AIR);
            if (Hearths.canTick(helper.getLevel(), at, state)) faults.add(id + " ignored a broken flue");
            helper.setBlock(middle, Blocks.BRICKS);
            if (!Hearths.canTick(helper.getLevel(), at, state)) faults.add(id + " ignored a repaired flue");
            helper.setBlock(MOUTH.relative(FRONT.getOpposite()).above(Hearths.FLUE), Blocks.COBBLESTONE_WALL);
            if (!Hearths.formed(helper.getLevel(), at)) faults.add(id + " didn't take a wall as its flue's top");
        }
        clear(helper);
        report(helper, faults);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLitMouthGoesOutWhenItsBreastGoes(GameTestHelper helper) {
        Block mouth = litMouth(helper);
        if (mouth == null) {
            ExileCore.LOGGER.warn("HearthGameTest: farmersdelight:stove is not here; skipped");
            helper.succeed();
            return;
        }
        clear(helper);
        breast(helper, FRONT.getOpposite(), Blocks.BRICKS);
        helper.setBlock(MOUTH, facing(mouth.defaultBlockState()).setValue(BlockStateProperties.LIT, true));
        // formed, it stays lit through its ticks; then the breast's middle is knocked out without a player
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(lit(helper), BuiltInRegistries.BLOCK.getKey(mouth) + " went out in a formed hearth");
            helper.setBlock(MOUTH.relative(FRONT.getOpposite()).above(), Blocks.AIR);
            helper.succeedWhen(() -> helper.assertTrue(!lit(helper), "a mouth without its breast stayed lit"));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUnformedMouthDoesNotStayLit(GameTestHelper helper) {
        Block mouth = litMouth(helper);
        if (mouth == null) {
            ExileCore.LOGGER.warn("HearthGameTest: farmersdelight:stove is not here; skipped");
            helper.succeed();
            return;
        }
        clear(helper);
        // lit by automation or a dispenser, never through the refused hand: it still goes out unformed
        helper.setBlock(MOUTH, facing(mouth.defaultBlockState()).setValue(BlockStateProperties.LIT, true));
        helper.succeedWhen(() -> helper.assertTrue(!lit(helper), "an unformed mouth stayed lit"));
    }

    /**
     * A mouth that stays lit by itself and ticks: Farmer's Delight's stove (lit until doused, no fuel to run out), else
     * none, since the others burn fuel and would go out on their own.
     */
    private static Block litMouth(GameTestHelper helper) {
        Block stove = BuiltInRegistries.BLOCK.get(STOVE);
        return stove != Blocks.AIR && mouths().contains(stove) && lights(helper, stove) ? stove : null;
    }

    /** The registered mouths, in tag order. */
    private static List<Block> mouths() {
        List<Block> out = new ArrayList<>();
        for (Holder<Block> h : BuiltInRegistries.BLOCK.getTagOrEmpty(Hearths.MOUTHS)) out.add(h.value());
        return out;
    }

    private static boolean faced(Block mouth) {
        return mouth.defaultBlockState().hasProperty(HorizontalDirectionalBlock.FACING);
    }

    private static BlockState facing(BlockState state) {
        return state.hasProperty(HorizontalDirectionalBlock.FACING) ? state.setValue(HorizontalDirectionalBlock.FACING, FRONT) : state;
    }

    /** Whether {@code mouth} has a lit state and a block entity that ticks on the server, which the hearth governs. */
    private static boolean lights(GameTestHelper helper, Block mouth) {
        BlockState state = mouth.defaultBlockState();
        if (!state.hasProperty(BlockStateProperties.LIT) || !(mouth instanceof EntityBlock entity)) return false;
        BlockEntity be = entity.newBlockEntity(helper.absolutePos(MOUTH), state);
        return be != null && entity.getTicker(helper.getLevel(), state, be.getType()) != null;
    }

    private static boolean lit(GameTestHelper helper) {
        BlockState s = helper.getBlockState(MOUTH);
        return s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT);
    }

    /** Fills the breast column on {@code side} of the mouth, its level and {@link Hearths#FLUE} above, with {@code block}. */
    private static void breast(GameTestHelper helper, Direction side, Block block) {
        for (int up = 0; up <= Hearths.FLUE; up++) helper.setBlock(MOUTH.relative(side).above(up), block);
    }

    private static void clear(GameTestHelper helper) {
        helper.setBlock(MOUTH, Blocks.AIR);
        for (Direction d : Direction.Plane.HORIZONTAL) breast(helper, d, Blocks.AIR);
    }

    private static void report(GameTestHelper helper, List<String> faults) {
        if (faults.isEmpty()) {
            helper.succeed();
            return;
        }
        ExileCore.LOGGER.error("Hearth faults: {}", faults);
        helper.fail(String.join("; ", faults.subList(0, Math.min(6, faults.size()))));
    }
}
