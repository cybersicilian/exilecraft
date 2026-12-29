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
        var current = p.getData(Characters.DATA);
        String price = CharacterTable.classFlaw(b, current.species());
        if (CharacterTable.traits().conflicts(b.boon(), price)
                || blocked(p, b.boon()) || blocked(p, price)) return false;
        if (!progress.chooseBackground(b, b.draw(pool, rng))) return false;
        current.classFlaw = price;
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

    /** Existing characters keep their holdings. Only prospective grants use this check. */
    public static boolean blocked(ServerPlayer p, String candidate) {
        var rules = CharacterTable.traits();
        Progress progress = ExileXp.of(p).progress();
        CharacterData data = p.getData(Characters.DATA);
        Background bg = progress.background() == null ? null : SkillTable.backgrounds().get(progress.background());
        if (progress.forfeited().contains(candidate)) return true;
        if (data.flaws.contains("achromatopsia")) {
            var flaw = CharacterTable.flaws().get(candidate);
            if (flaw != null && flaw.family().equals("color_vision")) return true;
        }
        if (!rules.exclusions().containsKey(candidate)) return false;
        return rules.conflicts(candidate, progress.boons()) || rules.conflicts(candidate, progress.feats())
                || rules.conflicts(candidate, data.flaws)
                || (bg != null && !progress.flawBoughtOff() && rules.conflicts(candidate, data.classFlaw(bg)));
    }

    private static void drawBoons(ServerPlayer p, RandomGenerator rng) {
        Progress progress = ExileXp.of(p).progress();
        List<String> pool = new ArrayList<>(SkillTable.feats().keySet());
        pool.removeIf(id -> progress.hasFeat(id) || CharacterTable.traits().value(id) != 1);
        for (int i = 0; i < Background.RANDOM_BOONS; i++) {
            pool.removeIf(id -> blocked(p, id));
            if (pool.isEmpty()) break;
            progress.takeBoon(pool.remove(rng.nextInt(pool.size())));
        }
    }
}
