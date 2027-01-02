package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/**
 * Where part health is stored (Design tab: redundancy table, Health: First Aid New, no second health mod). The pack
 * runs {@code compat.FirstAidBackend}; without First Aid the body is inert and hurts fall back to vanilla damage.
 */
public interface BodyBackend {
    /** Whether part health exists at all. */
    boolean present();

    /** The six parts read from the store, or null when there is none. */
    BodyHealth read(ServerPlayer player);

    /** Takes health from one part; kills the player when that part is fatal and reaches zero. */
    void damage(ServerPlayer player, BodyPart part, float amount, DamageSource source);

    /** Finish an already decided death once, outside the incoming damage and totem pipeline. */
    default void finishDeath(ServerPlayer player, DamageSource source) {
        player.setHealth(0);
        player.die(source);
    }

    /** Heals one part; returns what was healed. */
    float heal(ServerPlayer player, BodyPart part, float amount);

    /** Sets a part's maximum (Vitality). */
    void setMax(ServerPlayer player, BodyPart part, int max);

    /** What a brew does to pain and shock (#1796): Core's draughts and flasks in place of First Aid's own medicines. */
    enum Medicine {
        /** Dulls pain after a short wait (First Aid's painkillers). */
        PAINKILLER,
        /** Numbs pain fully for longer (First Aid's morphine). */
        MORPHINE,
        /** The adrenaline push: absorption, regeneration, pain held off (First Aid's adrenaline injector). */
        ADRENALINE
    }

    /** Gives {@code medicine} to the store's pain state; false when the store keeps none. */
    default boolean medicate(ServerPlayer player, Medicine medicine) { return false; }

    default boolean cool(ServerPlayer player) { return false; }

    /** A live recovery window. Callers must recheck this on the finishing input. */
    default boolean downed(ServerPlayer player) { return false; }

    default boolean revive(ServerPlayer player) { return false; }

    /** The store without part health: hurts become plain vanilla damage. */
    BodyBackend NONE = new BodyBackend() {
        @Override public boolean present() { return false; }
        @Override public BodyHealth read(ServerPlayer player) { return null; }
        @Override public void damage(ServerPlayer player, BodyPart part, float amount, DamageSource source) {
            player.hurt(source, amount);
        }
        @Override public float heal(ServerPlayer player, BodyPart part, float amount) {
            player.heal(amount);
            return amount;
        }
        @Override public void setMax(ServerPlayer player, BodyPart part, int max) {}
    };
}
