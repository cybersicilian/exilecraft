package com.cybersicilian.exile_frontier.boss.selenarch;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Terminator (docs/bosses/26-selenarch.md § Phase 2): from the Wane on, the Moon's light line lies across the Shelf
 * and every so often sweeps to a new place over {@link #SWEEP} ticks, drawn on the floor as it goes. On the shadow side
 * it is cold: frost creeps over you (slowed, never frozen to damage) and you heal at {@link #SHADE_HEAL}. On the lit
 * side it is warm, and the ram glows where it stands in the light. It fights from the shadow side if it can
 * ({@link #shade}). The danger is the climate alone: the line itself deals no damage.
 *
 * <p>The line is a bearing (its lit side's normal) and an offset from the Shelf's centre; a point is lit when it lies
 * past the offset along the normal. Each sweep comes in from the Shelf's edge on a new bearing and stops somewhere
 * across its middle, then holds {@link #HOLD} ticks.
 */
final class SelenarchTerminator {
    static final int SWEEP = 80, HOLD = 400, EFFECT_EVERY = 10;
    /** Frost kept on a player in the shade: under the 140 ticks at which freezing hurts. */
    static final int FROST = 120;
    /** The share of healing a player in the shade gets. */
    static final float SHADE_HEAL = 0.5F;
    /** How far across the middle a sweep may stop, as a share of the Shelf's radius; how far it steps into the shade. */
    static final double STOP = 0.4, INTO_SHADE = 3.0;
    static final DustParticleOptions LIGHT = new DustParticleOptions(new Vector3f(1.0F, 0.95F, 0.75F), 1.4F);

    /** Players in the shade, and the game tick their shade lasts to (the heal hook reads it). */
    private static final Map<Player, Long> SHADED = new WeakHashMap<>();

    private final SelenarchEntity ram;
    private boolean on;
    private double bearing, from, to;
    private int t, hold;

    SelenarchTerminator(SelenarchEntity ram) {
        this.ram = ram;
    }

    boolean on() {
        return on;
    }

    /** The Wane begins: the first sweep comes in. */
    void start() {
        on = true;
        sweep(ram.getRandom().nextDouble() * Math.PI * 2.0);
    }

    void stop() {
        on = false;
        ram.setGlowingTag(false);
    }

    private void sweep(double towards) {
        double reach = SelenarchShelf.MESA_R;
        bearing = towards;
        from = -reach;
        to = (ram.getRandom().nextDouble() * 2.0 - 1.0) * STOP * reach;
        t = 0;
        hold = HOLD;
    }

    /** Where the line lies now, from the centre along its normal. */
    double offset() {
        return Mth.lerp(Math.min(1.0, t / (double) SWEEP), from, to);
    }

    /** The lit side's way, flat. */
    Vec3 normal() {
        return new Vec3(Math.cos(bearing), 0.0, Math.sin(bearing));
    }

    /** Whether {@code at} lies on the lit side (always, while the line is not out). */
    boolean lit(Vec3 at) {
        if (!on) return true;
        Vec3 c = ram.centre();
        return (at.x - c.x) * Math.cos(bearing) + (at.z - c.z) * Math.sin(bearing) > offset();
    }

    /** A spot in the shade near {@code at} for it to fight from, or null when {@code at} is in the shade already. */
    @Nullable Vec3 shade(Vec3 at) {
        if (!on || !lit(at)) return null;
        Vec3 c = ram.centre();
        double past = (at.x - c.x) * Math.cos(bearing) + (at.z - c.z) * Math.sin(bearing) - offset();
        return ram.shelfSpot(at.subtract(normal().scale(past + INTO_SHADE)), 4.0);
    }

    /** Server, every tick: the sweep, the line drawn, the cold and the warm. */
    void tick(ServerLevel level) {
        if (!on) return;
        if (t < SWEEP) {
            t++;
        } else if (--hold <= 0) {
            sweep(bearing + Math.toRadians(60.0 + ram.getRandom().nextDouble() * 120.0));
        }
        if (level.getGameTime() % (t < SWEEP ? 2 : 10) == 0) draw(level);
        if (level.getGameTime() % EFFECT_EVERY != 0) return;
        ram.setGlowingTag(lit(ram.position()));
        long until = level.getGameTime() + EFFECT_EVERY + 2;
        for (Player p : ram.players(SelenarchEntity.PRESENT)) {
            if (lit(p.position())) {
                SHADED.remove(p);
                continue;
            }
            if (p.canFreeze()) p.setTicksFrozen(Math.max(p.getTicksFrozen(), FROST));
            SHADED.put(p, until);
        }
    }

    /** The line across the Shelf, motes a block and a half apart, from Lip to Lip. */
    private void draw(ServerLevel level) {
        Vec3 c = ram.centre(), n = normal(), along = new Vec3(-n.z, 0.0, n.x);
        double off = offset(), r = SelenarchShelf.MESA_R;
        if (Math.abs(off) >= r) return;
        double half = Math.sqrt(r * r - off * off);
        Vec3 mid = c.add(n.scale(off));
        for (double s = -half; s <= half; s += 1.5) {
            Vec3 at = ram.ground(mid.add(along.scale(s)));
            level.sendParticles(LIGHT, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** The heal hook: a player in the shade heals at {@link #SHADE_HEAL}. */
    static void onHeal(LivingHealEvent event) {
        if (!(event.getEntity() instanceof Player p) || p.level().isClientSide) return;
        Long until = SHADED.get(p);
        if (until == null) return;
        if (until < p.level().getGameTime()) {
            SHADED.remove(p);
            return;
        }
        event.setAmount(event.getAmount() * SHADE_HEAL);
    }

    void save(CompoundTag tag) {
        if (!on) return;
        CompoundTag t = new CompoundTag();
        t.putDouble("Bearing", bearing);
        t.putDouble("From", from);
        t.putDouble("To", to);
        t.putInt("T", this.t);
        t.putInt("Hold", hold);
        tag.put("Terminator", t);
    }

    void load(CompoundTag tag) {
        on = tag.contains("Terminator");
        if (!on) return;
        CompoundTag t = tag.getCompound("Terminator");
        bearing = t.getDouble("Bearing");
        from = t.getDouble("From");
        to = t.getDouble("To");
        this.t = t.getInt("T");
        hold = t.getInt("Hold");
    }
}
