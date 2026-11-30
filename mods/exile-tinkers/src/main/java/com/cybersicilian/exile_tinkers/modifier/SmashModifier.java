package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The warhammer's trait: a hit landed while falling at least {@value #MIN_FALL} blocks is a smash. It adds damage
 * per block fallen (capped), cancels the attacker's fall damage, and shoves everything standing near the target.
 * Fall is the only input: no attribute scaling, so the verb is "drop on them", not "stack numbers".
 */
public final class SmashModifier extends NoLevelsModifier implements MeleeDamageModifierHook, MeleeHitModifierHook {
    static final float MIN_FALL = 1.5F;
    static final float DAMAGE_PER_BLOCK = 1.5F;
    static final float MAX_BONUS = 15F;
    static final double MAX_RADIUS = 4.0;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MELEE_HIT);
    }

    /** Blocks fallen so far, or 0 when the attacker is standing. */
    static float fall(LivingEntity attacker) {
        return attacker.onGround() ? 0F : attacker.fallDistance;
    }

    static float bonus(float fall) {
        return fall < MIN_FALL ? 0F : Math.min(MAX_BONUS, fall * DAMAGE_PER_BLOCK);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage, float damage) {
        return damage + bonus(fall(context.getAttacker()));
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity attacker = context.getAttacker();
        float fall = fall(attacker);
        if (fall < MIN_FALL) {
            return;
        }
        attacker.resetFallDistance();
        Entity target = context.getTarget();
        Level level = attacker.level();
        double radius = Math.min(MAX_RADIUS, 2.0 + fall * 0.25);
        Vec3 centre = target.position();
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != attacker && e != target && e.isAlive() && !e.isAlliedTo(attacker))) {
            Vec3 away = other.position().subtract(centre);
            double distance = away.horizontalDistance();
            double strength = 0.7 * (1.0 - distance / (radius + 1.0));
            if (strength <= 0) {
                continue;
            }
            Vec3 direction = distance < 1.0E-3 ? Vec3.ZERO : new Vec3(away.x, 0, away.z).normalize();
            other.push(direction.x * strength, 0.3, direction.z * strength);
            other.hurtMarked = true;
        }
        level.playSound(null, centre.x, centre.y, centre.z, fall >= 5 ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        if (level instanceof ServerLevel server) {
            BlockState below = level.getBlockState(target.blockPosition().below());
            if (!below.isAir()) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), centre.x, centre.y + 0.1, centre.z,
                        (int) (10 * radius), radius * 0.4, 0.1, radius * 0.4, 0.1);
            }
        }
    }
}
