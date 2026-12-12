package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Schiller Sight: Larvikite Core's verb on a helmet (Terraria Granite Golem's Night Vision Helmet carried on as a
 * Tinkers modifier). While the wearer is deep underground below y 40 out of sky light and in dim cave shadow, they see
 * clearly in the dark without vanilla's flicker.
 */
public final class SchillerSightModifier extends NoLevelsModifier implements InventoryTickModifierHook {
    static final int SIGHT = 260;
    static final int CHECK = 20;
    static final int MAX_Y = 40;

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

    public static boolean see(LivingEntity holder) {
        Level level = holder.level();
        BlockPos eye = BlockPos.containing(holder.getEyePosition());
        if (eye.getY() >= MAX_Y || level.getBrightness(LightLayer.SKY, eye) > 0
                || level.getBrightness(LightLayer.BLOCK, eye) > 9) {
            return false;
        }
        MobEffectInstance now = holder.getEffect(MobEffects.NIGHT_VISION);
        if (now != null && !now.endsWithin(SIGHT - CHECK * 2)) {
            return true;
        }
        holder.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SIGHT, 0, true, false, true));
        return true;
    }
}
