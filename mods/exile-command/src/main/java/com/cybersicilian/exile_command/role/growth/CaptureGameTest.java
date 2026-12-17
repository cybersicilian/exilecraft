package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #3188: a room built by hand on the town's ground is captured as a town template, stamped elsewhere, and the builders
 * raise a copy from the barrels with the same blocks.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CaptureGameTest {
    private static final int BUILDERS = 4;

    private CaptureGameTest() {
    }

    @GameTest(template = "field", timeoutTicks = 9000, batch = "stamp_capture")
    public static void aCapturedRoomIsStampedAndRaisedAlike(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // The copy stands past the field template, whose chunks alone the runner keeps ticking: all the test's ground ticks.
        com.cybersicilian.exile_core.gametest.Arena.forceLoad(h, new BlockPos(0, -2, -2), new BlockPos(32, 12, 10));
        RaiseGameTest.ownGround(h, new BlockPos(0, -2, -2), new BlockPos(32, 12, 10));
        RaiseGameTest.fence(h, new BlockPos(0, -2, -2), new BlockPos(32, 12, 10));
        for (int x = 0; x <= 32; x++) {
            for (int z = -2; z <= 10; z++) {
                for (int y = -2; y <= 12; y++) h.setBlock(x, y, z, y <= 0 ? Blocks.STONE : y == 1 ? Blocks.DIRT : Blocks.AIR);
            }
        }
        // The room: a plank floor in the dirt layer, cobblestone walls three high with a doorway, a plank roof.
        for (int x = 10; x <= 14; x++) {
            for (int z = 1; z <= 5; z++) {
                h.setBlock(x, 1, z, Blocks.OAK_PLANKS);
                h.setBlock(x, 5, z, Blocks.OAK_PLANKS);
                boolean wall = x == 10 || x == 14 || z == 1 || z == 5;
                for (int y = 2; y <= 4; y++) if (wall && !(x == 12 && z == 1 && y <= 3)) h.setBlock(x, y, z, Blocks.COBBLESTONE);
            }
        }
        BlockPos hall = h.absolutePos(new BlockPos(4, 2, 6));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Copyton");
        TownBuilds.Town builds = TownBuilds.get(level).town(town.settlement.id);
        builds.growth.noProjectsUntil = Long.MAX_VALUE;
        Optional<CommonsTowns.View> view = Stamps.townAt(level, hall);
        if (view.isEmpty()) { h.fail("the founded town should stand round its hall"); return; }
        Optional<Blueprint> bp = TownTemplates.get(level).capture(level, view.get(),
                h.absolutePos(new BlockPos(10, 2, 1)), h.absolutePos(new BlockPos(14, 2, 5)), 0);
        if (bp.isEmpty()) { h.fail("the room should be captured"); return; }
        Optional<Stamps.Template> tpl = Stamps.template(level, view.get(), bp.get().id());
        if (tpl.isEmpty()) { h.fail("the town's tray should offer its capture"); return; }
        Optional<StageSteps.Steps> steps = Fittings.steps(level, tpl.get().blueprint(), tpl.get().variant(), tpl.get().first());
        if (steps.isEmpty()) { h.fail("the capture should have a structure"); return; }
        BlockPos at = h.absolutePos(new BlockPos(24, 2, 3));
        Optional<TownBuilds.Site> site = Stamps.stamp(level, view.get(), tpl.get(), at.getX(), at.getZ(), 0);
        if (site.isEmpty()) { h.fail("the copy should stand on flat town ground at " + at); return; }
        List<ItemStack> stock = new ArrayList<>();
        steps.get().cost().forEach((item, n) -> RaiseGameTest.stacks(stock, item, n + 1));
        RaiseGameTest.stacks(stock, Items.DIRT, 32);
        RaiseGameTest.barrels(h, stock);
        List<net.minecraft.world.entity.PathfinderMob> builders = new ArrayList<>();
        for (int i = 0; i < BUILDERS; i++) builders.add(RaiseGameTest.builder(h, new BlockPos(8, 2, 7 + i)));
        int planks = count(level, h.absolutePos(new BlockPos(10, 1, 1)), Blocks.OAK_PLANKS);
        int cobble = count(level, h.absolutePos(new BlockPos(10, 1, 1)), Blocks.COBBLESTONE);
        h.succeedWhen(() -> {
            TownBuilds.Site s = site.get();
            if (builds.works.containsKey(s.id) || !s.complete) h.fail("the copy is still going up" + RaiseGameTest.progress(h, builds, s, builders));
            BlockPos o = s.origin.below();   // the floor sits in the topsoil (ground -1)
            if (count(level, o, Blocks.OAK_PLANKS) != planks || count(level, o, Blocks.COBBLESTONE) != cobble) {
                h.fail("the copy should hold the room's " + planks + " planks and " + cobble + " cobblestone");
            }
        });
    }

    /** How many {@code block} stand in the 5x6x5 box from {@code min} (a room's size, with a layer's slack above). */
    private static int count(ServerLevel level, BlockPos min, Block block) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(min, min.offset(4, 5, 4))) if (level.getBlockState(p).is(block)) n++;
        return n;
    }
}
