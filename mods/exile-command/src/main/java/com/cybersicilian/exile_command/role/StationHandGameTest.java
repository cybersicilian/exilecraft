package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.pottery.KilnHatchBlock;
import com.cybersicilian.exile_core.pottery.KilnHatchBlockEntity;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Worker role (docs/station-work.md, #689): a townsperson given a kiln hatch fires it from its in crate into its
 * out crate, and released it goes back to the role its job gives it.
 *
 * <p>The kiln is a brick box round a 3x3x3 chamber; the hatch sits in its north face beside the west edge, so the in
 * crate stands in front of it and the out crate in the edge cell beside it (a box's edges aren't wall).
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class StationHandGameTest {
    private static final BlockPos HATCH = new BlockPos(1, 2, 4);
    private static final BlockPos IN = HATCH.north(), OUT = HATCH.west();
    /** Most burn ticks the test runs the kiln through at once (a firing is thousands of ticks). */
    private static final int BURN_CAP = 40000;

    private StationHandGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    private static void kiln(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        for (int x = 0; x <= 4; x++)
            for (int y = 0; y <= 4; y++)
                for (int z = 4; z <= 8; z++) {
                    boolean inside = x >= 1 && x <= 3 && y >= 1 && y <= 3 && z >= 5 && z <= 7;
                    h.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : Blocks.BRICKS);
                }
        h.setBlock(HATCH, PotteryRegistry.KILN_HATCH.get().defaultBlockState().setValue(KilnHatchBlock.FACING, Direction.NORTH));
    }

    private static WorkCrateBlockEntity crate(GameTestHelper h, BlockPos at, WorkMark mark, ItemStack... stock) {
        h.setBlock(at, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, mark));
        WorkCrateBlockEntity crate = (WorkCrateBlockEntity) h.getBlockEntity(at);
        for (int i = 0; i < stock.length; i++) crate.worker().setStackInSlot(i, stock[i]);
        return crate;
    }

    private static int count(WorkCrateBlockEntity crate, Item item) {
        int n = 0;
        for (int i = 0; i < crate.getContainerSize(); i++) if (crate.getItem(i).is(item)) n += crate.getItem(i).getCount();
        return n;
    }

    @GameTest(template = "field", timeoutTicks = 1600)
    public static void aWorkerFiresAKilnFromItsInCrateIntoItsOutCrate(GameTestHelper h) {
        kiln(h);
        WorkCrateBlockEntity in = crate(h, IN, WorkMark.IN, new ItemStack(Items.SAND, 32), new ItemStack(Items.CHARCOAL, 64),
                new ItemStack(Items.WHEAT, 8), new ItemStack(Items.FLINT_AND_STEEL));
        WorkCrateBlockEntity out = crate(h, OUT, WorkMark.OUT);
        TownspersonEntity worker = h.spawn(townsperson(), new BlockPos(4, 1, 1));
        worker.setOutfit("builder");
        Roles.assign(worker, h.absolutePos(HATCH));
        if (Roles.role(worker) != RoleKind.WORKER || Roles.station(worker).isEmpty()) {
            h.fail("Assigning should make a worker with a station, got " + Roles.role(worker));
            return;
        }
        KilnHatchBlockEntity hatch = (KilnHatchBlockEntity) h.getBlockEntity(HATCH);
        boolean[] lit = {false};
        h.succeedWhen(() -> {
            if (hatch.lit()) {
                lit[0] = true;
                // The worker lit it; burn the firing down now rather than wait most of a day.
                if (h.getLevel().getGameTime() % 100 != 0) {
                    BlockPos at = h.absolutePos(HATCH);
                    for (int i = 0; i < BURN_CAP && hatch.lit(); i++) {
                        KilnHatchBlockEntity.serverTick(h.getLevel(), at, h.getLevel().getBlockState(at), hatch);
                    }
                }
            }
            h.assertTrue(lit[0], "the worker should load and light the kiln (task " + Roles.task(worker) + ", sand left "
                    + count(in, Items.SAND) + ")");
            h.assertTrue(count(out, Items.GLASS) == 32, "the out crate should hold the 32 glass, has " + count(out, Items.GLASS)
                    + " (task " + Roles.task(worker) + ")");
            h.assertTrue(count(in, Items.SAND) == 0 && count(in, Items.FLINT_AND_STEEL) == 1,
                    "the sand should all be in the kiln and the flint and steel back in the in crate");
        });
    }

    @GameTest(template = "field")
    public static void aReleasedWorkerGoesBackToItsJobsRole(GameTestHelper h) {
        kiln(h);
        TownspersonEntity worker = h.spawn(townsperson(), new BlockPos(4, 1, 1));
        worker.setOutfit("builder");
        Roles.assign(worker, h.absolutePos(HATCH));
        Roles.unassign(worker);
        if (Roles.role(worker) != RoleKind.MENDER || Roles.station(worker).isPresent()) {
            h.fail("A released builder should be a mender again with no station, got " + Roles.role(worker));
            return;
        }
        Roles.set(worker, RoleKind.GUARD);
        Roles.unassign(worker);
        if (Roles.role(worker) != RoleKind.GUARD) {
            h.fail("Releasing someone who isn't a worker should leave their role alone");
            return;
        }
        h.succeed();
    }
}
