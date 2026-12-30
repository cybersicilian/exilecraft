package com.cybersicilian.exile_core.skills;

import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A short loss of footing. The transient speed modifier also tells tracking clients which bodies to turn. */
public final class Knockdown {
    private static final ResourceLocation DOWN = ResourceLocation.fromNamespaceAndPath("exile_core","knocked_down");
    private static final WeakHashMap<LivingEntity, Long> UNTIL = new WeakHashMap<>();

    private Knockdown() {}

    public static boolean suspended(Mob mob) {
        return !UNTIL.isEmpty() && UNTIL.containsKey(mob);
    }

    public static boolean down(LivingEntity subject) {
        var speed = subject.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(DOWN);
    }

    static void topple(LivingEntity subject, int ticks) {
        var speed = subject.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || !subject.isAlive() || subject.isPassenger()) return;
        if (subject instanceof Mob mob) {
            mob.stopInPlace();
            mob.setJumping(false);
        }
        subject.setSprinting(false);
        subject.setDeltaMovement(0, Math.min(0, subject.getDeltaMovement().y), 0);
        subject.hurtMarked = true;
        if (!speed.hasModifier(DOWN))
            speed.addTransientModifier(new AttributeModifier(DOWN, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        UNTIL.merge(subject, subject.level().getGameTime()+ticks, Math::max);
    }

    static void recover(ServerTickEvent.Post event) {
        if (UNTIL.isEmpty()) return;
        UNTIL.entrySet().removeIf(entry -> {
            var living = entry.getKey();
            if (living.isAlive() && living.level().getGameTime()<entry.getValue()) return false;
            var speed = living.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(DOWN);
            return true;
        });
    }

    static boolean charging(Vec3 offset, Vec3 motion, boolean sprint) {
        double speed = motion.horizontalDistanceSqr();
        double approach = offset.x*motion.x + offset.z*motion.z;
        return speed >= (sprint ? .01 : .09) && approach > 0
                && approach*approach >= .5*speed*offset.horizontalDistanceSqr();
    }
}
