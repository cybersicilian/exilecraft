package com.cybersicilian.exile_tinkers.classtools;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.phys.AABB;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The whip's born trait (#542): the crack marks a foe for your constructs. Every mob you own (any
 * {@link OwnableEntity}: Modular Golems' constructs, tamed beasts) within {@link #CALL_RANGE} blocks turns on it, and it
 * glows for {@link #MARK_TICKS} so you see what they are after. Summoning's whip marks (#629) build on this.
 */
public final class MarkingModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final double CALL_RANGE = 24.0;
    static final int MARK_TICKS = 100;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        LivingEntity whipper = context.getAttacker();
        if (target == null || !target.isAlive() || target.level().isClientSide || context.isExtraAttack()) {
            return;
        }
        int called = mark(whipper, target);
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK_TICKS, 0, false, false), whipper);
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.LEASH_KNOT_BREAK,
                SoundSource.PLAYERS, 0.8F, called > 0 ? 1.6F : 1.2F);
    }

    /** Sets every mob {@code owner} owns nearby on {@code target}; returns how many turned. */
    static int mark(LivingEntity owner, LivingEntity target) {
        AABB around = owner.getBoundingBox().inflate(CALL_RANGE);
        int n = 0;
        for (Mob mob : owner.level().getEntitiesOfClass(Mob.class, around,
                m -> m instanceof OwnableEntity own && own.getOwner() == owner && m != target)) {
            mob.setTarget(target);
            n++;
        }
        return n;
    }
}
