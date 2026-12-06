package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/**
 * Exile Core's skills as the post reads them (Commanding, docs/progression/skills-niche-10.md). Without Core there are
 * no skills: every level is 0, every perk untaken, every bonus nothing and no act trains.
 */
public final class CoreSkills {
    public static final String COMMANDING = "commanding";

    private CoreSkills() {
    }

    public static boolean present() {
        return ModList.get().isLoaded("exile_core");
    }

    /** The player's Commanding level. */
    public static int level(ServerPlayer p) {
        return present() ? Skill.byId(COMMANDING).map(s -> ExileSkills.level(p, s)).orElse(0) : 0;
    }

    /** Whether the player has taken this perk node (its full id, e.g. "commanding.steady_ranks"). */
    public static boolean has(ServerPlayer p, String node) {
        return present() && ExileSkills.has(p, node);
    }

    /** A flat bonus by its full stat id, 0 to its level-99 figure. */
    public static double bonus(ServerPlayer p, String stat) {
        return present() ? ExileSkills.bonus(p, stat) : 0;
    }

    /** Trains the act's skill by its row in Core's {@code act_xp} tables. */
    public static void credit(ServerPlayer p, ResourceLocation act, int level) {
        if (present()) NicheActs.credit(p, act, null, level);
    }
}
