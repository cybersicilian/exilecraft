package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.decoration.PaintingVariants;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Hung decor scores in the room scan: the same room with a painting on its wall scores higher (#851). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HungDecorGameTest {
    private HungDecorGameTest() {}

    @GameTest(template = "empty", setupTicks = 1)
    public static void aHungPaintingRaisesTheRoom(GameTestHelper helper) {
        // The room runs past the 1-block template; its far side may sit in a chunk not yet loaded, where the painting
        // is hidden from entity queries (#1091, as Arena explains).
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            // a stone box 7 x 5 x 7 from (0, 1, 0): interior 5 x 3 x 5, lit by a torch, with a door and a window
            for (int x = 0; x < 7; x++) for (int y = 1; y < 6; y++) for (int z = 0; z < 7; z++) {
                boolean shell = x == 0 || x == 6 || y == 1 || y == 5 || z == 0 || z == 6;
                helper.setBlock(new BlockPos(x, y, z), shell ? Blocks.STONE : Blocks.AIR);
            }
            helper.setBlock(new BlockPos(3, 2, 0), Blocks.OAK_DOOR);
            helper.setBlock(new BlockPos(3, 3, 6), Blocks.GLASS);
            helper.setBlock(new BlockPos(1, 2, 1), Blocks.TORCH);
            BlockPos inside = helper.absolutePos(new BlockPos(3, 2, 3));
            double bare = score(helper, inside);

            BlockPos hangAt = helper.absolutePos(new BlockPos(5, 3, 3));
            // A pinned 1x1 variant: Painting.create picks the largest that fits, so mods' variants change what hangs.
            Painting painting = new Painting(helper.getLevel(), hangAt, Direction.WEST, helper.getLevel().registryAccess()
                    .registryOrThrow(Registries.PAINTING_VARIANT).getHolderOrThrow(PaintingVariants.KEBAB));
            helper.assertTrue(painting.survives(), "a painting fits the east wall");
            helper.getLevel().addFreshEntity(painting);
            double hung = score(helper, inside);
            helper.assertTrue(hung > bare, "the painting raises the room: " + bare + " -> " + hung);
            helper.succeed();
        });
    }

    private static double score(GameTestHelper helper, BlockPos inside) {
        RoomScan.Room room = RoomScan.scan(new LevelBlockGrid(helper.getLevel()),
                new Pos(inside.getX(), inside.getY(), inside.getZ()), RoomScan.DEFAULT_MAX_VOLUME);
        helper.assertTrue(room.enclosed(), "the room is enclosed");
        return HomeScore.houseRoomScore(room, 0);
    }
}
