package com.cybersicilian.exile_command.role;

import static com.cybersicilian.exile_command.role.RoleGameTest.barrel;
import static com.cybersicilian.exile_command.role.RoleGameTest.count;
import static com.cybersicilian.exile_command.role.RoleGameTest.floor;
import static com.cybersicilian.exile_command.role.RoleGameTest.person;
import static com.cybersicilian.exile_command.role.RoleGameTest.town;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.post.Planning;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Plan pieces with states (docs/plans/command-post-rts.md, phase 1, #1921): a door raised whole from one item, stairs
 * that keep the way they were turned, a fence that joins its neighbours, and a turret from the
 * {@code #exile_command:plannable_pieces} tag set with its block entity. Each test plans a block no other test uses.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class PiecesGameTest {
    private PiecesGameTest() {
    }

    /** A planned birch door: one door from the barrel, both halves set, both struck off the plan. */
    @GameTest(template = "field", timeoutTicks = 600, batch = "pieces_door")   // alone: a builder mends a neighbour's damage first
    public static void aPlannedDoorIsRaisedAsBothHalvesFromOneItem(GameTestHelper h) {
        floor(h);
        town(h, "Doorham");
        BlockPos spot = new BlockPos(4, 1, 10);
        Optional<BlockState> door = Planning.block(BuiltInRegistries.ITEM.getKey(Items.BIRCH_DOOR));
        if (door.isEmpty()) h.fail("a door should be plannable");
        PlanBook plans = PlanBook.get(h.getLevel());
        if (plans.plan(h.getLevel(), List.of(h.absolutePos(spot)), door.get()) != 1) h.fail("the open spot should take the door");
        if (plans.at(h.absolutePos(spot.above())).isEmpty()) h.fail("the door's top should be planned with it");
        BarrelBlockEntity stores = barrel(h, new BlockPos(10, 1, 2), new ItemStack(Items.BIRCH_DOOR, 2));
        com.cybersicilian.exile_commons.world.TownspersonEntity builder = person(h, new BlockPos(6, 1, 6), "builder");
        h.succeedWhen(() -> {
            if (!h.getBlockState(spot).is(Blocks.BIRCH_DOOR)) {   // says why before the plain check below fails
                h.fail("Expected Birch Door at " + spot.toShortString() + ", got " + h.getBlockState(spot).getBlock() + ":"
                        + RoleGameTest.doing(h, builder) + " the plan book "
                        + (plans.at(h.absolutePos(spot)).isPresent() ? "still plans" : "no longer plans") + " its lower half and "
                        + (plans.at(h.absolutePos(spot.above())).isPresent() ? "still plans" : "no longer plans") + " its top, the stores hold "
                        + count(stores, Items.BIRCH_DOOR) + " of 2 doors");
            }
            half(h, spot, Blocks.BIRCH_DOOR, DoubleBlockHalf.LOWER);
            half(h, spot.above(), Blocks.BIRCH_DOOR, DoubleBlockHalf.UPPER);
            if (count(stores, Items.BIRCH_DOOR) != 1) h.fail("one door item should raise both halves");
            if (plans.at(h.absolutePos(spot.above())).isPresent()) h.fail("the door's top should be struck off the plan");
        });
    }

    /** Stairs planned a quarter turn on face east when raised, not the default north. */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void plannedStairsKeepTheirFacing(GameTestHelper h) {
        floor(h);
        town(h, "Stairbridge");
        BlockPos spot = new BlockPos(5, 1, 10);
        Optional<BlockState> stairs = Planning.block(BuiltInRegistries.ITEM.getKey(Items.JUNGLE_STAIRS), 1);
        if (stairs.isEmpty()) h.fail("stairs should be plannable");
        if (stairs.get().getValue(BlockStateProperties.HORIZONTAL_FACING) != Direction.EAST) h.fail("a quarter turn should face east");
        PlanBook.get(h.getLevel()).plan(h.getLevel(), List.of(h.absolutePos(spot)), stairs.get());
        barrel(h, new BlockPos(10, 1, 2), new ItemStack(Items.JUNGLE_STAIRS, 1));
        person(h, new BlockPos(6, 1, 6), "builder");
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.JUNGLE_STAIRS, spot);
            if (h.getBlockState(spot).getValue(BlockStateProperties.HORIZONTAL_FACING) != Direction.EAST) h.fail("the raised stairs should face east");
        });
    }

    /** A fence planned between two stone blocks joins both when raised. */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void aPlannedFenceJoinsItsNeighbours(GameTestHelper h) {
        floor(h);
        town(h, "Fenwick");
        BlockPos spot = new BlockPos(4, 1, 10);
        h.setBlock(spot.west(), Blocks.STONE);
        h.setBlock(spot.east(), Blocks.STONE);
        PlanBook.get(h.getLevel()).plan(h.getLevel(), List.of(h.absolutePos(spot)), Blocks.DARK_OAK_FENCE.defaultBlockState());
        barrel(h, new BlockPos(10, 1, 2), new ItemStack(Items.DARK_OAK_FENCE, 1));
        person(h, new BlockPos(6, 1, 6), "builder");
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.DARK_OAK_FENCE, spot);
            BlockState s = h.getBlockState(spot);
            if (!s.getValue(BlockStateProperties.EAST) || !s.getValue(BlockStateProperties.WEST)) h.fail("the fence should join the stone either side");
        });
    }

    /** A turret the plannable-pieces tag names is planned and raised with its block entity (passes untested without Core). */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void aTaggedTurretIsRaisedWithItsBlockEntity(GameTestHelper h) {
        Block turret = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("exile_core", "musket_turret"));
        if (turret == Blocks.AIR) {
            h.succeed(); // Exile Core isn't loaded: nothing to plan
            return;
        }
        floor(h);
        town(h, "Gunwharf");
        BlockPos spot = new BlockPos(5, 1, 10);
        BlockState state = turret.defaultBlockState();
        if (!PlanBook.plannable(state)) h.fail("a turret in #exile_command:plannable_pieces should be plannable");
        PlanBook.get(h.getLevel()).plan(h.getLevel(), List.of(h.absolutePos(spot)), state);
        BarrelBlockEntity stores = barrel(h, new BlockPos(10, 1, 2), new ItemStack(turret.asItem(), 1));
        com.cybersicilian.exile_commons.world.TownspersonEntity builder = person(h, new BlockPos(6, 1, 6), "builder");
        h.succeedWhen(() -> {
            if (!h.getBlockState(spot).is(turret)) {   // says why before the plain check below fails
                h.fail("Expected Musket Turret at " + spot.toShortString() + ", got " + h.getBlockState(spot).getBlock() + ":"
                        + RoleGameTest.doing(h, builder) + " the stores hold " + count(stores, turret.asItem()) + " of 1");
            }
            h.assertBlockPresent(turret, spot);
            if (h.getBlockEntity(spot) == null) h.fail("the raised turret should have its block entity");
            if (count(stores, turret.asItem()) != 0) h.fail("the turret should have come from the barrel");
        });
    }

    private static void half(GameTestHelper h, BlockPos at, Block block, DoubleBlockHalf half) {
        h.assertBlockPresent(block, at);
        if (h.getBlockState(at).getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != half) h.fail("the door's " + half + " half should stand at " + at);
    }
}
