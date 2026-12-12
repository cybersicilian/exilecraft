package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.DamageBlockModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Gorgon's Glare: the Gorgon Eye set into a helmet or Aegis-style shield (defense slot). When a nearby attacker
 * strikes the wearer while within 6 blocks, the eye flashes once every {@link #COOLDOWN} ticks, turning the blow aside
 * with a crack of marble and locking the attacker stone-stiff for {@link #PETRIFY_TICKS} ticks.
 */
public final class GorgonsGlareModifier extends NoLevelsModifier implements DamageBlockModifierHook {
    public static final int COOLDOWN = 320;
    public static final int PETRIFY_TICKS = 45;
    private static final String GLARED_AT = "exile_tinkers:gorgons_glare_at";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.DAMAGE_BLOCK);
    }

    @Override
    public boolean isDamageBlocked(IToolStackView tool, ModifierEntry modifier, EquipmentContext context,
                                   EquipmentSlot slot, DamageSource source, float amount) {
        LivingEntity wearer = context.getEntity();
        if (amount <= 0 || !(source.getEntity() instanceof LivingEntity attacker) || attacker == wearer
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || wearer.distanceToSqr(attacker) > 36.0) {
            return false;
        }
        long now = wearer.level().getGameTime();
        var data = wearer.getPersistentData();
        if (data.contains(GLARED_AT) && now - data.getLong(GLARED_AT) < COOLDOWN) {
            return false;
        }
        data.putLong(GLARED_AT, now);
        attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PETRIFY_TICKS, 5, false, true, true));
        attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, PETRIFY_TICKS, 0, false, false, true));
        attacker.setDeltaMovement(0.0, Math.min(attacker.getDeltaMovement().y, 0.0), 0.0);
        attacker.hurtMarked = true;
        wearer.level().playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.CALCITE_PLACE,
                wearer.getSoundSource(), 1.0F, 0.7F);
        return true;
    }
}
