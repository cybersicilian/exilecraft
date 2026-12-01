package com.cybersicilian.exile_tinkers.classtools;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ConditionalStatModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

/**
 * The sling's born trait (#542): hold use to whirl it, let go to loose a stone ({@code #exile_tinkers:sling_stones})
 * from the ammo slot, else the bag. The longer the whirl (up to the sling's draw time), the harder and farther it
 * flies; the stone is a {@link SlingStone}, a shot, so Archery trains from Act 0.
 */
public final class SlingingModifier extends NoLevelsModifier implements GeneralInteractionModifierHook {
    /** Stone speed at full charge per point of the sling's velocity stat. */
    static final float SPEED = 1.6F;
    /** Less than this much charge and nothing is loosed. */
    static final float MIN_CHARGE = 0.2F;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.GENERAL_INTERACT);
    }

    @Override
    public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand,
                                       InteractionSource source) {
        if (source != InteractionSource.RIGHT_CLICK || tool.isBroken()
                || (!player.getAbilities().instabuild && stone(player).isEmpty())) {
            return InteractionResult.PASS;
        }
        GeneralInteractionModifierHook.startUsingWithDrawtime(tool, modifier.getId(), player, hand, 1.0F);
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
    public void onStoppedUsing(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player) || player.level().isClientSide) {
            return;
        }
        float charge = GeneralInteractionModifierHook.getToolCharge(tool, getUseDuration(tool, modifier) - timeLeft);
        ItemStack ammo = stone(player);
        if (charge < MIN_CHARGE || (ammo.isEmpty() && !player.getAbilities().instabuild)) {
            return;
        }
        ItemStack loosed = ammo.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.COBBLESTONE) : ammo.copyWithCount(1);
        float damage = ConditionalStatModifierHook.getModifiedStat(tool, player, ToolStats.PROJECTILE_DAMAGE) * charge;
        float velocity = ConditionalStatModifierHook.getModifiedStat(tool, player, ToolStats.VELOCITY) * SPEED * charge;
        float spread = Math.max(0.0F, 4.0F * (1.0F - ConditionalStatModifierHook.getModifiedStat(tool, player, ToolStats.ACCURACY)));
        SlingStone shot = new SlingStone(player.level(), player, loosed, damage);
        shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, velocity, spread);
        player.level().addFreshEntity(shot);
        if (!player.getAbilities().instabuild) {
            ammo.shrink(1);
        }
        ToolDamageUtil.damageAnimated(tool, 1, player, player.getUsedItemHand());
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITCH_THROW,
                SoundSource.PLAYERS, 0.8F, 0.6F + 0.4F * charge);
    }

    /** The stone a sling would loose: the ammo slot's first, else the bag's; empty when there is none. */
    static ItemStack stone(Player player) {
        ItemStack slot = AmmoSlots.find(player, Ammo.Kind.ARROWS, s -> s.is(ClassTools.SLING_STONES));
        if (!slot.isEmpty()) {
            return slot;
        }
        for (ItemStack s : player.getInventory().items) {
            if (!s.isEmpty() && s.is(ClassTools.SLING_STONES)) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }
}
