package com.cybersicilian.exile_core.skills;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Short combat interruptions have their own lifetimes. A potion or a pin never counts as a stagger. */
public final class CombatBalance {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("exile_core", "stagger");
    private static final Map<LivingEntity, Long> STAGGER = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> DAZE = new WeakHashMap<>();

    private CombatBalance() {}

    public static void stagger(LivingEntity target, int ticks, int slow, int weakness) {
        if (target.level().isClientSide || !target.isAlive() || HornPerks.steady(target) || Coaching.protectedCharge(target)) return;
        STAGGER.merge(target, target.level().getGameTime() + ticks, Math::max);
        var speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            double reduction = -0.15 * (slow + 1);
            if (speed.getModifier(ID) != null) reduction = Math.min(reduction, speed.getModifier(ID).amount());
            speed.removeModifier(ID);
            speed.addTransientModifier(new AttributeModifier(ID, reduction, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        var damage = target.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && weakness > 0) {
            double penalty = -4.0 * weakness;
            if (damage.getModifier(ID) != null) penalty = Math.min(penalty, damage.getModifier(ID).amount());
            damage.removeModifier(ID);
            damage.addTransientModifier(new AttributeModifier(ID, penalty, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    public static boolean staggered(LivingEntity target) {
        return !target.level().isClientSide && STAGGER.getOrDefault(target, 0L) > target.level().getGameTime();
    }

    static void headBlow(LivingEntity target, int ticks) {
        if (target instanceof ServerPlayer p && ExileSkills.has(p, SkinPerks.HARD_HEAD)) return;
        DAZE.merge(target, target.level().getGameTime() + ticks, Math::max);
    }

    private static void release(LivingEntity target) {
        var speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(ID);
        var damage = target.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.removeModifier(ID);
    }

    public static void recover(ServerPlayer p) {
        if (STAGGER.remove(p) != null) release(p);
        DAZE.remove(p);
    }

    /** Ranged AI can aim directly at coordinates independently of its head. Offset its actual shots too. */
    static void shot(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && !event.getLevel().isClientSide && !DAZE.isEmpty()
                && event.getEntity() instanceof Projectile shot && shot.getOwner() instanceof Mob mob
                && DAZE.getOrDefault(mob, 0L) > event.getLevel().getGameTime()) {
            shot.setDeltaMovement(shot.getDeltaMovement().yRot(sway(mob)));
        }
    }

    private static float sway(LivingEntity target) {
        return (float) (0.32 * Math.cos(target.tickCount * .48));
    }

    static void tick(ServerTickEvent.Post event) {
        if (!STAGGER.isEmpty()) STAGGER.entrySet().removeIf(entry -> {
            LivingEntity target = entry.getKey();
            if (target.isAlive() && entry.getValue() > target.level().getGameTime()) return false;
            release(target);
            return true;
        });
        if (!DAZE.isEmpty()) DAZE.entrySet().removeIf(entry -> {
            LivingEntity target = entry.getKey();
            if (!target.isAlive() || entry.getValue() <= target.level().getGameTime()) return true;
            if (target.tickCount % 4 == 0) {
                Vec3 point = target.getEyePosition().add(target.getLookAngle().yRot(sway(target)).scale(6));
                if (target instanceof Mob mob) mob.getLookControl().setLookAt(point.x, point.y, point.z, 35, 30);
                else target.lookAt(Anchor.EYES, point);
            }
            return false;
        });
    }
}
