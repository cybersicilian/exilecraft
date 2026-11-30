package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #1082: a base's bucket fills an empty cauldron with its map, and the bucket comes back. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AlchemyBaseFillGameTest {
    private AlchemyBaseFillGameTest() {}

    @GameTest(template = "empty")
    public static void aMilkBucketFillsTheMilkMap(GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 2, 1), at = h.absolutePos(rel);
        h.setBlock(rel, AlchemyRegistry.CAULDRON.get());
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("exile_base_fill".getBytes()), "exile_base_fill"));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);   // creative keeps the bucket full
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MILK_BUCKET));
        h.getLevel().getBlockState(at).useItemOn(p.getMainHandItem(), h.getLevel(), p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        AlchemistCauldronBlockEntity be = (AlchemistCauldronBlockEntity) h.getLevel().getBlockEntity(at);
        h.assertTrue(be != null && "milk".equals(be.mapId()), "milk fills the milk map, got " + (be == null ? null : be.mapId()));
        h.assertTrue(p.getMainHandItem().is(Items.BUCKET), "the empty bucket comes back, the hand holds " + p.getMainHandItem());
        h.succeed();
    }
}
