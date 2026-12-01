package com.cybersicilian.exile_core.compat.movement;

import com.alrex.parcool.api.action.ParCoolActionEvent;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile_core.agility.AgilitySync;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;

/**
 * ParCool's actions open by Agility level (#933; {@link AgilityRules#PARCOOL_LEVELS}), not by ParCool's own skill tree,
 * which the pack turns off ({@code enable_skill_tree = false} in parcool-server.toml). ParCool asks before each start
 * on the side that starts it: the server reads the player's level, a client the level {@link AgilitySync} sent it.
 */
public final class ParCoolGate {
    private ParCoolGate() {}

    public static void init(IEventBus game) {
        game.addListener((ParCoolActionEvent.TryToStart e) -> {
            if (!allows(e.getPlayer(), e.getAction().getEntry().id().getPath())) e.setCanceled(true);
        });
    }

    /** Whether the player's Agility opens the action whose id path is {@code action}. */
    public static boolean allows(Player player, String action) {
        if (AgilityRules.parcoolOff(action)) return false;
        if (player.isCreative()) return true;
        int level = player instanceof ServerPlayer sp ? ExileXp.of(sp).level(Skill.AGILITY) : AgilitySync.clientLevel();
        return level >= AgilityRules.parcoolLevel(action);
    }
}
