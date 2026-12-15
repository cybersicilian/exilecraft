package com.cybersicilian.exile_command.role;

import static com.cybersicilian.exile_command.role.RoleGameTest.barrel;
import static com.cybersicilian.exile_command.role.RoleGameTest.count;
import static com.cybersicilian.exile_command.role.RoleGameTest.floor;
import static com.cybersicilian.exile_command.role.RoleGameTest.person;
import static com.cybersicilian.exile_command.role.RoleGameTest.town;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The plan table's far end (docs/plans/command-post-rts.md): what a commander plans, the town's builders raise from
 * the stores, and nothing is set that the stores don't hold. Each test plans a block no other test uses, so a builder
 * from a neighbouring test can't raise its plan or empty its barrel.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class PlanGameTest {
    private PlanGameTest() {
    }

    /** A planned course of three blocks: the builder fetches each from the barrel and sets it, and the plan is struck off. */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void aBuilderRaisesAPlannedWallFromTheStores(GameTestHelper h) {
        floor(h);
        town(h, "Planford");
        List<BlockPos> wall = List.of(new BlockPos(3, 1, 10), new BlockPos(4, 1, 10), new BlockPos(5, 1, 10));
        PlanBook plans = PlanBook.get(h.getLevel());
        int planned = plans.plan(h.getLevel(), wall.stream().map(h::absolutePos).toList(), Blocks.POLISHED_DIORITE.defaultBlockState());
        if (planned != 3) h.fail("three open spots should take the plan, took " + planned);
        BarrelBlockEntity stores = barrel(h, new BlockPos(10, 1, 2), new ItemStack(Items.POLISHED_DIORITE, 3));
        TownspersonEntity builder = person(h, new BlockPos(6, 1, 6), "builder");
        AtomicBoolean building = new AtomicBoolean();
        h.onEachTick(() -> {
            if (Roles.task(builder) == Task.BUILDING) building.set(true);
        });
        h.succeedWhen(() -> {
            for (BlockPos p : wall) {
                if (!h.getBlockState(p).is(Blocks.POLISHED_DIORITE)) {   // says why before the plain check below fails
                    h.fail("Expected Polished Diorite at " + p.toShortString() + ", got " + h.getBlockState(p).getBlock() + ":"
                            + RoleGameTest.doing(h, builder) + " the stores hold " + count(stores, Items.POLISHED_DIORITE) + " of 3");
                }
            }
            for (BlockPos p : wall) h.assertBlockPresent(Blocks.POLISHED_DIORITE, p);
            if (count(stores, Items.POLISHED_DIORITE) != 0) h.fail("every block should have come from the barrel");
            for (BlockPos p : wall) if (plans.at(h.absolutePos(p)).isPresent()) h.fail("a raised block should be struck off the plan");
            if (!building.get()) h.fail("the roster should have shown the builder building");
        });
    }

    /** A plan the stores can't meet waits: the builder waits for materials, the post lacks the block, nothing is set. */
    @GameTest(template = "field", timeoutTicks = 300)
    public static void aPlanTheStoresCannotMeetWaitsAndSetsNothing(GameTestHelper h) {
        floor(h);
        town(h, "Wantley");
        BlockPos spot = new BlockPos(7, 1, 10);
        BlockPos at = h.absolutePos(spot);
        PlanBook plans = PlanBook.get(h.getLevel());
        if (plans.plan(h.getLevel(), List.of(at), Blocks.POLISHED_GRANITE.defaultBlockState()) != 1) h.fail("the open spot should take the plan");
        if (plans.plan(h.getLevel(), List.of(h.absolutePos(new BlockPos(7, 0, 10))), Blocks.POLISHED_GRANITE.defaultBlockState()) != 0) {
            h.fail("a spot the floor fills can't be planned");
        }
        TownspersonEntity builder = person(h, new BlockPos(6, 1, 6), "builder");
        AtomicBoolean waited = new AtomicBoolean();
        h.onEachTick(() -> {
            if (Roles.task(builder) == Task.WAITING_FOR_MATERIALS) waited.set(true);
        });
        h.runAfterDelay(200, () -> {
            try {
                h.assertBlockNotPresent(Blocks.POLISHED_GRANITE, spot);
                if (!waited.get()) h.fail("the builder should be waiting for materials");
                var granite = BuiltInRegistries.ITEM.getKey(Items.POLISHED_GRANITE);
                if (Repairs.missing(h.getLevel(), at, 8).getOrDefault(granite, 0) != 1) h.fail("the post should lack one granite");
                if (Repairs.planned(h.getLevel(), at, 8) < 1) h.fail("the post should count the plan");
                h.succeed();
            } finally {
                plans.unplan(List.of(at));
            }
        });
    }
}
