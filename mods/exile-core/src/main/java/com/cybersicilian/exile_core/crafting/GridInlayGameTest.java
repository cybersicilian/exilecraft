package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the same top-face interaction as a Survival player, including listeners before CraftingEvents. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GridInlayGameTest {
    private GridInlayGameTest() {}

    @GameTest(template = "empty", setupTicks = 1)
    public static void sneakUseSpendsOncePerAdjacentCell(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, CraftingRegistry.STUMPS.get("oak").get());
        var stump = (CraftingStumpBlockEntity) h.getBlockEntity(pos);
        ServerPlayer player = MockPlayers.join(h, "inlayer");
        try {
            player.moveTo(stump.getBlockPos().south().getBottomCenter());
            player.getInventory().clearContent();
            player.setData(Purse.COPPER, 9L);
            use(player, stump, 2, 0, true);
            h.assertTrue(!stump.owns(2, 0) && Purse.balance(player) == 9, "nine beads stay in the purse");
            Purse.add(player, 1);
            use(player, stump, 2, 0, false);
            use(player, stump, 2, 2, true);
            h.assertTrue(stump.grid().size() == 4 && Purse.balance(player) == 10, "preview and diagonal are free");
            use(player, stump, 2, 0, true);
            h.assertTrue(h.getBlockEntity(pos) == stump && stump.owns(2, 0) && Purse.balance(player) == 0,
                    "ten beads open the chosen cell without lifting the stump");
            Purse.add(player, 100);
            use(player, stump, 2, 1, true);
            use(player, stump, 2, 2, true);
            h.assertTrue(stump.grid().size() == 7 && stump.owns(2, 2) && Purse.balance(player) == 80,
                    "the corner opens once it has a neighbour, with change from a topaz");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }

    private static void use(ServerPlayer player, CraftingStumpBlockEntity stump, int row, int col, boolean sneak) {
        player.setShiftKeyDown(sneak);
        var front = stump.getBlockState().getValue(CraftingStumpBlock.FACING);
        float[] offset = CraftingStumpBlock.cellCentre(stump.kind(), front, row, col);
        BlockPos pos = stump.getBlockPos();
        Vec3 hit = pos.getBottomCenter().add(offset[0], stump.kind().top(), offset[1]);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND,
                pos, new BlockHitResult(hit, Direction.UP, pos, false)));
    }
}
