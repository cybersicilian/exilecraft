package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * Hushed, the echo shard's verb (Act 6, #1073): sculk, the Warden and every other vibration listener can't hear you.
 * One modifier for tools and armour, set with echo shards at the worktable. On the weapon in your main hand, the hits
 * and kills it makes send no vibration; on any armour piece you wear, your footsteps and landings send none. The
 * modifier itself is data ({@code tinkering/modifiers/hushed.json}, no modules); this class cancels the game events.
 */
public final class Hushed {
    public static final ModifierId HUSHED = new ModifierId(ExileTinkers.id("hushed"));
    private static final String STRUCK = "exile_tinkers:hushed_struck";

    private Hushed() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Hushed::onDamage);
        NeoForge.EVENT_BUS.addListener(Hushed::onGameEvent);
    }

    static boolean hushed(ItemStack stack) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, HUSHED) > 0;
    }

    /** Whether any worn armour piece is hushed. */
    static boolean quietFeet(LivingEntity entity) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && hushed(entity.getItemBySlot(slot))) return true;
        }
        return false;
    }

    /**
     * A hit from a hushed weapon marks its target, so the damage and death events it raises this tick stay silent.
     * Marked as the damage lands ({@code LivingDamageEvent.Pre}, just before the wound's game event), not as it comes
     * in: a cancelable incoming event another listener cancels skips this one, and the wound was heard (#2920).
     */
    static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker && hushed(attacker.getMainHandItem())) {
            event.getEntity().getPersistentData().putLong(STRUCK, event.getEntity().level().getGameTime());
        }
    }

    static void onGameEvent(VanillaGameEvent event) {
        if (!(event.getCause() instanceof LivingEntity cause)) {
            return;
        }
        Holder<GameEvent> what = event.getVanillaEvent();
        boolean step = what.is(GameEvent.STEP.key()) || what.is(GameEvent.HIT_GROUND.key());
        boolean wound = what.is(GameEvent.ENTITY_DAMAGE.key()) || what.is(GameEvent.ENTITY_DIE.key());
        boolean quiet = wound && (struckQuietly(cause) || hushed(cause.getMainHandItem()));
        if (step && quietFeet(cause) || quiet) {
            event.setCanceled(true);
        }
    }

    private static boolean struckQuietly(LivingEntity victim) {
        return victim.getPersistentData().contains(STRUCK)
                && victim.level().getGameTime() - victim.getPersistentData().getLong(STRUCK) <= 1;
    }
}
