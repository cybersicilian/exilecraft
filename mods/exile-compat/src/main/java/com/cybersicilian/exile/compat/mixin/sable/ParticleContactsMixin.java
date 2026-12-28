package com.cybersicilian.exile.compat.mixin.sable;

import com.bawnorton.mixinsquared.TargetHandler;
import com.cybersicilian.exile.compat.ParticleContacts;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep Sable 2.0.6's movement handler intact. Only substitute its short-lived contact set. */
@Mixin(value = Particle.class, priority = 1500, remap = false)
abstract class ParticleContactsMixin {
    @TargetHandler(mixin = "dev.ryanhcode.sable.mixin.particle.ParticleMixin", name = "sable$moveWithSubLevels")
    @Redirect(method = "@MixinSquared:Handler", require = 0, allow = 1,
            at = @At(value = "NEW", target = "()Lit/unimi/dsi/fastutil/objects/ObjectOpenHashSet;"))
    private ObjectOpenHashSet<?> exile$smallContacts() {
        return new ParticleContacts<>();
    }
}
