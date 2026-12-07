package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.role.RoleGoal;
import com.cybersicilian.exile_command.role.work.WorkGoals;
import com.cybersicilian.exile_core.api.LookLines;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.PathfinderMob;

/**
 * A worker's current work goal on its look-at card (#2517, docs/station-work.md § Work goals): the goal's icon (its
 * file's {@code icon}, else what the worker holds) and its plain name, {@code work_goal.exile_command.<id>}. Shown only
 * to whoever looks at the worker, never in chat or the action bar. Called only once {@link CoreWork#loaded} says Core
 * is there.
 */
public final class CoreLook {
    private CoreLook() {}

    public static void register() {
        LookLines.register(e -> e instanceof PathfinderMob m ? RoleGoal.goalOf(m).map(g -> line(m, g)) : Optional.empty());
    }

    static LookLines.Line line(PathfinderMob m, WorkGoal goal) {
        return new LookLines.Line(WorkGoals.icon(goal).orElseGet(() -> m.getMainHandItem().copyWithCount(1)), name(goal));
    }

    /** The goal's name from the lang file; a goal a datapack adds without one reads as its id in words. */
    public static Component name(WorkGoal goal) {
        String words = goal.id().replace('_', ' ');
        return Component.translatableWithFallback("work_goal.exile_command." + goal.id(),
                words.isEmpty() ? words : words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1));
    }
}
