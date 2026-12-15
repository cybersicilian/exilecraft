package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.body.Needs;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillDraft;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Transformations ({@link Forms}): the three forms load with full trees, a form's tree shows only while the player has
 * the form (Ledger and draft alike), the brews give and lift the native forms, and a vampire's feed trains its skill.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FormsGameTest {
    private FormsGameTest() {}

    /** A free root and three branches of seven perks: every branch holds seven since the perk ladder (#2223, #2232). */
    static final int NODES = 1 + 3 * 7, UNLOCKS = 4;

    private static void check(boolean ok, String why) { if (!ok) throw new GameTestAssertException(why); }

    private static boolean dealsFrom(ServerPlayer p, Skill s) {
        return SkillDraft.trees(p).stream().anyMatch(c -> c.skill() == s);
    }

    @GameTest(template = "empty")
    public static void threeFormsHaveFullTrees(GameTestHelper helper) {
        for (String form : List.of(Werewolf.FORM, Vampire.FORM, Lich.FORM)) {
            FormTable.Def d = FormTable.get(form).orElse(null);
            check(d != null, "no form " + form);
            var def = SkillTable.def(d.skill()).orElse(null);
            check(def != null, form + ": skill " + d.skill().id() + " has no table");
            check(def.constellation().nodes().size() == NODES, form + ": " + def.constellation().nodes().size() + " nodes");
            check(def.unlocks().size() == UNLOCKS, form + ": " + def.unlocks().size() + " unlocks");
            check(!def.discovered().isEmpty() && !def.bonuses().isEmpty(), form + ": no line or bonus");
            var kill = ActXpTable.of(Forms.act("kill_as_" + form), null);
            check(kill != null && kill.skill() == d.skill(), form + ": kills don't train it");
        }
        check(ActXpTable.of(Forms.act("moon_turn"), null) != null && ActXpTable.of(Forms.act("feed"), null) != null, "turn or feed act missing");
        check(Forms.givesForm("turn_vampire") && !Forms.givesForm("cure_vampirism"), "only the Sanguine draught gives a form");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vampireTreeAppearsWithTheForm(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "forms_vampire");
        try {
            Skill vampire = FormTable.get(Vampire.FORM).orElseThrow().skill();
            check(!Forms.visible(p, vampire) && !dealsFrom(p, vampire), "the tree shows before the form");
            check(Forms.instant(p, "turn_vampire") && Forms.has(p, Vampire.FORM), "the Sanguine draught didn't turn");
            check(Forms.visible(p, vampire) && dealsFrom(p, vampire), "the tree didn't appear with the form");
            check(ExileXp.of(p).progress().discovered(vampire), "taking the form didn't discover its skill");
            check(Needs.off(p) && Forms.silverBane(p), "a vampire has needs, or silver doesn't bite");
            long xp = ExileXp.of(p).xp(vampire);
            check(Forms.instant(p, "cure_vampirism") && !Forms.has(p, Vampire.FORM), "the Dawn draught didn't cure");
            check(!Forms.visible(p, vampire) && !dealsFrom(p, vampire), "the tree stayed after the cure");
            check(ExileXp.of(p).xp(vampire) == xp && !Needs.off(p), "the cure lost the XP, or needs stayed off");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void werewolfKeepsNeedsAndWolfsbaneCures(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "forms_werewolf");
        try {
            check(Forms.afflict(p, Werewolf.FORM) && !Forms.afflict(p, Werewolf.FORM), "the curse took twice, or not at all");
            Skill wolf = FormTable.get(Werewolf.FORM).orElseThrow().skill();
            check(Forms.visible(p, wolf) && !Needs.off(p) && Forms.silverBane(p), "werewolf: tree, needs or silver wrong");
            check(Forms.instant(p, "cure_lycanthropy") && !Forms.has(p, Werewolf.FORM) && !Forms.visible(p, wolf), "wolfsbane didn't cure");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vampireFeedsOnACow(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "forms_feed");
        Forms.afflict(p, Vampire.FORM);
        Skill vampire = FormTable.get(Vampire.FORM).orElseThrow().skill();
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        cow.setNoAi(true);
        Forms.state(p).lastFed = p.level().getGameTime() - Vampire.FEED_GAP;
        long before = ExileXp.of(p).xp(vampire);
        float health = cow.getHealth();
        p.setShiftKeyDown(true);
        p.getInventory().setItem(p.getInventory().selected, net.minecraft.world.item.ItemStack.EMPTY);
        p.interactOn(cow, InteractionHand.MAIN_HAND);
        helper.runAfterDelay(2, () -> {
            long after = ExileXp.of(p).xp(vampire);
            MockPlayers.leave(p);
            if (cow.getHealth() >= health) helper.fail("the feed didn't draw blood");
            else if (after <= before) helper.fail("the feed trained nothing (" + before + " -> " + after + ")");
            else helper.succeed();
        });
    }
}
