package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Piping, the Thrummother's Dissonant drop (docs/bosses/04-thrummother.md § Resonance modes, #2651): the queen's pipe
 * that stills the hive. When the wearer drops below {@link #LOW} of their health, every hostile mob that isn't a boss
 * within {@value #RANGE} blocks freezes for {@value #FREEZE} ticks; then it waits {@value #COOLDOWN} ticks. Helmets
 * only. It fires on the crossing, so a wearer who stays low doesn't pipe again when the wait ends; they must climb
 * back over a quarter and fall again.
 */
public final class PipingModifier extends NoLevelsModifier implements InventoryTickModifierHook {
    static final float LOW = 0.25F;
    static final double RANGE = 8.0;
    static final int FREEZE = 40, COOLDOWN = 1200;
    private static final String PIPED_AT = "exile_tinkers:piping_at", WAS_LOW = "exile_tinkers:piping_low";

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.INVENTORY_TICK);
    }

    @Override
    public void onInventoryTick(IToolStackView tool, ModifierEntry modifier, Level level, LivingEntity holder,
            int itemSlot, boolean isSelected, boolean isCorrectSlot, ItemStack stack) {
        if (!isCorrectSlot || level.isClientSide || tool.isBroken()) return;
        var data = holder.getPersistentData();
        boolean low = holder.getHealth() < holder.getMaxHealth() * LOW, was = data.getBoolean(WAS_LOW);
        data.putBoolean(WAS_LOW, low);
        if (!low || was) return;
        long now = level.getGameTime();
        if (data.contains(PIPED_AT) && now - data.getLong(PIPED_AT) < COOLDOWN) return;
        data.putLong(PIPED_AT, now);
        pipe(holder);
    }

    /** Freezes the hostile non-boss mobs round {@code holder}; how many. */
    static int pipe(LivingEntity holder) {
        Level level = holder.level();
        level.playSound(null, holder.getX(), holder.getY(), holder.getZ(), SoundEvents.NOTE_BLOCK_FLUTE.value(),
                SoundSource.PLAYERS, 1.5F, 1.8F);
        int frozen = 0;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, holder.getBoundingBox().inflate(RANGE), m -> m.isAlive()
                && m instanceof Enemy && !m.getType().is(Tags.EntityTypes.BOSSES) && m.distanceTo(holder) <= RANGE)) {
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FREEZE, 9), holder);
            mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, FREEZE, 9), holder);
            mob.getNavigation().stop();
            frozen++;
        }
        return frozen;
    }
}
