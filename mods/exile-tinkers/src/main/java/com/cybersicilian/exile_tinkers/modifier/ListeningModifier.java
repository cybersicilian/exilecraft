package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Warden carapace's trait, Listening (the Warden's drop, Act 6, docs/bosses/09-warden.md § Drops; #3455): the plates
 * of the thing that hears. Sneak and stand still for {@value #STILL} ticks and everything within {@value #RANGE}
 * blocks that is hunting you glows through walls for {@value #GLOW} ticks, moving or not; hold still and it is told
 * again every {@value #STILL} ticks. The sculk bone's Echolocation lights what moves, whoever it is after, so an
 * ambusher that waits stays dark to it; Listening lights what has marked you, and nothing else does. Worn as plating
 * or maille, or carried as a tool's binding.
 */
public final class ListeningModifier extends NoLevelsModifier implements InventoryTickModifierHook {
    static final double RANGE = 16.0;
    static final int STILL = 20, GLOW = 60;
    private static final String SINCE = "exile_tinkers:listening_since", TOLD = "exile_tinkers:listening_told";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.INVENTORY_TICK);
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level level, LivingEntity holder,
            int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!isCorrectSlot || level.isClientSide) return;
        CompoundTag data = holder.getPersistentData();
        long now = level.getGameTime();
        if (!quiet(holder)) {
            data.remove(SINCE);
            return;
        }
        if (!data.contains(SINCE)) data.putLong(SINCE, now);
        // several pieces tick in one game tick: the game time, not a count, says when to listen, and only once
        if (due(now - data.getLong(SINCE)) && data.getLong(TOLD) != now) {
            data.putLong(TOLD, now);
            listen(holder);
        }
    }

    /** Sneaking and standing still. */
    static boolean quiet(LivingEntity holder) {
        return holder.isShiftKeyDown() && holder.onGround()
                && holder.getKnownMovement().horizontalDistanceSqr() < 1.0E-4;
    }

    /** Whether {@code held} ticks of stillness is a moment to listen: at {@link #STILL}, and every {@link #STILL} after. */
    static boolean due(long held) {
        return held >= STILL && held % STILL == 0;
    }

    /** Lights everything near that has {@code holder} as its target; how many. */
    static int listen(LivingEntity holder) {
        int heard = 0;
        for (Mob hunter : holder.level().getEntitiesOfClass(Mob.class, holder.getBoundingBox().inflate(RANGE),
                m -> m.isAlive() && m.getTarget() == holder)) {
            hunter.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW, 0, true, false, false));
            heard++;
        }
        return heard;
    }
}
