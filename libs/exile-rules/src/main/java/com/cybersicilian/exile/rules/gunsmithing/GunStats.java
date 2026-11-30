package com.cybersicilian.exile.rules.gunsmithing;

import com.cybersicilian.exile.rules.forging.ForgeQuality;

/**
 * What a gun's parts make of its numbers (docs/guns-and-brewing.md, Gunsmithing). A gun is a barrel, a lock and a
 * stock put together on the assembly bench; each mod's gun keeps its own base numbers and this scales them, so one
 * rule serves Iron's Arms and Create: Gunsmithing alike.
 *
 * <ul>
 *   <li><b>Barrel</b> (Tinkers head stats): damage from its attack, bullet speed from its mining speed (a harder,
 *       truer bore), each relative to iron's ({@value #REF_ATTACK} attack, {@value #REF_SPEED} speed).</li>
 *   <li><b>Lock</b> (binding: Tinkers gives it no numbers): fire rate and reload from how well it was made, its
 *       grade.</li>
 *   <li><b>Stock</b> (handle stats, given as Tinkers' deltas, 0.1 for +10%): spread from its melee speed (a handier
 *       stock holds steadier), recoil from its durability (a heavier one soaks it up).</li>
 *   <li><b>Grade</b> (the gun's, from {@code ToolGrade}): damage and bullet speed, a step per grade from Plain.</li>
 * </ul>
 * Every factor is clamped to [{@value #MIN}, {@value #MAX}] so no part breaks a gun. Factors multiply the mod's own
 * value: damage 1.2 is 20% more; spread and recoil below 1 are better; fire rate above 1 is faster; reload below 1 is
 * quicker.
 */
public final class GunStats {
    /** Iron's head attack and mining speed in Tinkers: the barrel every gun's base numbers assume. */
    public static final double REF_ATTACK = 2.0;
    public static final double REF_SPEED = 6.0;
    public static final double MIN = 0.5;
    public static final double MAX = 2.0;
    /** Per grade step from Plain: damage and speed for the gun, rate and reload for the lock. */
    static final double GRADE_STEP = 0.05;
    static final double LOCK_STEP = 0.08;

    /** The barrel's head stats. */
    public record Barrel(double attack, double miningSpeed) {
    }

    /** The stock's handle stats, as Tinkers' deltas (0 is no change). */
    public record Stock(double meleeSpeed, double durability) {
        public static final Stock PLAIN = new Stock(0, 0);
    }

    /** Multipliers on a gun's own numbers. */
    public record Scale(double damage, double bulletSpeed, double spread, double fireRate, double reload,
                        double recoil) {
        public static final Scale NONE = new Scale(1, 1, 1, 1, 1, 1);
    }

    private GunStats() {
    }

    /** The scale for a gun of this barrel, lock grade, stock and overall grade. */
    public static Scale of(Barrel barrel, ForgeQuality lock, Stock stock, ForgeQuality grade) {
        double g = 1 + GRADE_STEP * steps(grade);
        double l = 1 + LOCK_STEP * steps(lock);
        double damage = (1 + barrel.attack()) / (1 + REF_ATTACK) * g;
        double speed = Math.sqrt(Math.max(0.0, barrel.miningSpeed()) / REF_SPEED) * g;
        double spread = 1 / Math.max(0.01, 1 + stock.meleeSpeed());
        double recoil = 1 / Math.max(0.01, 1 + stock.durability());
        return new Scale(clamp(damage), clamp(speed), clamp(spread), clamp(l), clamp(1 / l), clamp(recoil));
    }

    /** Grade steps from Plain: Rough -1, Masterwork +3. */
    static int steps(ForgeQuality q) {
        return q.ordinal() - ForgeQuality.PLAIN.ordinal();
    }

    static double clamp(double v) {
        return Math.max(MIN, Math.min(MAX, v));
    }
}
