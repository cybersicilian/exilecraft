package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Tail Lamp, the Hundredcar's Dissonant-only drop (#3078; docs/bosses/30-hundredcar.md § Resonance modes), set in a
 * helmet: foes within {@value #RANGE} blocks at a quarter of their health or less glow. The end-of-train lamp, for
 * whatever is nearly done. The glow is the game's own outline, so the wearer's company sees it too.
 */
public final class TailLampModifier extends NoLevelsModifier {
    static final int RANGE = 24, EVERY = 10, GLOW_TICKS = 25;
    static final float NEARLY_DONE = 0.25F;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TailLampModifier::onTick);
    }

    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || player.tickCount % EVERY != 0) return;
        if (!Worn.has(player.getItemBySlot(EquipmentSlot.HEAD), TinkersModifiers.TAIL_LAMP)) return;
        for (LivingEntity foe : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(RANGE), e -> e instanceof Enemy && e.isAlive())) {
            if (nearlyDone(foe.getHealth(), foe.getMaxHealth())) {
                foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0, true, false, false));
            }
        }
    }

    /** Whether a foe with {@code health} of {@code max} is at a quarter or less. */
    static boolean nearlyDone(float health, float max) {
        return max > 0.0F && health > 0.0F && health <= max * NEARLY_DONE;
    }
}
