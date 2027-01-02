package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** A direct line-pass regression; the declared initial beam balance is not a laser test. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BoreLensCycleGameTest {
    private BoreLensCycleGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "bore_lens_cycle", timeoutTicks = 100)
    public static void blockedOutputRequiresThePhysicalLensAndCharge(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(DeepBore.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing bore construction stock");
        var bounds = pattern.bounds(0);
        BlockPos port = h.absolutePos(new BlockPos(1 - bounds.minX(), 1 - bounds.minY(), 1 - bounds.minZ()));
        TestMultiblocks.build(level, pattern, port);
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS).orElseThrow()
                .stream().findFirst().map(it -> new ItemStack(it.value())).orElseThrow();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "bore_cycle"));
        h.assertTrue(FormService.strike(level, port.east(), player, hammer) == FormService.Outcome.FORMED,
                "bore did not form");
        if (!(level.getBlockEntity(port) instanceof FormedMasterBlockEntity bore)) throw new AssertionError("missing bore");
        var sample = GemStacks.stack("apotheosis:core/ballast");
        h.assertTrue(!sample.isEmpty() && BoreSpec.of(DeepBore.ID).lens(sample).isPresent(), "missing gem lens");
        ItemStack filter = sample.copyWithCount(1);
        var hit = BlockHitResult.miss(port.getCenter(), Direction.UP, port);
        DeepBore.INSTANCE.use(bore, DeepBore.LENS, player, InteractionHand.MAIN_HAND, sample, hit);
        h.assertTrue(sample.isEmpty() && ItemStack.isSameItemSameComponents(DeepBore.lens(bore), filter), "lens was not paid");
        IItemHandler spoil = DeepBore.items(bore, level);
        if (spoil == null) throw new AssertionError("missing kept spoil store");
        for (int i = 0; i < spoil.getSlots(); i++) {
            var dirt = new ItemStack(Items.DIRT, Math.min(64, spoil.getSlotLimit(i)));
            h.assertTrue(spoil.insertItem(i, dirt, false).isEmpty(), "could not block spoil slot " + i);
        }
        int blocked = count(spoil);
        h.assertTrue(blocked > 0, "empty spoil store");
        h.assertTrue(BeamCharge.fill(bore, DeepBore.CUT_FE - 1, DeepBore.CHARGE_FE) == DeepBore.CUT_FE - 1,
                "declared initial charge");
        var line = new BoreOrders(bore);
        h.assertTrue(line.pass(0, filter, 1, 0, true).status() == Status.FULL, "blocked output");
        h.assertTrue(count(spoil) == blocked && BeamCharge.get(bore) == DeepBore.CUT_FE - 1, "blocked cut changed custody");
        DeepBore.INSTANCE.use(bore, DeepBore.LENS, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit);
        h.assertTrue(DeepBore.lens(bore).isEmpty() && player.getInventory().countItem(filter.getItem()) == 1,
                "lens was not physically recovered");
        var removed = spoil.extractItem(0, spoil.getStackInSlot(0).getCount(), false);
        h.assertTrue(!removed.isEmpty() && count(spoil) == blocked - removed.getCount(), "spoil recovery");
        h.assertTrue(line.pass(0, filter, 1, 0, true).status() == Status.INPUT, "missing pinned lens");
        ItemStack recovered = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (ItemStack.isSameItemSameComponents(player.getInventory().getItem(i), filter)) {
                recovered = player.getInventory().removeItem(i, 1);
                break;
            }
        }
        h.assertTrue(!recovered.isEmpty(), "lost recovered lens");
        DeepBore.INSTANCE.use(bore, DeepBore.LENS, player, InteractionHand.MAIN_HAND, recovered, hit);
        h.assertTrue(recovered.isEmpty() && ItemStack.isSameItemSameComponents(DeepBore.lens(bore), filter), "refit failed");
        h.assertTrue(line.pass(0, filter, 1, 0, true).status() == Status.POWER, "short beam paid a cut");
        h.assertTrue(BeamCharge.get(bore) == DeepBore.CUT_FE - 1 && count(spoil) == blocked - removed.getCount(),
                "short beam changed custody");
        // Explicit fixture balance, not evidence of real laser payment.
        h.assertTrue(BeamCharge.fill(bore, 1, DeepBore.CHARGE_FE) == 1, "top off fixture balance");
        h.assertTrue(line.pass(0, filter, 1, 0, false).status() == Status.READY, "refitted preview");
        h.assertTrue(BeamCharge.get(bore) == DeepBore.CUT_FE && count(spoil) == blocked - removed.getCount(), "preview mutated");
        h.assertTrue(line.pass(0, filter, 1, 0, true).units() == 1, "refitted cut");
        h.assertTrue(BeamCharge.get(bore) == 0 && count(spoil) == blocked - removed.getCount() + 1
                && ItemStack.isSameItemSameComponents(DeepBore.lens(bore), filter), "cut payment or spoil custody");
        h.succeed();
    }

    private static int count(IItemHandler handler) {
        int n = 0;
        for (int i = 0; i < handler.getSlots(); i++) n += handler.getStackInSlot(i).getCount();
        return n;
    }
}
