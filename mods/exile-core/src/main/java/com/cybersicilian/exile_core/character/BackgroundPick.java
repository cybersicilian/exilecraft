package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.kit.StarterKits;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;

/** Taking a background, however it was picked (the creation sheet, the Ledger, the command): its skills, kit and boon. */
public final class BackgroundPick {
    private BackgroundPick() {}

    /** Gives the player the background, its head start, its kit and its boon; false when they already have one. */
    public static boolean take(ServerPlayer p, Background b) {
        RandomGenerator rng = ThreadLocalRandom.current();
        Progress progress = ExileXp.of(p).progress();
        List<Skill> pool = Arrays.stream(Skill.values()).filter(s -> !s.isSuper()).toList();
        if (!progress.chooseBackground(b, b.draw(pool, rng))) return false;
        CharacterData d = p.getData(Characters.DATA);
        d.classFlaw = CharacterTable.classFlaw(b, d.species());
        SkillTable.tree().open(progress);   // the superskills over its head start, which began there
        Background kit = b;
        if (b.draws()) {   // what an unremembered life left in its hands was some other one's
            List<Background> others = SkillTable.backgrounds().values().stream().filter(o -> !o.draws()).toList();
            if (!others.isEmpty()) kit = others.get(rng.nextInt(others.size()));
        }
        StarterKits.hand(p, SkillTable.kit(kit.id()), "of background " + kit.id());
        if (b.draws()) drawBoons(p, rng);
        grantBoon(p);
        return true;
    }

    /** Gives a character its background's boon if it hasn't it yet (one made before backgrounds had any gets it on login). */
    static void grantBoon(ServerPlayer p) {
        Progress progress = ExileXp.of(p).progress();
        Background b = progress.background() == null ? null : SkillTable.backgrounds().get(progress.background());
        if (b != null && SkillTable.feats().containsKey(b.boon())) progress.takeBoon(b.boon());
    }

    private static void drawBoons(ServerPlayer p, RandomGenerator rng) {
        Progress progress = ExileXp.of(p).progress();
        List<String> pool = new ArrayList<>(SkillTable.feats().keySet());
        pool.removeIf(id -> progress.hasFeat(id) || CharacterTable.traits().value(id) != 1);
        for (int i = 0; i < Background.RANDOM_BOONS && !pool.isEmpty(); i++) progress.takeBoon(pool.remove(rng.nextInt(pool.size())));
    }
}
