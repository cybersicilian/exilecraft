package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Echolocation, the sculk bone's verb (Deeper and Darker's Shattered, Act 6, #347): the Shattered are blind and hunt by
 * what they hear, and a helmet set with their bone hears the same way. Every second, each creature within
 * {@value #RANGE} blocks of the wearer that is moving, and not sneaking, glows for a moment, through walls. Still,
 * sneaking and Hushed creatures make no sound and stay dark, so Hushed is its counter. Helmets only.
 */
public final class EcholocationModifier extends NoLevelsModifier implements InventoryTickModifierHook {
    static final double RANGE = 16.0;
    static final int CHECK = 20;
    /** How long a heard creature glows: a little over one check, so a moving one stays lit. */
    static final int GLOW = 30;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.INVENTORY_TICK);
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level level, LivingEntity holder,
            int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (isCorrectSlot && !level.isClientSide && holder.tickCount % CHECK == 0) {
            listen(holder);
        }
    }

    /** Lights every creature the wearer can hear; how many. */
    static int listen(LivingEntity holder) {
        int heard = 0;
        for (LivingEntity other : holder.level().getEntitiesOfClass(LivingEntity.class, holder.getBoundingBox().inflate(RANGE),
                e -> e != holder && e.isAlive() && audible(e))) {
            other.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW, 0, true, false, false));
            heard++;
        }
        return heard;
    }

    /** Whether a creature makes a sound to hear: it moves, and isn't sneaking or Hushed. */
    static boolean audible(LivingEntity e) {
        boolean moving = e.getKnownMovement().horizontalDistanceSqr() > 1.0E-4 || !e.onGround();
        return moving && !e.isSteppingCarefully() && !Hushed.quietFeet(e);
    }
}
