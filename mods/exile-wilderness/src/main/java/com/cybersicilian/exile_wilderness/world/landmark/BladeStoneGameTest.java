package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The blade in the stone (#1181): it builds its boulder with the blade's marker stand in the top, the stand never
 * drops what it holds, and a weak, empty-handed player can't draw it.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class BladeStoneGameTest {
    private static final GameProfile WEAKLING = new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-00000b1ade00"), "blade_test");

    private BladeStoneGameTest() {}

    @GameTest(template = "empty")
    public static void theBladeStandsInItsStone(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO).offset(300, 0, -300);
        BlockPos ground = new BlockPos(at.getX(), level.getMinBuildHeight() + 10, at.getZ());
        int r = LandmarkKind.BLADE_STONE.reach + 3;
        for (BlockPos p : BlockPos.betweenClosed(at.getX() - r, ground.getY() - 3, at.getZ() - r, at.getX() + r, ground.getY() - 1, at.getZ() + r)) {
            level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        LandmarkCommands.buildAt(level, LandmarkKind.BLADE_STONE, ground, Direction.SOUTH, 0xB1ADEL);
        BlockPos top = ground.above();   // the boulder's local (0, 1, 0): its builder is facing-free
        ArmorStand stand = BladeStone.bladeAt(level, top);
        ServerPlayer weak = FakePlayerFactory.get(level, WEAKLING);
        weak.getInventory().clearContent();
        if (!level.getBlockState(top).is(Blocks.MOSSY_COBBLESTONE)) h.fail("the boulder's top should be mossy stone, found " + level.getBlockState(top));
        else if (stand == null) h.fail("the blade's stand should stand in the stone");
        else if (!stand.isMarker() || !stand.isInvisible() || !stand.isInvulnerable()) h.fail("the stand should be an invisible, unhurt marker");
        else if (stand.getMainHandItem().isEmpty()) h.fail("the stand should show the blade");
        else if (BladeStone.canDraw(weak)) h.fail("a weak player with empty hands should not draw the blade");
        else {
            stand.discard();
            h.succeed();
        }
    }
}
