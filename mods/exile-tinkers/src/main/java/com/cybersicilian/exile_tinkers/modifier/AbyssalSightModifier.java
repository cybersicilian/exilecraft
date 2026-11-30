package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.tags.FluidTags;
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
 * Abyssal Sight, abyssal amethyst's verb (Aquamirae's Maze Mother, Act 4, #347): "a fragment of the light that dwells
 * in the abyss" set in a helmet. While the wearer's head is under water they see as by day (night vision that lasts as
 * long as they stay under, gone a few seconds after they surface). Respiration keeps you breathing and Aqua Affinity
 * digging; this lets you see the Ice Maze's dark water. Helmets only.
 */
public final class AbyssalSightModifier extends NoLevelsModifier implements InventoryTickModifierHook {
    /** Night vision given each check; above vanilla's 200-tick flicker, so the view stays steady. */
    static final int SIGHT = 260;
    static final int CHECK = 20;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.INVENTORY_TICK);
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level level, LivingEntity holder,
            int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (isCorrectSlot && !level.isClientSide && holder.tickCount % CHECK == 0) {
            see(holder);
        }
    }

    /** Refreshes the sight of a wearer whose eyes are under water; whether it did. */
    static boolean see(LivingEntity holder) {
        if (!holder.isEyeInFluid(FluidTags.WATER)) {
            return false;
        }
        MobEffectInstance now = holder.getEffect(MobEffects.NIGHT_VISION);
        if (now != null && !now.endsWithin(SIGHT - CHECK * 2)) {
            return true; // still plenty left
        }
        holder.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SIGHT, 0, true, false, true));
        return true;
    }
}
