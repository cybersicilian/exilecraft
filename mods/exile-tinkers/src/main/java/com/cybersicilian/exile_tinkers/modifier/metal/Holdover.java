package com.cybersicilian.exile_tinkers.modifier.metal;

import com.cybersicilian.exile.rules.gear.MetalVerbs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Sky steel's trait, Holdover (Act 8, #3511): sky steel is MEGA's cell alloy, the housing that holds more than it
 * should (storage ledger, megacells:sky_steel_*), and a sky steel edge holds a blow the same way. What a killing blow
 * did not need (its damage past the foe's last health, never more than the foe's whole health) stays in the tool for
 * {@link MetalVerbs#HOLD_TICKS} ticks and lands with the wielder's next blow from a Holdover tool. One blow is held at
 * a time: a second kill keeps the larger.
 *
 * <p>Not Afterring (the same foe struck again a moment later), Resonant (a second strike bought with mana) or
 * Broadhead (shards burst by the next hit on the same foe): those pay a hit twice; this one loses nothing between
 * foes. The modifier is data with no modules ({@code tinkering/modifiers/holdover.json}); this class is its work.
 */
public final class Holdover {
    private static final String HELD = "exile_tinkers:holdover";
    private static final String UNTIL = "exile_tinkers:holdover_until";

    private Holdover() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Holdover::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(Holdover::onDamage);
    }

    /** The wielder of a Holdover tool landing {@code source} as a blow of their own hand, or null. */
    private static LivingEntity wielder(DamageSource source) {
        return source.getEntity() instanceof LivingEntity striker && source.getDirectEntity() == striker
                && MetalTraits.on(striker.getMainHandItem(), MetalTraits.HOLDOVER) ? striker : null;
    }

    /** What {@code wielder} still holds over, in damage. */
    static float held(LivingEntity wielder) {
        CompoundTag data = wielder.getPersistentData();
        return MetalVerbs.holds(wielder.level().getGameTime(), data.getLong(UNTIL)) ? data.getFloat(HELD) : 0.0F;
    }

    /** Holds {@code amount} over for {@code wielder}'s next blow, unless more is held already. */
    static void hold(LivingEntity wielder, float amount) {
        if (amount <= held(wielder)) return;
        wielder.getPersistentData().putFloat(HELD, amount);
        wielder.getPersistentData().putLong(UNTIL, wielder.level().getGameTime() + MetalVerbs.HOLD_TICKS);
    }

    private static void spend(LivingEntity wielder) {
        wielder.getPersistentData().remove(HELD);
        wielder.getPersistentData().remove(UNTIL);
    }

    /** The next blow lands with what was held. */
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || event.getAmount() <= 0.0F) return;
        LivingEntity wielder = wielder(event.getSource());
        if (wielder == null || wielder == target) return;
        float held = held(wielder);
        if (held <= 0.0F) return;
        spend(wielder);
        event.setAmount(event.getAmount() + held);
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.9F, 0.8F);
    }

    /** A killing blow leaves its surplus in the tool. Read as the wound lands, after armour and every other cut. */
    static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) return;
        LivingEntity wielder = wielder(event.getSource());
        if (wielder == null || wielder == target) return;
        float over = MetalVerbs.heldOver(event.getNewDamage(), target.getHealth(), target.getMaxHealth());
        if (over <= 0.0F) return;
        hold(wielder, over);
        wielder.level().playSound(null, wielder.getX(), wielder.getY(), wielder.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.4F);
    }
}
