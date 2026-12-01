package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Tide Lunge, the kelpweave blade prefab's born trait (Hexalia, #1497). Wet, in water or rain, use the blade to lunge
 * along your look in a riptide spin that hurts what it passes; it costs a point of durability and rests a second. Held
 * while wet, the blade mends a point every two seconds.
 */
public final class TideLungeModifier extends NoLevelsModifier
        implements GeneralInteractionModifierHook, InventoryTickModifierHook {
    static final double SPEED = 1.8;
    static final int SPIN_TICKS = 20;
    static final float SPIN_DAMAGE = 8.0F;
    static final int REST_TICKS = 20;
    static final int MEND_EVERY = 40;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.GENERAL_INTERACT, ModifierHooks.INVENTORY_TICK);
    }

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand,
            InteractionSource source) {
        ItemStack stack = player.getItemInHand(hand);
        if (source != InteractionSource.RIGHT_CLICK || tool.isBroken() || !player.isInWaterOrRain()
                || player.getCooldowns().isOnCooldown(stack.getItem())) {
            return InteractionResult.PASS;
        }
        Vec3 look = player.getLookAngle().normalize();
        player.push(look.x * SPEED, look.y * SPEED + (player.onGround() ? 0.4 : 0), look.z * SPEED);
        player.hurtMarked = true;
        player.startAutoSpinAttack(SPIN_TICKS, SPIN_DAMAGE, stack);
        Level level = player.level();
        level.playSound(null, player, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        player.getCooldowns().addCooldown(stack.getItem(), REST_TICKS);
        if (!level.isClientSide) {
            ToolDamageUtil.damageAnimated(tool, 1, player, hand);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level level, LivingEntity holder,
            int slot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!level.isClientSide && isCorrectSlot && holder.isInWaterOrRain() && tool.getDamage() > 0
                && level.getGameTime() % MEND_EVERY == 0) {
            ToolDamageUtil.repair(tool, 1);
        }
    }
}
