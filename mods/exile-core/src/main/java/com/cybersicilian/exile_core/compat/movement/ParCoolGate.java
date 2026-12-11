package com.cybersicilian.exile_core.compat.movement;

import com.alrex.parcool.api.action.ParCoolActionEvent;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile_core.agility.AgilitySync;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;

/**
 * ParCool's actions open by Agility level (#933; {@link AgilityRules#PARCOOL_LEVELS}), or by a perk node for the few in
 * {@link AgilityRules#PARCOOL_PERKS} (Vault, Kick Off; #98), not by ParCool's own skill tree, which the pack turns off
 * ({@code enable_skill_tree = false} in parcool-server.toml). ParCool asks before each start on the side that starts
 * it: the server reads the player's level and perks, a client what {@link AgilitySync} sent it.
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
        String perk = AgilityRules.parcoolPerk(action);
        if (perk != null) {
            boolean has = player instanceof ServerPlayer sp ? ExileSkills.has(sp, perk) : AgilitySync.clientPerk(action);
            if (has || !AgilityRules.parcoolLevelToo(action)) return has;   // Slide also opens at its level (#1837)
        }
        int level = player instanceof ServerPlayer sp ? ExileXp.of(sp).level(Skill.AGILITY) : AgilitySync.clientLevel();
        return level >= AgilityRules.parcoolLevel(action);
    }
}
