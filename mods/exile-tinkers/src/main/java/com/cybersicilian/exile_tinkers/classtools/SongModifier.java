package com.cybersicilian.exile_tinkers.classtools;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The Lute's born trait (#542): a held song. While you keep playing, everyone in earshot ({@link #RANGE} blocks)
 * mends (Regeneration, renewed each bar); stop and it fades within {@link #LINGER_TICKS}. Held songs are the lute's
 * shape, calls the horn's ({@link CallModifier}). A bar is {@link #BAR_TICKS}; each trains Performance by the audience.
 */
public final class SongModifier extends NoLevelsModifier implements GeneralInteractionModifierHook {
    static final double RANGE = 12.0;
    static final int BAR_TICKS = 20;
    static final int LINGER_TICKS = 60;
    /** Bars per point of wear. */
    static final int BARS_PER_WEAR = 5;
    /** A pentatonic scale, as note block pitches, so any run of notes sounds like a tune. */
    private static final float[] SCALE = {0.5F, 0.561F, 0.63F, 0.749F, 0.841F, 1.0F, 1.122F, 1.26F, 1.498F, 1.682F};

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.GENERAL_INTERACT);
    }

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand,
                                       InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK || tool.isBroken()) {
            return InteractionResult.PASS;
        }
        GeneralInteractionModifierHook.startUsing(tool, modifier.getId(), player, hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(IToolStackView tool, ModifierEntry modifier) {
        return 72000;
    }

    @Override
    public UseAnim getUseAction(IToolStackView tool, ModifierEntry modifier) {
        return UseAnim.TOOT_HORN;
    }

    @Override
    public void onUsingTick(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player) || player.level().isClientSide) {
            return;
        }
        int played = getUseDuration(tool, modifier) - timeLeft;
        if (played % 5 == 0) {
            float pitch = SCALE[player.getRandom().nextInt(SCALE.length)];
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_GUITAR.value(),
                    SoundSource.PLAYERS, 1.2F, pitch);
        }
        if (played > 0 && played % BAR_TICKS == 0) {
            Earshot.play(player, RANGE, MobEffects.REGENERATION, LINGER_TICKS, true, 1.0);
            if (played % (BAR_TICKS * BARS_PER_WEAR) == 0) {
                ToolDamageUtil.damageAnimated(tool, 1, player, player.getUsedItemHand());
            }
        }
    }
}
