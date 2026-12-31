package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.SpellContact;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpellcasterIllager.class)
abstract class IllagerCastMixin {
    @Inject(method="setIsCastingSpell",at=@At("TAIL"))
    private void exile$cast(@Coerce Object value,CallbackInfo ci) {
        if (value instanceof Enum<?> spell && (spell.name().equals("FANGS") || spell.name().equals("BLINDNESS")))
            SpellContact.casting((SpellcasterIllager)(Object)this);
    }
}
