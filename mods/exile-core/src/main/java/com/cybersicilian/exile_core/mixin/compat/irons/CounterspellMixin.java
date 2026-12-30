package com.cybersicilian.exile_core.mixin.compat.irons;

import com.cybersicilian.exile_core.skills.AffinityPerks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerRecasts;
import io.redspace.ironsspellbooks.capabilities.magic.RecastResult;
import io.redspace.ironsspellbooks.spells.ender.CounterspellSpell;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CounterspellSpell.class,remap = false)
abstract class CounterspellMixin {
    @WrapWithCondition(method="onCast",require=1,at=@At(value="INVOKE",
            target="Lio/redspace/ironsspellbooks/api/util/Utils;serverSideCancelCast(Lnet/minecraft/server/level/ServerPlayer;Z)V"))
    private boolean exile$hold(ServerPlayer victim,boolean sync) {
        return !ExileSkills.has(victim,AffinityPerks.HOLD_THE_THOUGHT);
    }

    @WrapWithCondition(method="onCast",require=1,at=@At(value="INVOKE",
            target="Lio/redspace/ironsspellbooks/capabilities/magic/PlayerRecasts;removeAll(Lio/redspace/ironsspellbooks/capabilities/magic/RecastResult;)V"))
    private boolean exile$keepRecasts(PlayerRecasts recasts,RecastResult result,@Local(index=13) ServerPlayer victim) {
        return !ExileSkills.has(victim,AffinityPerks.HOLD_THE_THOUGHT);
    }
}
