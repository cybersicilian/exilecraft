package com.cybersicilian.exile_core.boost;

import com.cybersicilian.exile.rules.factory.MachineBoost;
import com.cybersicilian.exile_core.pollution.PollutionTable;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The upgrade slot (#1116) on a stand-in machine: a test adapter makes the vanilla furnace a machine that is rushed by
 * extra ticks, as Create's are, so these run without other mods. Create's stress is {@code CreateBoostGameTest}.
 */
@PrefixGameTestTemplate(false)
public final class MachineBoostGameTest {
    private static final String BATCH = "exile_machine_boost";
    private static final MachineBoosts.Adapter FURNACES = new MachineBoosts.Adapter() {
        @Override public boolean accepts(BlockEntity be) { return be instanceof AbstractFurnaceBlockEntity; }
        @Override public boolean extraTicks() { return true; }
    };

    private MachineBoostGameTest() {}

    /** Three shards seat and a fourth is refused; no echo core beside them; taking out gives the three back. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void theSlotTakesThreeShardsThenRefuses(GameTestHelper h) {
        MachineBoosts.addAdapter(FURNACES);
        try {
            BlockPos pos = new BlockPos(1, 2, 1);
            h.setBlock(pos, Blocks.FURNACE);
            BlockEntity be = h.getBlockEntity(pos);
            ItemStack shards = new ItemStack(MachineBoosts.DRIVE_SHARD.get(), 4);
            for (int i = 0; i < MachineBoost.MAX_SHARDS; i++) if (!MachineBoosts.seat(be, shards)) { h.fail("shard " + (i + 1) + " refused"); return; }
            if (MachineBoosts.seat(be, shards) || shards.getCount() != 1) { h.fail("a fourth shard was taken"); return; }
            if (MachineBoosts.seat(be, new ItemStack(MachineBoosts.ECHO_CORE.get()))) { h.fail("an echo core sat beside shards"); return; }
            if (MachineBoosts.get(be).speed() != 2.5) { h.fail("three shards are not 2.5x"); return; }
            List<ItemStack> back = MachineBoosts.takeOut(be);
            if (back.size() != 1 || back.get(0).getCount() != 3 || !MachineBoosts.get(be).empty()) { h.fail("take-out gave " + back); return; }
            h.succeed();
        } finally {
            MachineBoosts.removeAdapter(FURNACES);
        }
    }

    /** A furnace with three shards smelts at 2.5x: after 400 ticks it has made more than a plain one beside it. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH, timeoutTicks = 500)
    public static void aRushedFurnaceSmeltsFaster(GameTestHelper h) {
        MachineBoosts.addAdapter(FURNACES);
        BlockPos plain = new BlockPos(1, 2, 1), rushed = new BlockPos(3, 2, 1);
        for (BlockPos p : List.of(plain, rushed)) {
            h.setBlock(p, Blocks.FURNACE);
            AbstractFurnaceBlockEntity f = (AbstractFurnaceBlockEntity) h.getBlockEntity(p);
            f.setItem(0, new ItemStack(Items.RAW_IRON, 16));
            f.setItem(1, new ItemStack(Items.COAL, 8));
        }
        MachineBoosts.set(h.getBlockEntity(rushed), new MachineBoost(3, false));
        h.runAfterDelay(400, () -> {
            MachineBoosts.removeAdapter(FURNACES);
            int a = ((AbstractFurnaceBlockEntity) h.getBlockEntity(plain)).getItem(2).getCount();
            int b = ((AbstractFurnaceBlockEntity) h.getBlockEntity(rushed)).getItem(2).getCount();
            if (b < a * 2) h.fail("rushed furnace made " + b + " against " + a);
            else h.succeed();
        });
    }

    /** Pollution follows power: a row is scaled, and the boost adds its own for the extra draw. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void aBoostedMachineSmokesWithItsPower(GameTestHelper h) {
        PollutionTable t = PollutionTable.INSTANCE;
        MachineBoost three = new MachineBoost(3, false), echo = new MachineBoost(0, true);
        PollutionTable.Row furnace = new PollutionTable.Row(2, java.util.Map.of());
        double want = 2 * three.pollution() + t.boostPerMinute() * (three.pollution() - 1);
        if (Math.abs(t.emitted(furnace, three.pollution()) - want) > 1e-9) { h.fail("three shards on a furnace: " + t.emitted(furnace, three.pollution())); return; }
        if (Math.abs(t.emitted(null, echo.pollution()) - 3 * t.boostPerMinute()) > 1e-9) { h.fail("an echo core on a rowless machine"); return; }
        if (t.emitted(furnace, MachineBoost.NONE.pollution()) != 2) { h.fail("no boost changed the row"); return; }
        h.succeed();
    }

    /**
     * The plate comes off with a screwdriver (#2690): anything else takes nothing out; a screwdriver hands back the
     * shards. The Tinkers screwdriver fills the tag; without Exile Tinkers only the refusal is checked.
     */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void aScrewdriverUnscrewsTheSlot(GameTestHelper h) {
        MachineBoosts.addAdapter(FURNACES);
        try {
            BlockPos pos = new BlockPos(1, 2, 1);
            h.setBlock(pos, Blocks.FURNACE);
            BlockEntity be = h.getBlockEntity(pos);
            MachineBoosts.seat(be, new ItemStack(MachineBoosts.DRIVE_SHARD.get(), 2));
            MachineBoosts.seat(be, new ItemStack(MachineBoosts.DRIVE_SHARD.get(), 1));
            List<ItemStack> got = new java.util.ArrayList<>();
            com.cybersicilian.exile_core.work.Worker who = com.cybersicilian.exile_core.work.Worker.mob(
                    h.spawn(net.minecraft.world.entity.EntityType.ARMOR_STAND, new BlockPos(2, 2, 1)), s -> 0,
                    s -> { got.add(s.copy()); return ItemStack.EMPTY; });
            if (MachineBoosts.unscrew(be, ItemStack.EMPTY, who) || MachineBoosts.get(be).empty()) { h.fail("a bare hand opened the slot"); return; }
            var drivers = net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(MachineBoosts.SCREWDRIVERS);
            if (drivers.isEmpty() || drivers.get().size() == 0) { h.succeed(); return; }
            ItemStack driver = new ItemStack(drivers.get().get(0));
            if (!MachineBoosts.unscrew(be, driver, who) || !MachineBoosts.get(be).empty()) { h.fail("the screwdriver left the slot full"); return; }
            if (got.stream().mapToInt(ItemStack::getCount).sum() != 2) { h.fail("unscrewing gave " + got); return; }
            h.succeed();
        } finally {
            MachineBoosts.removeAdapter(FURNACES);
        }
    }
}
