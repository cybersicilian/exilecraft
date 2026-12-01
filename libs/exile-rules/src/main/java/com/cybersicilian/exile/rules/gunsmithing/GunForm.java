package com.cybersicilian.exile.rules.gunsmithing;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Gun forms (docs/gun-forms.md): every gun part has a form, the shape it was forged or carved to, and each form
 * carries effects on the shot. A lock's form is its house, the gun's maker, whose signature is a conditional effect
 * (it fires faster while you run, hits harder in the air); barrels and stocks bring trade-offs; relic parts, only
 * from bosses, bring both at once. This class is the pure side: what an effect is, when it holds, and what a set of
 * effects makes of one shot. Each gun mod's adapter maps {@link Stat}s onto its own numbers.
 */
public final class GunForm {
    private GunForm() {
    }

    /** What an effect changes on a shot. Multipliers are on the gun's own value; adds are flat. */
    public enum Stat {
        DAMAGE, BULLET_SPEED, SPREAD, FIRE_RATE, RELOAD, RECOIL,
        /** Extra projectiles per round (add). */
        PROJECTILES,
        /** Entities a round passes through (add). */
        PIERCING,
        /** Bounces off blocks (add). */
        RICOCHET,
        /** How hard a round bends toward a target (add). */
        SEEKING,
        KNOCKBACK, GRAVITY,
        /** Chance a round is not used up (add, 0 to 1). */
        AMMO_SAVE,
        /** How far the shot throws the shooter back (add). */
        BLOWBACK,
        /** Holds the trigger to keep firing (add 1 to turn on). */
        AUTO;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<Stat> byId(String id) {
            for (Stat s : values()) {
                if (s.id().equals(id)) {
                    return Optional.of(s);
                }
            }
            return Optional.empty();
        }
    }

    /** What the shooter was doing when the shot was composed. */
    public record Shot(boolean sneaking, boolean sprinting, boolean airborne, double health, int ticksSinceShot,
                       int shotsLately, int ticksSinceKill, int roundsLeft) {
        /** A shooter standing still, unhurt, fresh to the gun: only {@link When#ALWAYS} holds. */
        public static final Shot IDLE = new Shot(false, false, false, 1.0, 0, 0, Integer.MAX_VALUE, 99);
    }

    /** Shots within this many ticks count as {@link Shot#shotsLately}. */
    public static final int LATELY_TICKS = 40;
    static final int SUSTAINED_SHOTS = 4;
    static final int PATIENT_TICKS = 30;
    static final int BLOODED_TICKS = 100;
    static final double HURT_AT = 0.5;

    /** When an effect holds. Each house's signature is one of these. */
    public enum When {
        ALWAYS,
        /** Sneaking: the shooter has braced. */
        BRACED,
        /** Sprinting. */
        RUNNING,
        /** Off the ground. */
        AIRBORNE,
        /** At half health or less. */
        HURT,
        /** Firing steadily: {@value #SUSTAINED_SHOTS} or more shots in the last {@value #LATELY_TICKS} ticks. */
        SUSTAINED,
        /** The first shot after a pause of {@value #PATIENT_TICKS} ticks. */
        PATIENT,
        /** Within {@value #BLOODED_TICKS} ticks of a kill. */
        BLOODED,
        /** The last round in the magazine. */
        LAST_ROUND;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<When> byId(String id) {
            for (When w : values()) {
                if (w.id().equals(id)) {
                    return Optional.of(w);
                }
            }
            return Optional.empty();
        }

        public boolean holds(Shot s) {
            return switch (this) {
                case ALWAYS -> true;
                case BRACED -> s.sneaking();
                case RUNNING -> s.sprinting();
                case AIRBORNE -> s.airborne();
                case HURT -> s.health() <= HURT_AT;
                case SUSTAINED -> s.shotsLately() >= SUSTAINED_SHOTS;
                case PATIENT -> s.ticksSinceShot() >= PATIENT_TICKS;
                case BLOODED -> s.ticksSinceKill() <= BLOODED_TICKS;
                case LAST_ROUND -> s.roundsLeft() <= 1;
            };
        }
    }

    /** How an effect applies its amount. */
    public enum Op { ADD, MULTIPLY }

    /** One effect: while {@code when} holds, {@code stat} is changed by {@code amount}. */
    public record Effect(When when, Stat stat, Op op, double amount) {
    }

    /** One stat's total change: {@code value * multiply + add}. */
    public record Change(double multiply, double add) {
        public static final Change NONE = new Change(1, 0);

        public double apply(double value) {
            return value * multiply + add;
        }

        Change with(Effect e) {
            return e.op() == Op.MULTIPLY ? new Change(multiply * e.amount(), add) : new Change(multiply, add + e.amount());
        }
    }

    /** Multipliers never go below this or above {@link #MAX_MULTIPLY}, so no stack of parts breaks a gun. */
    public static final double MIN_MULTIPLY = 0.25;
    public static final double MAX_MULTIPLY = 4.0;

    /** What the effects that hold for this shot make of it, stat by stat (stats left out are unchanged). */
    public static Map<Stat, Change> changes(List<Effect> effects, Shot shot) {
        Map<Stat, Change> out = new EnumMap<>(Stat.class);
        for (Effect e : effects) {
            if (e.when().holds(shot)) {
                out.put(e.stat(), out.getOrDefault(e.stat(), Change.NONE).with(e));
            }
        }
        out.replaceAll((stat, c) -> new Change(Math.max(MIN_MULTIPLY, Math.min(MAX_MULTIPLY, c.multiply())), c.add()));
        return out;
    }

    /**
     * A gun's part scale with the multipliers of these changes folded in, for a gun mod that takes its numbers once
     * when the gun is built rather than per shot (only the six stats a {@link GunStats.Scale} carries).
     */
    public static GunStats.Scale fold(GunStats.Scale s, Map<Stat, Change> c) {
        return new GunStats.Scale(s.damage() * m(c, Stat.DAMAGE), s.bulletSpeed() * m(c, Stat.BULLET_SPEED),
                s.spread() * m(c, Stat.SPREAD), s.fireRate() * m(c, Stat.FIRE_RATE), s.reload() * m(c, Stat.RELOAD),
                s.recoil() * m(c, Stat.RECOIL));
    }

    /**
     * What this shot adds over what {@link #fold} already baked into a gun at build time ({@link Shot#IDLE}): per stat,
     * the shot's multiplier over the idle one and its add less the idle add. Stats the shot leaves as built are left
     * out. For a gun mod that takes its numbers at build but offers a per-shot hook for some of them (NTGL, #727).
     */
    public static Map<Stat, Change> beyondIdle(List<Effect> effects, Shot shot) {
        Map<Stat, Change> now = changes(effects, shot);
        Map<Stat, Change> idle = changes(effects, Shot.IDLE);
        Map<Stat, Change> out = new EnumMap<>(Stat.class);
        now.forEach((stat, c) -> {
            Change base = idle.getOrDefault(stat, Change.NONE);
            Change extra = new Change(c.multiply() / base.multiply(), c.add() - base.add());
            if (!extra.equals(Change.NONE)) {
                out.put(stat, extra);
            }
        });
        return out;
    }

    private static double m(Map<Stat, Change> c, Stat stat) {
        return c.getOrDefault(stat, Change.NONE).multiply();
    }

    /**
     * A gun's rarity, its name's colour: the grade for made guns, and {@link #RELIC} for any gun with a relic part,
     * whatever its grade.
     */
    public enum Rarity {
        WORN(0x9D9D9D), COMMON(0xFFFFFF), FINE(0x3DD13D), SUPERIOR(0x3D8BFF), MASTERWORK(0xB04DFF),
        RELIC(0xFF8A1F);

        public final int color;

        Rarity(int color) {
            this.color = color;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** By the gun's grade (its ordinal, Rough 0 to Masterwork 4) and whether it has a relic part. */
        public static Rarity of(int gradeOrdinal, boolean relic) {
            if (relic) {
                return RELIC;
            }
            Rarity[] made = {WORN, COMMON, FINE, SUPERIOR, MASTERWORK};
            return made[Math.max(0, Math.min(made.length - 1, gradeOrdinal))];
        }
    }
}
