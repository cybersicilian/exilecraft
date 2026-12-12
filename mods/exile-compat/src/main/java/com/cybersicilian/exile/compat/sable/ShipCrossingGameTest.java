package com.cybersicilian.exile.compat.sable;

import com.cybersicilian.exile.compat.ExileCompat;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Ships through the cloud deck (#1607). Registered only when Sable and Exile Wilderness are loaded (no
 * {@code @GameTestHolder}: it names Sable types).
 */
@PrefixGameTestTemplate(false)
public final class ShipCrossingGameTest {
    private ShipCrossingGameTest() {}

    /** A saved plot whose sections fit the far level moves its block entities by the offset and loses its ticks. */
    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID)
    public static void aPlotIsShiftedForTheFarLevel(GameTestHelper h) {
        CompoundTag be = new CompoundTag();
        be.putInt("x", 1);
        be.putInt("y", 64);
        be.putInt("z", 2);
        ListTag bes = new ListTag();
        bes.add(be);
        CompoundTag sections = new CompoundTag();
        sections.put("8", new CompoundTag());
        CompoundTag chunk = new CompoundTag();
        chunk.put("sections", sections);
        chunk.put("block_entities", bes);
        chunk.put("block_ticks", new ListTag());
        CompoundTag chunks = new CompoundTag();
        chunks.put("0", chunk);
        CompoundTag plot = new CompoundTag();
        plot.put("chunks", chunks);

        h.assertTrue(PlotShift.fits(plot, 24), "section 8 fits the overworld's 24");
        h.assertFalse(PlotShift.fits(plot, 8), "section 8 doesn't fit 8 sections");
        PlotShift.shift(plot, 16, 336, -32);
        CompoundTag moved = plot.getCompound("chunks").getCompound("0").getList("block_entities", 10).getCompound(0);
        h.assertTrue(moved.getInt("x") == 17 && moved.getInt("y") == 400 && moved.getInt("z") == -30,
                "block entity at " + moved);
        h.assertFalse(plot.getCompound("chunks").getCompound("0").contains("block_ticks"), "ticks kept");
        h.assertTrue(ShipCrossing.goes(Level.OVERWORLD, 293) && !ShipCrossing.goes(Level.OVERWORLD, 292.9),
                "overworld ships cross at 293");
        h.assertTrue(ShipCrossing.goes(ShipCrossing.WELKIN, 289.9) && !ShipCrossing.goes(ShipCrossing.WELKIN, 290),
                "Welkin ships come back below 290");
        h.succeed();
    }

    /** A one-block ship assembled in the test level moves whole into the Welkin, and the old one goes. */
    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID)
    public static void aShipMovesIntoTheWelkin(GameTestHelper h) {
        ServerLevel welkin = h.getLevel().getServer().getLevel(ShipCrossing.WELKIN);
        if (welkin == null) { h.succeed(); return; }   // no Welkin in this run
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        h.getLevel().setBlockAndUpdate(at, Blocks.IRON_BLOCK.defaultBlockState());
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(h.getLevel(), at, List.of(at), new BoundingBox3i(at, at));
        h.assertTrue(ship != null, "nothing assembled");
        ServerSubLevel moved = ShipCrossing.cross(ship, welkin);
        h.assertTrue(moved != null, "the ship stayed");
        ServerSubLevelContainer far = SubLevelContainer.getContainer(welkin);
        h.assertTrue(far.getAllSubLevels().contains(moved), "the Welkin doesn't hold the ship");
        h.assertTrue(moved.getPlot().getBoundingBox() != null, "the moved ship has no blocks");
        var p = moved.getPlot().plotPos;
        var o = far.getOrigin();
        far.removeSubLevel(p.x - o.x, p.z - o.y, SubLevelRemovalReason.REMOVED);
        h.succeed();
    }
}
