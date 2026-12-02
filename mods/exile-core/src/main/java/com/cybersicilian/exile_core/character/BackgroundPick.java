package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.kit.StarterKits;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerPlayer;

/** Taking a background, however it was picked (the creation sheet, the Ledger, the command): its skills and its kit. */
public final class BackgroundPick {
    private BackgroundPick() {}

    /** Gives the player the background, its head start and its kit; false when they already have one. */
    public static boolean take(ServerPlayer p, Background b) {
        RandomGenerator rng = ThreadLocalRandom.current();
        if (!ExileXp.of(p).progress().chooseBackground(b, b.draw(List.of(Skill.values()), rng))) return false;
        Background kit = b;
        if (b.draws()) {   // what an unremembered life left in its hands was some other one's
            List<Background> others = SkillTable.backgrounds().values().stream().filter(o -> !o.draws()).toList();
            if (!others.isEmpty()) kit = others.get(rng.nextInt(others.size()));
        }
        StarterKits.hand(p, SkillTable.kit(kit.id()), "of background " + kit.id());
        return true;
    }
}
