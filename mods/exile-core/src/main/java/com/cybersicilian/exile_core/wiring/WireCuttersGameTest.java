package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The wire cutters' verb (#2690): a strand cut out of a tile comes back as its wire, the other strands stay, the
 * cutters wear by one, and the last strand takes the tile with it. Shears stand in for the Tinkers cutters, since
 * {@link WireCutters#cut} is what the cutters' click runs once the tag has matched.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WireCuttersGameTest {
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private WireCuttersGameTest() {}

    @GameTest(template = "empty")
    public static void cuttersTakeOneStrandBackWhole(GameTestHelper h) {
        h.setBlock(AT, Wiring.BUNDLE.get());
        WireBundleBlockEntity be = (WireBundleBlockEntity) h.getBlockEntity(AT);
        be.add(WireColour.RED);
        be.add(WireColour.BLUE);
        ArmorStand body = h.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 2, 1));
        List<ItemStack> got = new ArrayList<>();
        Worker who = Worker.mob(body, skill -> 0, s -> { got.add(s.copy()); return ItemStack.EMPTY; });
        ItemStack cutters = new ItemStack(Items.SHEARS);
        BlockPos abs = h.absolutePos(AT);

        WireCutters.cut(h.getLevel(), abs, be, WireColour.RED, who, cutters);
        h.assertFalse(be.has(WireColour.RED), "the red strand is cut out");
        h.assertTrue(be.has(WireColour.BLUE), "the blue strand stays");
        h.assertTrue(got.size() == 1 && got.get(0).is(Wiring.wire(WireColour.RED)), "the red wire comes back whole: " + got);
        h.assertTrue(cutters.getDamageValue() == 1, "the cutters wear by one");
        h.assertBlockPresent(Wiring.BUNDLE.get(), AT);

        WireCutters.cut(h.getLevel(), abs, be, WireColour.BLUE, who, cutters);
        h.assertBlockNotPresent(Wiring.BUNDLE.get(), AT);
        h.assertTrue(got.size() == 2 && got.get(1).is(Wiring.wire(WireColour.BLUE)), "the last strand comes back too");
        // The same cutter must return signal wire and leave the other signal strand intact.
        h.setBlock(AT, Wiring.SIGNAL_BUNDLE.get());
        WireBundleBlockEntity signal = (WireBundleBlockEntity) h.getBlockEntity(AT);
        h.assertTrue(signal.isSignal(), "the installed bundle carries signals");
        h.assertTrue(signal.add(WireColour.RED), "the red signal strand is installed");
        h.assertTrue(signal.add(WireColour.BLUE), "the blue signal strand is installed");
        h.assertTrue(signal.has(WireColour.RED) && signal.has(WireColour.BLUE), "both signal strands are present before cutting");
        int beforeSignalCut = got.size();
        int beforeSignalWear = cutters.getDamageValue();

        WireCutters.cut(h.getLevel(), abs, signal, WireColour.RED, who, cutters);
        h.assertFalse(signal.has(WireColour.RED), "the red signal strand is cut out");
        h.assertTrue(signal.has(WireColour.BLUE), "the blue signal strand stays");
        h.assertBlockPresent(Wiring.SIGNAL_BUNDLE.get(), AT);
        h.assertTrue(got.size() == beforeSignalCut + 1
                && got.get(beforeSignalCut).is(Wiring.wire(WireColour.RED, true))
                && got.get(beforeSignalCut).getCount() == 1, "one red signal wire comes back whole: " + got);
        h.assertTrue(cutters.getDamageValue() == beforeSignalWear + 1, "cutting signal wire wears the cutters once");

        h.succeed();
    }
}
