package com.cybersicilian.exile_legends.wanderers;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The wanderers' breaths and touches, each a verb rather than raw damage: searing sets you alight, choking smoke
 * blinds and slows, freezing stiffens you, rust eats your armor's durability, and ringing leaves you reeling.
 * Ability ids come from data (legends/wanderers/tables.json); an id this class does not know does nothing.
 */
final class WandererAbilities {
    private WandererAbilities() {}

    /** A breath: a cone in front of the wanderer, everyone in it. */
    static void breathe(WandererGen.Ability ability, ServerLevel level, WandererEntity from, LivingEntity at) {
        Vec3 dir = at.position().subtract(from.position()).normalize();
        Vec3 mid = from.getEyePosition().add(dir.scale(3));
        level.sendParticles(particle(ability.id()), mid.x, mid.y, mid.z, 40, 1.2, 0.6, 1.2, 0.02);
        level.playSound(null, from.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0F, 0.6F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(mid, mid).inflate(2.5), e -> e != from)) {
            apply(ability, level, from, e);
        }
    }

    static void apply(WandererGen.Ability ability, ServerLevel level, WandererEntity from, LivingEntity to) {
        switch (ability.id()) {
            case "searing" -> to.setRemainingFireTicks(Math.max(to.getRemainingFireTicks(), 100));
            case "choking_smoke" -> {
                to.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80), from);
                to.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1), from);
            }
            case "freezing" -> {
                to.setTicksFrozen(Math.max(to.getTicksFrozen(), to.getTicksRequiredToFreeze() + 120));
                to.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 0), from);
            }
            case "rust" -> {
                for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    ItemStack armor = to.getItemBySlot(slot);
                    if (!armor.isEmpty() && armor.isDamageableItem()) armor.hurtAndBreak(6, to, slot);
                }
                level.sendParticles(ParticleTypes.WAX_OFF, to.getX(), to.getY() + 1, to.getZ(), 12, 0.4, 0.6, 0.4, 0.05);
            }
            case "ringing" -> {
                to.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 140), from);
                to.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 140, 1), from);
                level.playSound(null, to.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.2F, 0.5F);
                if (to instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("exile_legends.wanderer.ringing"), true);
            }
            default -> { }
        }
    }

    private static ParticleOptions particle(String id) {
        return switch (id) {
            case "searing" -> ParticleTypes.FLAME;
            case "choking_smoke" -> ParticleTypes.LARGE_SMOKE;
            case "freezing" -> ParticleTypes.SNOWFLAKE;
            default -> ParticleTypes.ASH;
        };
    }
}
