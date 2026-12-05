package com.cybersicilian.exile_ramps;

import com.cybersicilian.exile_ramps.ExileRamps;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Ramps are smooth for anything with a small step height, one placement lays the whole ramp, any two matching stairs
 * make one, and a ramp behaves like its stairs' base block. In the
 * {@code ramp_lanes} template (3 wide, 6 deep) every ramp climbs north onto a block at z = 0, so its pieces run from
 * z = 1 (the top) to z = {@link RampBlock#LENGTH} (the foot).
 */
@GameTestHolder(ExileRamps.MODID)
@PrefixGameTestTemplate(false)
public final class RampGameTest {
    private RampGameTest() {}

    /** Smaller than any whole step, larger than a ramp's riser. */
    private static final double CART_STEP = 0.2;

    @GameTest(template = "ramp_lanes", timeoutTicks = 40)
    public static void lowStepVehiclesClimbRamps(GameTestHelper helper) {
        floorAndStep(helper);
        RampBlock ramp = RampRegistry.RAMP.get();
        for (int piece = RampBlock.LENGTH; piece >= 1; piece--) {
            helper.setBlock(new BlockPos(0, 1, footToTop(piece)), piece(ramp, piece));
        }
        double up = drive(helper, 0), bare = drive(helper, 2);
        // On the block at z = 0 is y = 2 in test coordinates; on the floor is y = 1.
        if (Math.abs(up - 2) > 0.01) {
            helper.fail("A step-" + CART_STEP + " cart should top the ramp; it ended at y " + up);
            return;
        }
        if (bare > 1.01) {
            helper.fail("The bare step should stop a step-" + CART_STEP + " cart; it reached y " + bare);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "ramp_lanes")
    public static void onePlacementLaysTheRampAndOneBreakTakesIt(GameTestHelper helper) {
        floorAndStep(helper);
        RampBlock ramp = RampRegistry.RAMP.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setYRot(180);   // looking north, at the step

        // Blocked: something in the way of the third piece, so nothing is placed.
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.STONE);
        place(helper, player, Blocks.OAK_STAIRS, 2);
        if (helper.getBlockState(new BlockPos(2, 1, 1)).is(ramp)) {
            helper.fail("A ramp was placed with a block where its third piece goes");
            return;
        }

        place(helper, player, Blocks.OAK_STAIRS, 0);
        for (int piece = 1; piece <= RampBlock.LENGTH; piece++) {
            BlockPos at = new BlockPos(0, 1, footToTop(piece));
            BlockState got = helper.getBlockState(at);
            if (!got.is(ramp) || got.getValue(RampBlock.PIECE) != piece || got.getValue(RampBlock.FACING) != Direction.NORTH
                    || RampBlockEntity.materialAt(helper.getLevel(), helper.absolutePos(at)) != Blocks.OAK_STAIRS) {
                helper.fail("Piece " + piece + " should be a north-facing oak ramp piece, got " + got);
                return;
            }
        }

        // Break a middle piece as a survival player: the ramp goes, and drops one oak ramp.
        breakAs(helper, player, new BlockPos(0, 1, footToTop(2)));
        for (int z = 1; z <= RampBlock.LENGTH; z++) {
            if (helper.getBlockState(new BlockPos(0, 1, z)).is(ramp)) {
                helper.fail("Breaking piece 2 left a piece at z = " + z);
                return;
            }
        }
        if (dropped(helper, Blocks.OAK_STAIRS) != 1) {
            helper.fail("Breaking the ramp should drop one oak ramp, dropped " + dropped(helper, Blocks.OAK_STAIRS));
            return;
        }

        // A creative player breaking the foot gets nothing.
        clearDrops(helper);
        place(helper, player, Blocks.OAK_STAIRS, 1);
        breakAs(helper, helper.makeMockPlayer(GameType.CREATIVE), new BlockPos(1, 1, footToTop(1)));
        if (helper.getBlockState(new BlockPos(1, 1, 1)).is(ramp) || dropped(helper, Blocks.OAK_STAIRS) != 0) {
            helper.fail("A creative break should take the whole ramp and drop nothing, dropped " + dropped(helper, Blocks.OAK_STAIRS));
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "ramp_lanes")
    public static void rampsBehaveLikeTheirStairsBase(GameTestHelper helper) {
        floorAndStep(helper);
        if (!RampMaterial.base(Blocks.STONE_BRICK_STAIRS).is(Blocks.STONE_BRICKS) || !RampMaterial.base(Blocks.OAK_STAIRS).is(Blocks.OAK_PLANKS)) {
            helper.fail("Stairs bases: " + RampMaterial.base(Blocks.STONE_BRICK_STAIRS) + ", " + RampMaterial.base(Blocks.OAK_STAIRS));
            return;
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setYRot(180);
        place(helper, player, Blocks.STONE_BRICK_STAIRS, 0);
        BlockPos top = helper.absolutePos(new BlockPos(0, 1, 1));
        BlockState state = helper.getLevel().getBlockState(top);
        if (state.getSoundType(helper.getLevel(), top, null) != SoundType.STONE) {
            helper.fail("A stone brick ramp should sound like stone, got " + state.getSoundType(helper.getLevel(), top, null));
            return;
        }
        // Stone bricks need a pickaxe: by hand the ramp breaks but drops nothing.
        breakAs(helper, player, new BlockPos(0, 1, footToTop(2)));
        if (dropped(helper, Blocks.STONE_BRICK_STAIRS) != 0) {
            helper.fail("A stone brick ramp broken by hand should drop nothing, dropped " + dropped(helper, Blocks.STONE_BRICK_STAIRS));
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void twoMatchingStairsMakeARamp(GameTestHelper helper) {
        RampRecipe recipe = new RampRecipe(CraftingBookCategory.BUILDING);
        ItemStack oak = new ItemStack(Blocks.OAK_STAIRS);
        ItemStack out = recipe.assemble(input(oak, oak), helper.getLevel().registryAccess());
        if (!out.is(RampRegistry.RAMP_ITEM.get()) || RampItem.materialOf(out) != Blocks.OAK_STAIRS) {
            helper.fail("Two oak stairs should make an oak ramp, made " + out);
            return;
        }
        ItemStack cobble = new ItemStack(Blocks.COBBLESTONE);
        ItemStack stone = new ItemStack(Blocks.STONE_STAIRS);
        if (recipe.matches(input(oak), helper.getLevel()) || recipe.matches(input(oak, oak, oak), helper.getLevel())
                || recipe.matches(input(oak, stone), helper.getLevel()) || recipe.matches(input(cobble, cobble), helper.getLevel())) {
            helper.fail("Only exactly two matching stairs should make a ramp");
            return;
        }
        helper.succeed();
    }

    /**
     * The viewer displays (the recipe pages, #398): one per stairs item, unique ids, each two of its stairs making exactly
     * the ramp shown; and the recipe lists two stairs ingredients for crafters that fill grids from storage.
     */
    @GameTest(template = "empty")
    public static void viewerDisplaysCoverEveryStairs(GameTestHelper helper) {
        RampRecipe recipe = new RampRecipe(CraftingBookCategory.BUILDING);
        List<RampDisplays.Display> all = RampDisplays.all();
        int stairs = 0;
        for (var ignored : RampMaterial.allStairs()) stairs++;
        if (all.size() != stairs || stairs == 0) {
            helper.fail(all.size() + " displays for " + stairs + " stairs items");
            return;
        }
        if (all.stream().map(RampDisplays.Display::id).distinct().count() != all.size()) {
            helper.fail("Two ramp displays share an id");
            return;
        }
        for (RampDisplays.Display d : all) {
            ItemStack in = new ItemStack(d.stairs());
            ItemStack made = recipe.assemble(input(in, in), helper.getLevel().registryAccess());
            if (!ItemStack.isSameItemSameComponents(made, d.ramp())) {
                helper.fail("The display for " + d.stairs() + " shows " + d.ramp() + " but two of it make " + made);
                return;
            }
        }
        for (Block spot : List.of(Blocks.OAK_STAIRS, Blocks.STONE_BRICK_STAIRS)) {
            if (all.stream().noneMatch(d -> d.stairs() == spot.asItem() && RampItem.materialOf(d.ramp()) == spot)) {
                helper.fail("No ramp display for " + spot);
                return;
            }
        }
        if (recipe.getIngredients().size() != RampRecipe.STAIRS
                || !recipe.getIngredients().stream().allMatch(i -> i.test(new ItemStack(Blocks.STONE_BRICK_STAIRS)) && !i.test(new ItemStack(Blocks.STONE)))) {
            helper.fail("The recipe should list " + RampRecipe.STAIRS + " stairs ingredients, lists " + recipe.getIngredients());
            return;
        }
        helper.succeed();
    }

    private static CraftingInput input(ItemStack... stacks) {
        List<ItemStack> items = new ArrayList<>(List.of(stacks));
        while (items.size() < 4) items.add(ItemStack.EMPTY);
        return CraftingInput.of(2, 2, items);
    }

    /** Breaks a block as {@code player} would by hand: drops only if survival and the block can be harvested. */
    static void breakAs(GameTestHelper helper, Player player, BlockPos relative) {
        BlockPos at = helper.absolutePos(relative);
        ServerLevel level = helper.getLevel();
        BlockState state = level.getBlockState(at);
        BlockEntity be = level.getBlockEntity(at);
        boolean harvest = state.canHarvestBlock(level, at, player);
        state.getBlock().playerWillDestroy(level, at, state, player);
        if (level.removeBlock(at, false) && !player.isCreative() && harvest) {
            state.getBlock().playerDestroy(level, player, at, state, be, player.getMainHandItem());
        }
    }

    static int dropped(GameTestHelper helper, Block stairs) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).stream()
                .filter(e -> e.isAlive() && e.getItem().is(RampRegistry.RAMP_ITEM.get()) && RampItem.materialOf(e.getItem()) == stairs)
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    static void clearDrops(GameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).forEach(ItemEntity::discard);
    }

    /** A stone floor at y = 0 and a stone step at y = 1, z = 0, across all three lanes. */
    private static void floorAndStep(GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 6; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 1, 0), Blocks.STONE);
        }
    }

    /** Where piece {@code piece} of a north-climbing ramp onto z = 0 sits. */
    private static int footToTop(int piece) {
        return RampBlock.LENGTH + 1 - piece;
    }

    private static BlockState piece(RampBlock ramp, int piece) {
        return ramp.defaultBlockState().setValue(RampBlock.FACING, Direction.NORTH).setValue(RampBlock.PIECE, piece);
    }

    /** Uses a ramp of {@code stairs} on the floor just in front of the step in lane {@code x}, as {@code player}. */
    private static void place(GameTestHelper helper, Player player, Block stairs, int x) {
        place(helper, player, stairs, new BlockPos(x, 1, 1));
    }

    /** Uses a ramp of {@code stairs} on the floor so that its top cell is {@code top}, as {@code player}. */
    static void place(GameTestHelper helper, Player player, Block stairs, BlockPos top) {
        BlockPos floor = helper.absolutePos(top.below());
        ItemStack stack = RampItem.of(stairs);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    /** Drives a low-step pig north from z = 5.5 for five blocks and returns where its feet end up. */
    private static double drive(GameTestHelper helper, int lane) {
        return drive(helper, new Vec3(lane + 0.5, 1, 5.5), new Vec3(0, 0, -0.1), 50);
    }

    /** Drives a low-step baby pig from {@code from} by {@code step} a tick and returns the height its feet end at. */
    static double drive(GameTestHelper helper, Vec3 from, Vec3 step, int ticks) {
        Pig pig = helper.spawn(EntityType.PIG, from);
        pig.setNoAi(true);
        pig.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(CART_STEP);
        pig.setBaby(true);   // narrower than one lane, so the lanes don't touch
        for (int i = 0; i < ticks; i++) pig.move(MoverType.SELF, step.add(0, -0.2, 0));
        double y = pig.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        pig.discard();
        return y;
    }
}
