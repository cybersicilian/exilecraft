package com.cybersicilian.exile_legends.memorial;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The memorial's steps (process registry: memorial, #2571): a memorial stone set near something the Chronicle holds,
 * the carving chisel used on it shows a line faintly, and a sneak-use carves that line for good.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MemorialGameTest {
    private MemorialGameTest() {}

    @GameTest(template = "empty")
    public static void theChiselCarvesTheLineItShows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 2, 1);
        BlockPos at = helper.absolutePos(rel);
        ChronicleData.record(level, "town_founded", at, Map.of("town", "Stonehithe"), List.of(), true);
        // 1: set the memorial stone
        helper.setBlock(rel.below(), Blocks.STONE);
        helper.setBlock(rel, MemorialInit.MEMORIAL_STONE.get());
        if (!(helper.getBlockEntity(rel) instanceof MemorialBlockEntity memorial)) {
            helper.fail("no memorial block entity");
            return;
        }
        BlockHitResult face = new BlockHitResult(Vec3.atCenterOf(at).add(0, 0, -2 / 16.0), Direction.NORTH, at, false);
        ServerPlayer p = MockPlayers.join(helper, "mason");
        try {
            ItemStack chisel = new ItemStack(MemorialInit.CARVING_CHISEL.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, chisel);
            // 2: the chisel shows a line from the Chronicle faintly on the face
            p.gameMode.useItemOn(p, level, chisel, InteractionHand.MAIN_HAND, face);
            long shown = memorial.shown();
            if (shown == 0 || memorial.preview().isEmpty() || memorial.carved()) {
                helper.fail("the chisel should show a line on the blank stone: shown " + shown + ", preview '" + memorial.preview() + "'");
                return;
            }
            // 3: a sneak-use carves the line shown, for good
            p.setShiftKeyDown(true);
            p.gameMode.useItemOn(p, level, chisel, InteractionHand.MAIN_HAND, face);
            if (!memorial.carved() || memorial.entryId() != shown || memorial.text().isEmpty()
                    || !helper.getBlockState(rel).getValue(MemorialBlock.CARVED)) {
                helper.fail("a sneak-use should carve entry " + shown + ": carved " + memorial.entryId() + " '" + memorial.text() + "'");
                return;
            }
            helper.succeed();
        } finally {
            p.setShiftKeyDown(false);
            MockPlayers.leave(p);
        }
    }
}
