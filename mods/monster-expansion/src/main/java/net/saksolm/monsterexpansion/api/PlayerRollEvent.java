package net.saksolm.monsterexpansion.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The dodge roll, for other mods (Exilecraft port addition). Posted on {@code NeoForge.EVENT_BUS}, server side only.
 * Exile Compat uses it to make the roll the pack's one dodge: a full Adrenaline meter turns a roll into a burst, and
 * a hit the roll evades trains Dodging.
 */
public abstract class PlayerRollEvent extends PlayerEvent {
    protected PlayerRollEvent(ServerPlayer player) {
        super(player);
    }

    @Override
    public ServerPlayer getEntity() {
        return (ServerPlayer) super.getEntity();
    }

    /** A roll is about to start. Cancel it to refuse it; change its speed or invulnerability before it moves. */
    public static final class Start extends PlayerRollEvent implements ICancellableEvent {
        private double speed;
        private int iframeTicks;
        private float exhaustion;
        private final float baseExhaustion;

        public Start(ServerPlayer player, double speed, int iframeTicks, float exhaustion) {
            super(player);
            this.speed = speed;
            this.iframeTicks = iframeTicks;
            this.exhaustion = exhaustion;
            this.baseExhaustion = exhaustion;
        }

        /**
         * The roll's cost after listeners changed it, as a share of what it was posted with (1 = unchanged, 0 = free).
         * A listener that charges the roll in another currency reads this, then zeroes {@link #setExhaustion}.
         */
        public float costShare() { return baseExhaustion <= 0.0F ? 0.0F : exhaustion / baseExhaustion; }

        /** Food exhaustion the roll costs (upstream: 0.5). */
        public float exhaustion() { return exhaustion; }

        public void setExhaustion(float exhaustion) { this.exhaustion = Math.max(0.0F, exhaustion); }

        public double speed() { return speed; }

        public void setSpeed(double speed) { this.speed = speed; }

        /** Ticks from the roll's start during which incoming damage is cancelled (upstream: 3). */
        public int iframeTicks() { return iframeTicks; }

        public void setIframeTicks(int iframeTicks) { this.iframeTicks = Math.max(0, iframeTicks); }
    }

    /** Cancel only the attempted evasion. The underlying damage continues through the normal pipeline. */
    public static final class Attempt extends PlayerRollEvent implements ICancellableEvent {
        public final DamageSource source;
        public Attempt(ServerPlayer player, DamageSource source) {
            super(player);
            this.source=source;
        }
    }

    /** Damage that the roll's invulnerability cancelled. */
    public static final class Evaded extends PlayerRollEvent {
        private final DamageSource source;
        private final float amount;

        public Evaded(ServerPlayer player, DamageSource source) {
            this(player,source,0);
        }

        public Evaded(ServerPlayer player, DamageSource source, float amount) {
            super(player);
            this.source = source;
            this.amount = amount;
        }

        /** The incoming hit before mitigation. A notification without a measured hit carries no damage. */
        public float amount() { return amount; }

        public DamageSource source() { return source; }
    }
}
