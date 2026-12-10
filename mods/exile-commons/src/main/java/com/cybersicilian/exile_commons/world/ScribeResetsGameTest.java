package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A town Scribe rewrites one skill for coin (#1823, {@link ScribeResets}): the Rewrite button shows only at a Scribe and
 * only while the player holds perks; the list names the skill, Yes carries the fee; signing clears that skill's perks
 * and no other's, gives one pick back per two perks, and moves the fee from the player's purse to the Scribe's.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ScribeResetsGameTest {
    private static final String[] MINING = {"mining.float", "mining.gossan", "mining.tap_test"};
    private static final String KEPT = "exploration.triangulate";

    private ScribeResetsGameTest() {}

    @GameTest(template = "empty")
    public static void aScribeRewritesOneSkillForCoin(GameTestHelper helper) {
        TownShopGameTest.Shop1 s = TownShopGameTest.shop(helper, ScribeResets.SCRIBE);
        ServerPlayer p = MockPlayers.join(helper, "scribe_reset");
        ScribeResets scribe = new ScribeResets();
        MockPlayers.check(helper, List.of(p), () -> {
            MockPlayers.trained(p, s.entity().blockPosition().east(), Skill.MINING, 30, MINING);
            ExileSkills.progress(p).restorePerk(KEPT);
            Purse.add(p, 10_000);
            if (scribe.options(p, s.entity()).stream().noneMatch(o -> o.id().equals(ScribeResets.MENU))) return "no Rewrite button at the Scribe";
            List<Talk.Option> list = scribe.follow(p, s.entity(), ScribeResets.MENU).orElse(List.of());
            if (list.stream().noneMatch(o -> o.id().equals(ScribeResets.ASK + "mining"))) return "Mining isn't listed: " + list;
            List<Talk.Option> yes = scribe.follow(p, s.entity(), ScribeResets.ASK + "mining").orElse(List.of());
            if (yes.isEmpty() || !yes.get(0).id().equals(ScribeResets.SURE + "mining")) return "no Yes after picking Mining: " + yes;
            long fee = ScribeResets.fee(MINING.length, s.person());
            long before = Purse.balance(p), scribePurse = s.person().purse;
            Progress progress = ExileSkills.progress(p);
            int credit = progress.draftCredit();
            if (scribe.answer(p, s.entity(), ScribeResets.SURE + "mining").isEmpty()) return "the Scribe gave no answer";
            for (String perk : MINING) if (progress.has(perk)) return "still holds " + perk;
            if (!progress.has(KEPT)) return "another skill's perk was cleared";
            if (progress.draftCredit() - credit != ScribeResets.picks(MINING.length)) return "picks back: " + (progress.draftCredit() - credit);
            if (before - Purse.balance(p) != fee || s.person().purse - scribePurse != fee) return "the fee of " + fee + " didn't move";
            s.person().profession = "cook";
            if (!scribe.options(p, s.entity()).isEmpty()) return "a cook offers to rewrite a skill";
            return null;
        });
    }
}
