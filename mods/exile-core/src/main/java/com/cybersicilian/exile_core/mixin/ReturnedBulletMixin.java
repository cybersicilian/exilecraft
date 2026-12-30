package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.SpellContact;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ShulkerBullet.class)
abstract class ReturnedBulletMixin implements SpellContact.Guided {
    @Shadow private Entity finalTarget;
    @Shadow private UUID targetId;
    @Invoker("selectNextMoveDirection") protected abstract void exile$aim(Direction.Axis axis);

    @Override public void exile$turn(Entity next) {
        finalTarget=next;
        targetId=next.getUUID();
        exile$aim(null);
    }
}
