package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent.UsePhase;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HopperPartGameTest {
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "content_trials")
    public static void hopperPartNeedsDeliberatePlacement(GameTestHelper h) {
        var player = MockPlayers.join(h, "hopper_part");
        MockPlayers.check(h, List.of(player), () -> {
            BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            var part = new ItemStack(Items.HOPPER, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, part);
            var use = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
            var plain = NeoForge.EVENT_BUS.post(new UseItemOnBlockEvent(use, UsePhase.ITEM_AFTER_BLOCK));
            h.assertTrue(plain.isCanceled() && part.getCount() == 2, "Ordinary use keeps both parts");
            player.setShiftKeyDown(true);
            var deliberate = NeoForge.EVENT_BUS.post(new UseItemOnBlockEvent(use, UsePhase.ITEM_AFTER_BLOCK));
            h.assertTrue(!deliberate.isCanceled(), "Crouching permits a dairy fitting or decoration");
            player.setShiftKeyDown(false);
            return null;
        });
    }
}
