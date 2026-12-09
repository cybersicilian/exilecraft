package io.github.stainlessstasis.manifold.rules;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A belt in a line handed to the economy's database (#2400, #2369): the shape of the rules crate's {@code factory::Belt}
 * ({@code libs/exile-sim/rules/src/factory_belt.rs}, serde field names), so it goes out as this object's JSON and comes
 * back from the {@code factory_belt} rows. Manifold's own clock does not run belts: a line the keeper refuses goes on
 * here with its belts as they stood. No Minecraft types.
 */
public final class FactoryBelt {
    /** One stack in transit: how many, and how far from the head, in blocks. */
    public static final class Parcel {
        public int count;
        public double at;

        public Parcel(int count, double at) {
            this.count = count;
            this.at = at;
        }
    }

    /** One good from the store at the head ({@code from}) to the store at the tail ({@code to}); nearest the tail first. */
    public static final class Lane {
        public int from;
        public int to;
        public int stack;
        public List<Parcel> carried = new ArrayList<>();

        public Lane(int from, int to, int stack) {
            this.from = from;
            this.to = to;
            this.stack = stack;
        }
    }

    /**
     * What drives the belt, tagged by {@code kind} (its grade): {@code shaft} (plain, {@code rpm}), {@code wire} (the
     * drive pulley) and {@code beam} (the beam pulley) with {@code power}, {@code draw} and {@code setpoint}, and
     * {@code lens} (the Lumen) with {@code power}, {@code draw}, {@code hops} and {@code reversed}. {@code power} is the
     * index of the line's energy store for the drive's grid. Fields a kind does not use stay null and are left out.
     */
    public static final class Drive {
        public String kind;
        public @Nullable Double rpm;
        public @Nullable Integer power;
        public @Nullable Double draw;
        public @Nullable Integer setpoint;
        public @Nullable Integer hops;
        public @Nullable Boolean reversed;

        private Drive(String kind) {
            this.kind = kind;
        }

        public static Drive shaft(double rpm) {
            Drive d = new Drive("shaft");
            d.rpm = rpm;
            return d;
        }

        /** The drive pulley ({@code wire}) or the beam pulley ({@code beam}). */
        public static Drive pulley(boolean beam, int power, double draw, int setpoint) {
            Drive d = new Drive(beam ? "beam" : "wire");
            d.power = power;
            d.draw = draw;
            d.setpoint = setpoint;
            return d;
        }

        public static Drive lens(int power, double draw, int hops, boolean reversed) {
            Drive d = new Drive("lens");
            d.power = power;
            d.draw = draw;
            d.hops = hops;
            d.reversed = reversed;
            return d;
        }

        public boolean isLens() {
            return "lens".equals(kind);
        }
    }

    public String id;
    public int length;
    /** {@code kelp}, {@code brass_laced}, {@code steel_mesh} or {@code sealed}; null for a lumen. */
    public @Nullable String body;
    public Drive drive;
    public List<Lane> lanes = new ArrayList<>();
    /** Ticks a lumen's beam has been out. */
    public long dark;

    public FactoryBelt(String id, int length, @Nullable String body, Drive drive) {
        this.id = id;
        this.length = length;
        this.body = body;
        this.drive = drive;
    }

    /** Items in transit on every lane. */
    public long load() {
        long n = 0;
        for (Lane l : lanes) for (Parcel p : l.carried) n += p.count;
        return n;
    }
}
