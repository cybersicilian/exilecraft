package com.cybersicilian.exile_tinkers.classtools;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

/**
 * The flail's born trait (#2488): hold use to whirl the head round you on its chain. After a wind-up, each turn of the
 * chain strikes every foe in a ring about you, and the turns gather momentum: the first lands at {@link #START} of a
 * full blow, each after it {@link #STEP} more, up to a full blow. You walk slowly while you whirl (an item in use), so
 * it is a verb for being surrounded, not for chasing: no other tool hits all round you, or hits harder the longer it
 * keeps going. Let go and the chain stops.
 */
public final class WhirlingModifier extends NoLevelsModifier implements GeneralInteractionModifierHook {
    /** Ticks of winding before the first turn lands. */
    static final int WIND_UP = 10;
    /** How far the head reaches from you, in blocks. */
    static final double RADIUS = 3.0;
    static final float START = 0.4F;
    static final float STEP = 0.15F;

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
        return UseAnim.SPEAR;
    }

    @Override
    public void onUsingTick(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int timeLeft) {
        if (entity.level().isClientSide || tool.isBroken()) {
            return;
        }
        int turn = turn(getUseDuration(tool, modifier) - timeLeft, period(tool.getStats().get(ToolStats.ATTACK_SPEED)));
        if (turn >= 0) {
            strike(tool, entity, entity.getUsedItemHand(), momentum(turn));
        }
    }

    /** Ticks per turn of the chain: a faster head turns faster, between 6 and 20 ticks. */
    static int period(float attackSpeed) {
        return Math.max(6, Math.min(20, Math.round(10.0F / Math.max(0.1F, attackSpeed))));
    }

    /** The turn that lands on tick {@code used} of the whirl, counting from 0; -1 on a tick no turn lands. */
    static int turn(int used, int period) {
        int since = used - WIND_UP;
        return since >= 0 && since % period == 0 ? since / period : -1;
    }

    /** How much of a full blow turn {@code turn} lands. */
    static float momentum(int turn) {
        return Math.min(1.0F, START + STEP * turn);
    }

    /**
     * The attack cooldown that lands {@code momentum} of a full blow (#2622). A melee hit scales its damage by
     * 0.2 + 0.8 x cooldown squared, so passing the momentum itself as the cooldown landed the first turn at about a
     * third of a blow where the trait says two fifths. This is that curve turned round.
     */
    static float cooldownFor(float momentum) {
        return (float) Math.sqrt(Math.max(0.0F, Math.min(1.0F, momentum) - 0.2F) / 0.8F);
    }

    /** One turn of the chain: strikes every foe within {@link #RADIUS} of the wielder; returns how many it struck. */
    static int strike(IToolStackView tool, LivingEntity wielder, InteractionHand hand, float momentum) {
        int struck = 0;
        for (LivingEntity foe : wielder.level().getEntitiesOfClass(LivingEntity.class,
                wielder.getBoundingBox().inflate(RADIUS), e -> foe(wielder, e))) {
            float cooldown = cooldownFor(momentum);
            if (ToolAttackUtil.attackEntity(tool, wielder, hand, foe, () -> cooldown, true)) {
                struck++;
            }
        }
        wielder.level().playSound(null, wielder.getX(), wielder.getY(), wielder.getZ(), SoundEvents.CHAIN_HIT,
                SoundSource.PLAYERS, 0.6F + 0.4F * momentum, 0.7F + 0.5F * momentum);
        return struck;
    }

    /** A thing the head may strike: alive, in reach, not the wielder, not an ally, not the wielder's own creature. */
    static boolean foe(LivingEntity wielder, LivingEntity e) {
        return e != wielder && e.isAlive() && !e.isAlliedTo(wielder) && e.distanceToSqr(wielder) <= RADIUS * RADIUS
                && !(e instanceof OwnableEntity owned && wielder.getUUID().equals(owned.getOwnerUUID()))
                && ToolAttackUtil.isAttackable(wielder, e);
    }
}
