package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.hbm.ntm.api.ReactorCrew;
import com.hbm.ntm.rbmk.RbmkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The port's {@link ReactorCrew}, answered by the pack (#2525): working the RBMK's controls and refuelling it trains
 * Engineering. The normal forming tool and structure checks apply. Refusals identify the actual missing part,
 * material, capacity or safe temperature.
 */
public final class HbmReactorCrew implements ReactorCrew {
    private HbmReactorCrew() {}

    static void install() {
        ReactorCrew.install(new HbmReactorCrew());
    }

    @Override
    public void trained(ServerPlayer player, double xp) { ExileXp.award(player, Skill.ENGINEERING, xp); }

    @Override
    public void refused(ServerPlayer player, BlockPos pos, Refusal why) {
        switch (why) {
            case HOT -> Cue.no(player, pos, Why.HEAT);
            case EMPTY -> Cue.no(player, pos, Why.EMPTY);
            case FULL -> Cue.no(player, pos, Why.FULL);
            case WRONG_ITEM -> Cue.no(player, pos, Why.WRONG_TOOL);
            case NO_REACTOR -> Cue.no(player, pos, Why.MISSING, new ItemStack(RbmkRegistry.CONSOLE.get()));
        }
    }
}
