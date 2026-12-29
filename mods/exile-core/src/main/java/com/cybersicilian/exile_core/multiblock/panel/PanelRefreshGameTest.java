package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.CrewAccess;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PanelRefreshGameTest {
    private PanelRefreshGameTest() {}

    @GameTest(template = "empty")
    public static void progressAndCrewRefreshSeparately(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        var input = new ItemStack(Items.IRON_INGOT, 3);
        var first = MachinePanelCodec.encode(access, panel(input, 0));
        var next = MachinePanelCodec.encode(access, panel(input.copy(), .5f));
        var changed = next.since(first);
        h.assertTrue(Integer.bitCount(changed.mask()) == 1, "progress resent unrelated fields");
        var hand = new CrewAccess.Hand(UUID.randomUUID(), Component.literal("Smith"), 1, true);
        var staffed = next.withCrew(MachinePanelCodec.crew(access, List.of(hand)));
        input.shrink(1);
        var opened = MachinePanelCodec.decode(access, staffed, true);
        h.assertTrue(opened.opens() && opened.crew().equals(List.of(hand)), "private crew lost");
        var cleared = MachinePanelCodec.decode(access, next.since(staffed).applyTo(staffed), false);
        h.assertTrue(!cleared.opens() && cleared.crew().isEmpty(), "stale private crew");
        var shown = MachinePanelCodec.decode(access, changed.applyTo(first), false);
        h.assertTrue(shown.flow().progress() == .5f && shown.flow().in().getFirst().stack().getCount() == 3,
                "progress or snapshot changed");
        var buffer = shown.flow().in().getFirst();
        h.assertTrue(buffer.allows(MachinePanel.Buffer.PUT) && !buffer.allows(MachinePanel.Buffer.TAKE)
                && shown.recipe().selectable(), "lost slot permissions or recipe action");
        h.assertTrue(shown.ports().equals(List.of(new MachinePanel.Port(MachinePanel.Link.ITEM_IN, BlockPos.ZERO.east()))),
                "connection moved during refresh");
        h.succeed();
    }

    private static MachinePanel panel(ItemStack stack, float progress) {
        var name = Component.literal("Mill");
        var in = new MachinePanel.Buffer(stack, .5f, 0, false, name, MachinePanel.Buffer.PUT);
        return new MachinePanel(BlockPos.ZERO, name, MachinePanel.Era.MILL,
                MachinePanel.State.of(MachinePanel.Kind.WORKING, name), List.of(),
                new MachinePanel.Flow(List.of(in), progress, List.of()), new MachinePanel.Recipe(List.of(stack), false, true), List.of(),
                MachinePanel.Upgrades.NONE, List.of(), true, List.of(1, 2), List.of(),
                List.of(new MachinePanel.Port(MachinePanel.Link.ITEM_IN, BlockPos.ZERO.east())), false);
    }
}
