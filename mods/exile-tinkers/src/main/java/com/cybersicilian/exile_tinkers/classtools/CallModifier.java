package com.cybersicilian.exile_tinkers.classtools;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The Brass horn's born trait (#542): a call. One blast rallies everyone in earshot ({@link #RANGE} blocks): Strength
 * for {@link #RALLY_TICKS}. Then the horn rests for {@link #COOLDOWN_TICKS}. Calls are the horn's song shape; the lute
 * holds songs ({@link SongModifier}). Trains Performance by the audience ({@link Earshot}).
 */
public final class CallModifier extends NoLevelsModifier implements GeneralInteractionModifierHook {
    static final double RANGE = 16.0;
    static final int RALLY_TICKS = 200;
    static final int COOLDOWN_TICKS = 600;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.GENERAL_INTERACT);
    }

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand,
                                       InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK || tool.isBroken()
                || player.getCooldowns().isOnCooldown(player.getItemInHand(hand).getItem())) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide) {
            Earshot.play(player, RANGE, MobEffects.DAMAGE_BOOST, RALLY_TICKS, false, 3.0);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0), SoundSource.PLAYERS, 4.0F, 1.0F);
            ToolDamageUtil.damageAnimated(tool, 1, player, hand);
        }
        player.getCooldowns().addCooldown(player.getItemInHand(hand).getItem(), COOLDOWN_TICKS);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }
}
