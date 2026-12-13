package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Forgery (#1501): with no town after you a desk forges nothing and spends nothing; wanted in a town, paper and ink
 * become a forged paper made out to it, which trains Forgery. The guard's side (taken, or seen through as fraud) is
 * {@code ForgeryRulesTest}'s numbers; the stop itself is not GameTested.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ForgeryGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private ForgeryGameTest() {}

    @GameTest(template = "empty")
    public static void aWantedForgerMakesAPaperForThatTown(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), "Forger Test");
        LawData.get(level.getServer()).temper(town.settlement.id, Charter.Temper.FAIR);
        h.setBlock(AT.east(), Blocks.LECTERN);
        BlockPos desk = h.absolutePos(AT.east());
        ServerPlayer p = MockPlayers.join(h, "forger");
        try {
            Skill forgery = Skill.require("forgery");
            long xp = ExileXp.of(p).xp(forgery);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER, 2));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.INK_SAC, 2));
            if (!Forgery.desk(level.getBlockState(desk))) {
                h.fail("a lectern is a writing desk");
                return;
            }
            if (Forgery.forge(p, desk).isPresent() || p.getMainHandItem().getCount() != 2) {
                h.fail("with no town after you there is nothing to forge, and nothing is spent");
                return;
            }
            Law.addHeat(level, town.settlement.id, Characters.id(p), 5, Optional.empty());
            Optional<ItemStack> paper = Forgery.forge(p, desk);
            if (paper.isEmpty() || p.getMainHandItem().getCount() != 1 || p.getOffhandItem().getCount() != 1) {
                h.fail("wanted in a town, a sheet and an ink sac become one forged paper");
                return;
            }
            if (Forgery.heldFor(p, town.settlement.id).isEmpty() || ExileXp.of(p).xp(forgery) <= xp) {
                h.fail("the paper is made out to the town, in the pack, and making it trains Forgery");
                return;
            }
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
