package com.cybersicilian.exile_core.compat.belt;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Belt bodies (#2392) on a real Create belt five long: it starts kelp, and a stack offered to it is taken one item at a
 * time; fitted steel mesh on every segment, it takes the whole stack and saves its body; fitted sealed, its segment
 * is a wall to the room scanner where a kelp belt's open shape is not. The speed cap is the rule's
 * ({@code BeltBodyTest}); the wrench-and-lacing use is play-checked. Registered by {@code CreateCompat}.
 */
@PrefixGameTestTemplate(false)
public final class BeltBodyGameTest {
    private BeltBodyGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "belt_bodies", timeoutTicks = 60)
    public static void bodiesFitInPlaceAndHoldTheirCargoRules(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos start = h.absolutePos(new BlockPos(1, 1, 2)), end = start.east(4);
        try {
            BeltConnectorItem.createBelts(level, start, end);
            // createBelts only lays the blocks; the controller, length and index come from the belt's first tick
            // (BeltBlock.initBelt), and until then a segment has no item handler (#2922). Join it now.
            BeltBlock.initBelt(level, start);
            BeltBlockEntity seg = BeltHelper.getSegmentBE(level, start.east(2));
            if (seg == null) throw new AssertionError("no belt was made");
            h.assertTrue(BeltBodies.of(seg) == BeltBody.KELP, "a new belt is kelp");

            IItemHandler slot = level.getCapability(Capabilities.ItemHandler.BLOCK, start.east(2), Direction.UP);
            h.assertTrue(slot != null, "the belt takes items");
            ItemStack left = slot.insertItem(0, new ItemStack(Items.COBBLESTONE, 16), true);
            h.assertTrue(left.getCount() == 15, "kelp takes one item of a stack (left " + left.getCount() + ")");

            h.assertTrue(BeltBodies.fit(seg, BeltBody.STEEL_MESH) == 5, "steel mesh is fitted to all five segments");
            h.assertTrue(BeltBodies.of(BeltHelper.getSegmentBE(level, end)) == BeltBody.STEEL_MESH, "the far end is steel mesh too");
            h.assertTrue(slot.insertItem(0, new ItemStack(Items.COBBLESTONE, 16), true).isEmpty(), "steel mesh takes the whole stack");
            CompoundTag saved = seg.saveWithoutMetadata(level.registryAccess());
            h.assertTrue("steel_mesh".equals(saved.getString("ExileBeltBody")), "the body is saved with the belt");

            BlockPos mid = start.east(2);
            boolean fullShape = level.getBlockState(mid).isCollisionShapeFullBlock(level, mid);
            BeltBodies.fit(seg, BeltBody.KELP);
            if (!fullShape) h.assertTrue(new LevelBlockGrid(level).kind(mid.getX(), mid.getY(), mid.getZ()) != BlockGrid.Kind.WALL, "a kelp belt is an opening");
            BeltBodies.fit(seg, BeltBody.SEALED);
            h.assertTrue(new LevelBlockGrid(level).kind(mid.getX(), mid.getY(), mid.getZ()) == BlockGrid.Kind.WALL, "a sealed belt is a wall to the room scanner");
            h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(start, end)) level.removeBlock(p, false);
        }
    }
}
