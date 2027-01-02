package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.skills.DocumentWork;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.component.WrittenBookContent;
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
            var writ = Forgery.forge(p, desk);
            h.assertTrue(writ.isPresent() && Forgery.writHeld(p).isPresent() && p.getMainHandItem().getCount() == 1
                    && p.getOffhandItem().getCount() == 1, "a new hand can make a toll writ");
            var wax = new ItemStack(Items.HONEYCOMB, 2);
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND, writ.orElseThrow());
            p.setItemInHand(InteractionHand.OFF_HAND, wax);
            h.assertTrue(Forgery.seal(p) && Forgery.marks(p.getMainHandItem()).sealed()
                    && !Forgery.seal(p) && wax.getCount() == 1, "press one seal and pay once");
            xp = ExileXp.of(p).xp(forgery);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER, 2));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.INK_SAC, 2));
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

    @GameTest(template = "empty")
    public static void inkHasToBeOnTheSheetOrInTheOtherHand(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), "Tracings");
        ServerPlayer p = MockPlayers.join(h, "tracing");
        try {
            Law.addHeat(level, town.settlement.id, Characters.id(p), 5, Optional.empty());
            var desk = h.absolutePos(AT.east());
            h.setBlock(AT.east(), Blocks.LECTERN);
            var original = new ItemStack(Items.WRITTEN_BOOK);
            original.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Log"),
                    "Rook", 0, java.util.List.of(), true));
            var sheet = new ItemStack(RoleMaterials.PARCHMENT.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, sheet);
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            h.assertTrue(Forgery.forge(p, desk).isEmpty() && !sheet.isEmpty(), "blank parchment still needs ink");
            var traced = DocumentWork.tracing(sheet, original);
            p.setItemInHand(InteractionHand.MAIN_HAND, traced);
            h.assertTrue(Forgery.forge(p, desk).isPresent() && traced.isEmpty() && original.getCount() == 1,
                    "one tracing supplies the sheet and ink, never the author");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void oldInkIsVisibleAndHelpsAtAnInspection(GameTestHelper h) {
        var town = java.util.UUID.randomUUID();
        var aged = new com.cybersicilian.exile.rules.crime.ForgeryRules.Marks(false, true, false, false);
        var plain = Forgery.paper(town, "Brink", 19, 0, false);
        var old = Forgery.paper(town, "Brink", 19, 0, aged);
        h.assertTrue(Forgery.chance(old, 2) > Forgery.chance(plain, 2) && faded(old) && !faded(plain)
                && faded(Forgery.writ(19, 0, aged)), "both sorts of aged documents show their advantage");
        h.succeed();
    }

    private static boolean faded(ItemStack paper) {
        var lines = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        paper.getItem().appendHoverText(paper, net.minecraft.world.item.Item.TooltipContext.EMPTY, lines,
                net.minecraft.world.item.TooltipFlag.Default.NORMAL);
        return lines.stream().anyMatch(c -> c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().equals("item.exile_commons.forged_paper.aged"));
    }

    /**
     * A forged toll writ at a post: a Masterwork is taken and spent, with no heat; one seen through is kept, and it is
     * fraud against the town that keeps the toll. A writ is made out to no town, so the guard's stop never offers it.
     */
    @GameTest(template = "empty")
    public static void aTollWritIsTakenOrSeenThrough(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), "Writ Test");
        LawData.get(level.getServer()).temper(town.settlement.id, Charter.Temper.FAIR);
        // A town nobody lives in keeps no law, whatever its temper (Law.charter): one resident, so fraud there is a crime.
        town.settlement.people.add(new com.cybersicilian.exile_commons.town.Townsperson(java.util.UUID.randomUUID(), null));
        ServerPlayer p = MockPlayers.join(h, "writ");
        try {
            java.util.UUID who = Characters.id(p), at = town.settlement.id;
            if (Forgery.showWrit(p, at, 50, 0).isPresent()) {
                h.fail("with no writ in the pack there is nothing to show");
                return;
            }
            var master = new com.cybersicilian.exile.rules.crime.ForgeryRules.Marks(false, false, false, true);
            p.getInventory().add(Forgery.writ(60, 0, master));
            if (Forgery.heldFor(p, at).isPresent()) {
                h.fail("a toll writ is made out to no town");
                return;
            }
            if (!Forgery.showWrit(p, at, 50, 0.999).orElse(false) || Forgery.writHeld(p).isPresent()) {
                h.fail("a Masterwork writ is always taken, and spent");
                return;
            }
            if (Law.standings(level, who).stream().anyMatch(st -> st.heat() > 0)) {
                h.fail("a writ the keeper takes is no crime");
                return;
            }
            p.getInventory().add(Forgery.writ(0, 0, com.cybersicilian.exile.rules.crime.ForgeryRules.Marks.NONE));
            if (Forgery.showWrit(p, at, 50, 0.999).orElse(true) || Forgery.writHeld(p).isPresent()) {
                h.fail("a poor writ under a hard look is seen through, and kept");
                return;
            }
            if (Law.standings(level, who).stream().noneMatch(st -> st.town().equals(at) && st.heat() > 0)) {
                h.fail("a writ seen through is fraud against the town that keeps the toll");
                return;
            }
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
