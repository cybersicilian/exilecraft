package com.cybersicilian.exile_core.storage.nearby;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class NearbySuppliesGameTest {
    private NearbySuppliesGameTest() {}

    @GameTest(template = "empty", batch = "nearby_reservations")
    public static void failureRefundsAndPartialPlacementChargesOnlyWhatLanded(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "nearby_stock"));
        var at = new BlockPos(2, 2, 2);
        h.setBlock(at, Blocks.BARREL);
        var barrel = (BaseContainerBlockEntity) h.getBlockEntity(at);
        barrel.setItem(0, new ItemStack(Items.DIAMOND, 5));
        player.setPos(h.absolutePos(at).getCenter().add(0, 1, 0));
        try (var order = new NearbySupplies(player)) {
            h.assertTrue(order.reserve(s -> s.is(Items.DIAMOND), 3), "first line should reserve");
            h.assertTrue(!order.reserve(s -> s.is(Items.DIAMOND), 3), "second line must fail");
        }
        h.assertTrue(barrel.countItem(Items.DIAMOND) == 5, "return both lines after failure");
        try (var order = new NearbySupplies(player)) {
            h.assertTrue(order.reserve(s -> s.is(Items.DIAMOND), 5), "reserve a full row");
            order.commitUsed(2);
        }
        h.assertTrue(barrel.countItem(Items.DIAMOND) == 3, "pay only for placed cells");
        h.succeed();
    }
}
