package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Grove of Einhar's pieces stand by the road on bare ground (docs/grove-of-einhar.md): the oak's trunk and its
 * grave's sign, the tally in the lodge's chest, the name stone's sign. Built on the superflat test world well away from
 * the other tests' plots. Run with {@code ./gradlew :exile-frontier:runGameTestServer}.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EinharsGroveGameTest {
    private EinharsGroveGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theGroveStandsByTheRoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(0, 0, 900);
        EinharsGrove.build(level, origin);
        int ground = Earthworks.bed(level, origin.getX() + EinharsGrove.OAK_X, origin.getZ() + EinharsGrove.OAK_Z);
        helper.assertTrue(level.getBlockState(new BlockPos(origin.getX() + EinharsGrove.OAK_X, ground + 6,
                origin.getZ() + EinharsGrove.OAK_Z)).is(Blocks.OAK_LOG), "no great oak's trunk");
        helper.assertTrue(signSays(level, new BlockPos(origin.getX() + EinharsGrove.OAK_X + 4, ground + 1,
                origin.getZ() + EinharsGrove.OAK_Z + 1), "Einhar"), "no grave sign naming Einhar");
        int lx = origin.getX() + EinharsGrove.LODGE_X;
        int lz = origin.getZ() + EinharsGrove.LODGE_Z;
        int floor = Earthworks.bed(level, lx + 3, lz + 1); // under the fallen half of the roof: open to the sky
        helper.assertTrue(level.getBlockEntity(new BlockPos(lx + 1, floor + 1, lz + EinharsGrove.LODGE - 2))
                instanceof ChestBlockEntity chest && holdsTally(chest.getItem(0)), "no tally in the lodge's chest");
        int sx = origin.getX() + EinharsGrove.STONE_X;
        int sz = origin.getZ() + EinharsGrove.STONE_Z;
        int stone = Earthworks.bed(level, sx, sz);
        helper.assertTrue(signSays(level, new BlockPos(sx + 1, stone - 1, sz), "Grove of Einhar"),
                "no name stone by the road");
        helper.succeed();
    }

    private static boolean holdsTally(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return EinharsGrove.TALLY.equals(data.copyTag().getString("book"));
    }

    private static boolean signSays(ServerLevel level, BlockPos at, String words) {
        if (!(level.getBlockEntity(at) instanceof SignBlockEntity sign)) {
            return false;
        }
        for (int i = 0; i < 4; i++) {
            if (sign.getFrontText().getMessage(i, false).getString().equals(words)) {
                return true;
            }
        }
        return false;
    }
}
