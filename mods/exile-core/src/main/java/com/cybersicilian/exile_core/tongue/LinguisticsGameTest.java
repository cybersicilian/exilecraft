package com.cybersicilian.exile_core.tongue;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.lore.LoreBooks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Linguistics (docs/languages.md): a piglin's line reaches a stranger in its own tongue, and hearing it teaches them. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LinguisticsGameTest {
    private LinguisticsGameTest() {}

    @GameTest(template = "empty")
    public static void overhearingATongueTeachesIt(GameTestHelper helper) {
        PiglinBrute brute = helper.spawnWithNoFreeWill(EntityType.PIGLIN_BRUTE, new BlockPos(1, 2, 1));
        ServerPlayer p = MockPlayers.join(helper, "ling_overhear");
        try {
            p.moveTo(brute.position());
            Tongue t = Tongues.of(brute).orElse(null);
            if (t == null) { helper.fail("a piglin brute speaks no tongue"); return; }
            double before = Hearing.known(p, t);
            long xp = ExileXp.of(p).progress().xp(Skill.require(Hearing.SKILL));
            Heard heard = Hearing.speech(p, brute);
            if (heard.plain()) { helper.fail("a stranger understood " + t.name()); return; }
            if (Hearing.known(p, t) <= before) { helper.fail("hearing it taught nothing"); return; }
            if (ExileXp.of(p).progress().xp(Skill.require(Hearing.SKILL)) <= xp) { helper.fail("no Linguistics XP"); return; }
            double after = Hearing.known(p, t);
            Hearing.speech(p, brute);
            if (Hearing.known(p, t) != after) { helper.fail("a second line straight after should teach nothing"); return; }
            if (!Hearing.mutter(p)) { helper.fail("a brute that hasn't noticed the player should mutter"); return; }
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty")
    public static void aBookInATongueTeachesItOnce(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "ling_book");
        try {
            Tongue cant = Tongues.get("cant").orElse(null);
            if (cant == null || Hearing.born(p, cant)) { helper.fail("no Order's Cant to learn"); return; }
            LoreBooks.read(p, ExileCore.MODID + ":workshop_stoppage");
            double once = p.getData(Hearing.STUDY).points("cant");
            if (once <= 0) { helper.fail("reading it taught nothing"); return; }
            LoreBooks.open(p, ExileCore.MODID + ":workshop_stoppage");
            if (p.getData(Hearing.STUDY).points("cant") != once) { helper.fail("rereading should teach nothing"); return; }
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
