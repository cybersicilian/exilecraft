package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.UUID;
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
 * The town ledger's steps (process registry: town_ledger, #2571): the book reads the town, beads used on the desk go
 * into your account there, and the drawer draws the whole account into your purse.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownLedgerGameTest {
    private static final int BEADS = 5;

    private TownLedgerGameTest() {}

    @GameTest(template = "empty", batch = "town_ledger")
    public static void beadsGoInAndTheDrawerPaysOut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 2, 1);
        BlockPos at = helper.absolutePos(rel);
        helper.setBlock(rel.below(), Blocks.STONE);
        helper.setBlock(rel, CommonsRegistries.TOWN_LEDGER.get());   // faces north: the drawer is on its north face
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town town = data.found(level, at, "Ledger test");
        // the book is the desk's top; the drawer sits low on its north face (TownLedgerBlock's part, as it faces north)
        BlockHitResult book = new BlockHitResult(Vec3.atLowerCornerOf(at).add(0.5, 14 / 16.0, 0.5), Direction.UP, at, false);
        BlockHitResult drawer = new BlockHitResult(Vec3.atLowerCornerOf(at).add(0.5, 5.5 / 16, 2 / 16.0), Direction.NORTH, at, false);
        ServerPlayer p = MockPlayers.join(helper, "ledger_keeper");
        try {
            UUID account = Characters.id(p);
            // 1: the book reads the town
            if (!p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, book).consumesAction()) {
                helper.fail("using the book should read the town");
                return;
            }
            // 2: beads used on the desk go into your account at this town
            ItemStack beads = new ItemStack(CommonsRegistries.GARNET_BEAD.get(), BEADS);
            p.setItemInHand(InteractionHand.MAIN_HAND, beads);
            p.gameMode.useItemOn(p, level, beads, InteractionHand.MAIN_HAND, book);
            long paidIn = BEADS * Coins.Kind.GARNET.value;
            if (!beads.isEmpty() || data.balance(town, account) != paidIn) {
                helper.fail("the beads should be paid in: " + beads.getCount() + " left, account " + data.balance(town, account));
                return;
            }
            // 3: the drawer, empty-handed, draws the whole account into your purse
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            long purse = Purse.balance(p);
            p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, drawer);
            if (data.balance(town, account) != 0 || Purse.balance(p) != purse + paidIn) {
                helper.fail("the drawer should draw " + paidIn + " into the purse: account " + data.balance(town, account)
                        + ", purse " + (Purse.balance(p) - purse));
                return;
            }
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
