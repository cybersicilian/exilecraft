package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRefund10GameTest {
    private FitRefund10GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fit_refund10", timeoutTicks = 100)
    public static void paidLensRecoversOnce(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(DeepBore.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing bore construction stock");
        var bounds = pattern.bounds(0);
        BlockPos port = h.absolutePos(new BlockPos(1 - bounds.minX(), 1 - bounds.minY(), 1 - bounds.minZ()));
        TestMultiblocks.build(level, pattern, port);
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS).orElseThrow()
                .stream().findFirst().map(it -> new ItemStack(it.value())).orElseThrow();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "fit_refund10"));
        h.assertTrue(FormService.strike(level, port.east(), player, hammer) == FormService.Outcome.FORMED, "formation");
        if (!(level.getBlockEntity(port) instanceof FormedMasterBlockEntity bore)) throw new AssertionError("missing bore");
        ItemStack stock = GemStacks.stack("apotheosis:core/ballast");
        h.assertTrue(!stock.isEmpty() && BoreSpec.of(DeepBore.ID).lens(stock).isPresent(), "missing lens stock");
        stock.setCount(2);
        ItemStack paid = stock.copyWithCount(1);
        h.assertTrue(DeepBore.lens(bore).isEmpty() && count(player, paid) == 0, "initial custody");
        var hit = BlockHitResult.miss(port.getCenter(), Direction.UP, port);
        h.assertTrue(DeepBore.INSTANCE.use(bore, DeepBore.LENS, player, InteractionHand.MAIN_HAND, stock, hit)
                == ItemInteractionResult.SUCCESS, "install lens");
        h.assertTrue(stock.getCount() == 1 && ItemStack.isSameItemSameComponents(DeepBore.lens(bore), paid)
                && DeepBore.lens(bore).getCount() == 1, "one real lens must leave stock and enter bore");
        h.assertTrue(DeepBore.INSTANCE.use(bore, DeepBore.LENS, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit)
                == ItemInteractionResult.CONSUME, "recover lens");
        h.assertTrue(DeepBore.lens(bore).isEmpty() && !bore.data().contains(DeepBore.LENS_TAG)
                && count(player, paid) == 1 && stock.getCount() == 1, "one lens recovered and state cleared");
        h.assertTrue(DeepBore.INSTANCE.use(bore, DeepBore.LENS, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit)
                == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION, "repeat recovery");
        h.assertTrue(DeepBore.lens(bore).isEmpty() && !bore.data().contains(DeepBore.LENS_TAG)
                && count(player, paid) == 1 && stock.getCount() == 1, "repeat recovery duplicated lens");
        h.succeed();
    }

    private static int count(net.minecraft.world.entity.player.Player player, ItemStack item) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (ItemStack.isSameItemSameComponents(stack, item)) count += stack.getCount();
        }
        return count;
    }
}
