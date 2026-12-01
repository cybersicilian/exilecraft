package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.FishingPerksGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Legend Seeker (#1153): a filled map gets the deep-ocean mark, only for an angler with the node; water signs by depth. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LegendSeekerGameTest {
    private LegendSeekerGameTest() {}

    @GameTest(template = "empty")
    public static void legendSeekerMarksAFilledMap(GameTestHelper h) {
        ServerPlayer plain = FishingPerksGameTest.angler(h, "no_legend_seeker");
        plain.getInventory().add(new ItemStack(Items.FILLED_MAP));
        if (LegendSeeker.mark(plain) != 0) { h.fail("without Legend Seeker no map is marked"); return; }
        ServerPlayer seeker = FishingPerksGameTest.angler(h, "legend_seeker", LegendSeeker.NODE);
        ItemStack map = new ItemStack(Items.FILLED_MAP);
        seeker.getInventory().add(map);
        boolean deepOcean = h.getLevel().dimension() == Level.OVERWORLD && h.getLevel().findClosestBiome3d(
                b -> b.is(BiomeTags.IS_DEEP_OCEAN), seeker.blockPosition(), LegendSeeker.SEARCH_RADIUS, 32, 64) != null;
        int marked = LegendSeeker.mark(seeker);
        if (deepOcean && (marked != 1 || LegendSeeker.lacksMark(seeker.getInventory().getItem(seeker.getInventory().findSlotMatchingItem(map))))) {
            h.fail("Legend Seeker should mark the map with the nearest deep ocean"); return;
        }
        if (LegendSeeker.mark(seeker) != 0) { h.fail("a map is marked once"); return; }
        h.succeed();
    }

    /** The pupfish's sign shows on water whose surface is 20 to 30 high, and on no other. */
    @GameTest(template = "empty")
    public static void aWaterSignKeepsToItsDepth(GameTestHelper h) {
        BlockPos pool = new BlockPos(1, 1, 1);
        h.setBlock(pool, Blocks.WATER);
        BlockPos abs = h.absolutePos(pool);
        LegendSeeker.Sign pupfish = LegendSeeker.SIGNS.get(0);
        LegendSeeker.Sign around = new LegendSeeker.Sign(pupfish.dim(), abs.getY(), abs.getY(), null);
        if (!abs.equals(LegendSeeker.signAt(h.getLevel(), abs.above(), around))) { h.fail("the sign should show on the pool"); return; }
        LegendSeeker.Sign deeper = new LegendSeeker.Sign(pupfish.dim(), abs.getY() - 10, abs.getY() - 1, null);
        if (LegendSeeker.signAt(h.getLevel(), abs.above(), deeper) != null) { h.fail("no sign on water outside the depth"); return; }
        h.succeed();
    }
}
