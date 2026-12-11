package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.pottery.KilnHatchBlock;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The town layer's readout (#2440): a town with two kiln hatches, one with a worker put on it, lists both stations, the
 * worked one with its hand and the other idle, and carries the town's figures (its people) from Commons.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class TownReadoutGameTest {
    private TownReadoutGameTest() {}

    @GameTest(template = "field", timeoutTicks = 40)
    public static void theTownLayerListsStationsWithWhoWorksThem(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        BlockPos worked = new BlockPos(2, 1, 2), idle = new BlockPos(8, 1, 2);
        for (BlockPos p : List.of(worked, idle)) {
            h.setBlock(p, PotteryRegistry.KILN_HATCH.get().defaultBlockState().setValue(KilnHatchBlock.FACING, Direction.NORTH));
        }
        BlockPos center = h.absolutePos(new BlockPos(6, 1, 6));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), center, "Hatchley");
        town.settlement.market.addStock("grain", 24.0);
        TownspersonEntity hand = h.spawn(RoleGameTest.townsperson(), new BlockPos(2, 1, 3));
        hand.setData(CommandRegistries.STATION, h.absolutePos(worked));
        Roles.set(hand, RoleKind.WORKER);
        TownView v = TownReadout.view(h.getLevel(), center, 8, List.of(hand));
        TownView.Station w = v.stations().stream().filter(s -> s.at().equals(h.absolutePos(worked))).findFirst().orElse(null);
        TownView.Station i = v.stations().stream().filter(s -> s.at().equals(h.absolutePos(idle))).findFirst().orElse(null);
        h.assertTrue(w != null && i != null, "both hatches should be listed, got " + v.stations());
        h.assertTrue(w.hand() == hand.getId() && w.state() != TownView.State.IDLE, "the worked hatch should name its hand, got " + w);
        h.assertTrue(i.hand() == -1 && i.state() == TownView.State.IDLE, "the other hatch should be idle, got " + i);
        h.assertTrue(!v.figures().tier().isEmpty(), "the town's figures should come from Commons");
        h.assertTrue(v.figures().safety() >= 0, "town readout should carry safety from Commons");
        h.assertTrue(v.goods().stream().anyMatch(g -> "grain".equals(g.id()) && g.stock() >= 24),
                "town readout should carry goods chain rows from ChainReadout");
        h.succeed();
    }
}
