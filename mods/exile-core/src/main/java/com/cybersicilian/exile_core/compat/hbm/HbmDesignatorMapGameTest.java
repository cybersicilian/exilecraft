package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * An atlas pick marks the held designator where the port reads it (#3413): the column picked, on the ground there.
 * Without the port it passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HbmDesignatorMapGameTest {
    private HbmDesignatorMapGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void anAtlasPickMarksTheDesignator(GameTestHelper h) {
        if (!ModList.get().isLoaded("hbm")) {
            h.succeed();
            return;
        }
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        ItemStack designator = new ItemStack(BuiltInRegistries.ITEM.get(HbmDesignatorMap.DESIGNATOR));
        p.setItemInHand(InteractionHand.MAIN_HAND, designator);
        BlockPos ground = h.absolutePos(new BlockPos(1, 1, 1));
        h.getLevel().setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
        HbmDesignatorMap.pick(p, new HbmDesignatorMap.Pick(ground.getX(), ground.getZ()));
        BlockPos mark = HbmDesignatorMap.target(p.getMainHandItem());
        h.assertTrue(mark != null && mark.getX() == ground.getX() && mark.getZ() == ground.getZ(),
                "the picked column is marked, got " + mark);
        h.assertTrue(mark.getY() >= ground.getY(), "the mark sits on the ground there, got " + mark);
        h.succeed();
    }
}
