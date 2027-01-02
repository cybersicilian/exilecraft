package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Blocked and recovered conventional bore ticks with a declared fixture balance. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted10GameTest {
    private Fitted10GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fitted10_bore", timeoutTicks = 100)
    public static void fullKeptSpoilSurvivesAndRecovers(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(DeepBore.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing bore construction stock");
        var b = pattern.bounds(0);
        BlockPos port = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        var relative = new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ());
        Arena.whenLoaded(h, relative.offset(b.minX()-1, b.minY()-1, b.minZ()-1),
                relative.offset(b.maxX()+1, b.maxY()+1, b.maxZ()+1), () -> {
        try {
        TestMultiblocks.build(level, pattern, port);
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS).orElseThrow()
                .stream().findFirst().map(it -> new ItemStack(it.value())).orElseThrow();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "fitted10_bore"));
        h.assertTrue(FormService.strike(level, port.east(), player, hammer) == FormService.Outcome.FORMED, "formation");
        if (!(level.getBlockEntity(port) instanceof FormedMasterBlockEntity bore)) throw new AssertionError("missing bore");
        IItemHandler spoil = DeepBore.items(bore, level);
        if (spoil == null) throw new AssertionError("missing kept spoil");
        var storePos = DeepBore.cell(bore, DeepBore.SPOIL).orElseThrow();
        var store = level.getBlockEntity(storePos);
        if (store == null) throw new AssertionError("missing kept block entity");
        for (int i = 0; i < spoil.getSlots(); i++)
            h.assertTrue(spoil.insertItem(i, new ItemStack(Items.DIRT, Math.min(64, spoil.getSlotLimit(i))), false).isEmpty(), "fill spoil");
        int full = count(spoil);
        h.assertTrue(full > 0 && !spoil.insertItem(0, new ItemStack(Items.DIRT), true).isEmpty(), "spoil not full");
        var serialized = store.saveWithoutMetadata(level.registryAccess());
        h.assertTrue(BeamCharge.fill(bore, DeepBore.CUT_FE, DeepBore.CHARGE_FE) == DeepBore.CUT_FE, "fixture charge");
        h.assertTrue(!OrderBook.enabled(bore) && MachineSettings.running(bore), "conventional bore must be running");
            long now = level.getGameTime();
            h.assertTrue(now > 0, "positive deadline required");
            bore.data().putLong(DeepBore.NEXT, now);
            DeepBore.INSTANCE.serverTick(bore);
            h.assertTrue(bore.data().getLong(DeepBore.NEXT) > now, "blocked tick was not due");
            h.assertTrue(count(spoil) == full && serialized.equals(store.saveWithoutMetadata(level.registryAccess())), "blocked tick changed serialized spoil");
            h.assertTrue(BeamCharge.get(bore) == DeepBore.CUT_FE, "blocked tick spent beam");
            var removed = spoil.extractItem(0, spoil.getStackInSlot(0).getCount(), false);
            h.assertTrue(!removed.isEmpty() && count(spoil) == full - removed.getCount(), "removal failed");
                bore.data().putLong(DeepBore.NEXT, level.getGameTime());
                DeepBore.INSTANCE.serverTick(bore);
                h.assertTrue(count(spoil) == full - removed.getCount() + 1, "recovery did not produce exactly one spoil");
                h.assertTrue(BeamCharge.get(bore) == 0, "recovery did not spend one cut");
                h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(port.offset(b.minX()-1, b.minY()-1, b.minZ()-1),
                    port.offset(b.maxX()+1, b.maxY()+1, b.maxZ()+1))) level.removeBlock(p, false);
        }
        });
    }

    private static int count(IItemHandler handler) {
        int n = 0;
        for (int i = 0; i < handler.getSlots(); i++) n += handler.getStackInSlot(i).getCount();
        return n;
    }
}
