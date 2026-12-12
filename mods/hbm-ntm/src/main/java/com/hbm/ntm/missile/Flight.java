package com.hbm.ntm.missile;

import com.hbm.ntm.api.FlightPath;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One strategic missile in the air (#2528). The flight is figures, not an entity: where it is follows from the pad, the
 * target and the time since launch, so a missile crossing unloaded country loads nothing; a {@link MissileEntity} is
 * drawn where players can see it. The track is the installed {@link FlightPath} (the globe's great circle in the pack),
 * the height an arc that tops out at {@link #APEX} above the higher end, lower on short hops.
 */
public final class Flight {
    /** Blocks a tick along the ground: 2,000 blocks in about 25 seconds. */
    public static final double SPEED = 4.0;
    /** The arc's top, in blocks over the higher end. */
    public static final double APEX = 320;

    final UUID id;
    final Vec3 from;
    final Vec3 to;
    final Warhead warhead;
    final @Nullable UUID owner;
    final long launched;
    final int duration;
    boolean intercepted;
    /** The entity drawing it, while one stands (not saved). */
    @Nullable UUID drawn;

    Flight(UUID id, Vec3 from, Vec3 to, Warhead warhead, @Nullable UUID owner, long launched, int duration) {
        this.id = id;
        this.from = from;
        this.to = to;
        this.warhead = warhead;
        this.owner = owner;
        this.launched = launched;
        this.duration = duration;
    }

    /** A new flight from {@code from} to {@code to}, launched at {@code now}. */
    static Flight launch(Vec3 from, Vec3 to, Warhead warhead, @Nullable UUID owner, long now) {
        int ticks = Math.max(40, Mth.ceil(FlightPath.get().length(from, to) / SPEED));
        return new Flight(UUID.randomUUID(), from, to, warhead, owner, now, ticks);
    }

    public UUID id() { return id; }

    public Warhead warhead() { return warhead; }

    public Vec3 target() { return to; }

    /** How far along, 0 to 1. */
    public double progress(long now) { return Mth.clamp((now - launched) / (double) duration, 0, 1); }

    public long arrives() { return launched + duration; }

    /** Where it is at {@code now}. */
    public Vec3 at(long now) {
        double t = progress(now);
        Vec3 ground = FlightPath.get().at(from, to, t);
        double base = Mth.lerp(t, from.y, to.y);
        double apex = Math.min(APEX, FlightPath.get().length(from, to) / 3);
        return new Vec3(ground.x, base + apex * 4 * t * (1 - t), ground.z);
    }

    /** Its heading at {@code now}, a unit vector (for drawing). */
    public Vec3 heading(long now) {
        Vec3 a = at(now), b = at(now + 1);
        Vec3 d = b.subtract(a);
        return d.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : d.normalize();
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putDouble("fx", from.x);
        t.putDouble("fy", from.y);
        t.putDouble("fz", from.z);
        t.putDouble("tx", to.x);
        t.putDouble("ty", to.y);
        t.putDouble("tz", to.z);
        t.putString("warhead", warhead.id());
        if (owner != null) t.putUUID("owner", owner);
        t.putLong("launched", launched);
        t.putInt("duration", duration);
        return t;
    }

    static Flight load(CompoundTag t) {
        return new Flight(t.getUUID("id"), new Vec3(t.getDouble("fx"), t.getDouble("fy"), t.getDouble("fz")),
                new Vec3(t.getDouble("tx"), t.getDouble("ty"), t.getDouble("tz")), Warhead.byId(t.getString("warhead")),
                t.hasUUID("owner") ? t.getUUID("owner") : null, t.getLong("launched"), t.getInt("duration"));
    }
}
