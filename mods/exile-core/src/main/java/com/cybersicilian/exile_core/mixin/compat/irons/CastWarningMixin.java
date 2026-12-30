package com.cybersicilian.exile_core.mixin.compat.irons;

import com.cybersicilian.exile_core.skills.SpellContact;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AbstractSpellCastingMob.class,remap = false)
abstract class CastWarningMixin {
    @Inject(method="initiateCastSpell",require=1,at=@At(value="INVOKE",target=
            "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;onServerPreCast(Lnet/minecraft/world/level/Level;ILnet/minecraft/world/entity/LivingEntity;Lio/redspace/ironsspellbooks/api/magic/MagicData;)V"))
    private void exile$warning(AbstractSpell spell,int rank,CallbackInfo ci) {
        SpellContact.casting((Mob)(Object)this);
    }
}
