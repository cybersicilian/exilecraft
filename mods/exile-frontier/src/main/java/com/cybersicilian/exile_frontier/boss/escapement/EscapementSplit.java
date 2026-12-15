package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.TimeStop;
import com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity.Blow;
import com.cybersicilian.exile_frontier.boss.escapement.EscapementSetPieces.Piece;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Dissonant's fourth phase, the Split Second (docs/bosses/16-escapement.md § Resonance modes; #3453), from 12%: the
 * two hands swing to 12 and 6 and stop, a brass curtain of light rises along that diameter, and from then on one half
 * of the dial is locked and the other runs, swapping every {@link #SWAP} ticks. Each swap gets the three tocks (at 20,
 * 10 and 0 ticks left) and the curtain flares.
 * <ul>
 *   <li><b>The locked half</b> is a {@link TimeStop} over that half only: what is thrown across the line hangs there
 *   with its path drawn until its side runs again. Players are never stopped.</li>
 *   <li><b>Tooth Rain</b> keeps coming: at each swap players + 2 teeth (3 to 8) are thrown up over where players stand,
 *   on either side, one every {@link #LAY_EVERY} ticks. A tooth falls after {@link #HANG} ticks of its own side's
 *   running time and {@link EscapementSetPieces#RAIN_FALL} more; one over the locked half hangs until that half runs.
 *   So the locked half is no refuge: what waits over it lands soon after the swap.</li>
 *   <li><b>The Pallet Strike</b> goes only to the running side: the clock turns to someone there, and starts no blow
 *   at a mark who stands in the stopped half ({@link #shelters}).</li>
 * </ul>
 * The clock's own locks do not come while the second is split. Twelve is north, so the halves are east and west of the
 * arbor.
 */
final class EscapementSplit {
    /** The health share it comes at; its tell; ticks between swaps; a tooth's hang before it falls, and their spacing. */
    static final float AT = 0.12F;
    static final int TELL = 40, SWAP = 120, HANG = 40, LAY_EVERY = 5;
    /** How high the curtain stands, and how far out it runs (the dial after the outer ring fell). */
    static final double CURTAIN_UP = 5.0, CURTAIN_OUT = GreatDial.MIDDLE;

    /** One thrown tooth: where it hangs, which half that is, and the running ticks it has left before it lands. */
    private static final class Drop {
        final Vec3 at;
        final boolean east;
        int left = HANG + EscapementSetPieces.RAIN_FALL;

        Drop(Vec3 at, boolean east) {
            this.at = at;
            this.east = east;
        }
    }

    private final EscapementEntity clock;
    private final List<Drop> drops = new ArrayList<>();
    private boolean active, lockedEast;
    private int tick, toLay;

    EscapementSplit(EscapementEntity clock) {
        this.clock = clock;
    }

    // ---- the rule, plain ----

    /** Whether a spot {@code dx} east of the arbor lies in the east half. */
    static boolean east(double dx) {
        return dx >= 0.0;
    }

    /** Whether the east half is the locked one, {@code ticks} into a split that began with the east locked. */
    static boolean eastLockedAt(int ticks) {
        return (ticks / SWAP) % 2 == 0;
    }

    /** Ticks left before the next swap, {@code ticks} into the split. */
    static int untilSwap(int ticks) {
        return SWAP - ticks % SWAP;
    }

    /** How many teeth a swap throws for {@code players} (the Tooth Rain's own count). */
    static int teeth(int players) {
        return Mth.clamp(players + 2, EscapementSetPieces.RAIN_MIN, EscapementSetPieces.RAIN_MAX);
    }

    // ---- the fight ----

    boolean active() {
        return active;
    }

    /** Whether {@code who} stands in the stopped half: the clock starts no blow at them. */
    boolean shelters(@Nullable LivingEntity who) {
        return active && who != null && locked(who.position());
    }

    private boolean locked(Vec3 at) {
        return east(at.x - clock.home().x) == lockedEast;
    }

    /** The second splits: the east half stops first. Its tell has played ({@link EscapementEntity#phaseBeat}). */
    void begin(ServerLevel level) {
        active = true;
        tick = 0;
        lockedEast = true;
        drops.clear();
        clock.hands().part();
        hold(level);
        flare(level);
        throwTeeth(level);
    }

    /** Stops time over the locked half until the next swap. */
    private void hold(ServerLevel level) {
        Vec3 centre = clock.home();
        boolean eastHalf = lockedEast;
        TimeStop.stop(level, clock, centre, EscapementEntity.LEASH + 2.0, SWAP + 1,
                EscapementRig.fx(EscapementRig.P_TRACE), at -> east(at.x - centre.x) == eastHalf);
    }

    private void throwTeeth(ServerLevel level) {
        toLay = teeth(clock.players(EscapementEntity.LEASH).size());
        clock.act(EscapementRig.Act.TOOTH_RAIN);
    }

    /** One server tick of the split: the swap and its tocks, the teeth laid and falling, the curtain. */
    void tick(ServerLevel level) {
        if (!active) return;
        tick++;
        Vec3 centre = clock.home();
        int left = untilSwap(tick);
        if (left == 20 || left == 10) {
            EscapementRig.sound(level, centre, EscapementRig.S_TOCK, 3.0F, left == 10 ? 1.0F : 0.85F);
        }
        if (tick % SWAP == 0) {
            lockedEast = !lockedEast;
            EscapementRig.sound(level, centre, EscapementRig.S_TOCK, 3.0F, 1.2F);
            EscapementRig.sound(level, centre, EscapementRig.S_RELEASE, 3.0F, 1.0F);
            hold(level);
            flare(level);
            throwTeeth(level);
        }
        retarget();
        List<Player> players = clock.players(EscapementEntity.LEASH);
        if (toLay > 0 && tick % LAY_EVERY == 0 && !players.isEmpty()) {
            toLay--;
            lay(level, players.get(toLay % players.size()), players);
        }
        tickDrops(level);
        if (tick % 4 == 0) curtain(level, centre, 1);
    }

    /** A tooth over {@code mark}, moved aside if it would leave someone no way out; not thrown if nowhere is fair. */
    private void lay(ServerLevel level, Player mark, List<Player> players) {
        List<Piece> hanging = new ArrayList<>();
        for (Drop d : drops) hanging.add(new Piece(d.at, Vec3.ZERO));
        List<Vec3> spots = new ArrayList<>();
        for (Player p : players) spots.add(p.position());
        Piece fair = EscapementSetPieces.fair(new Piece(mark.position(), Vec3.ZERO), hanging, spots,
                EscapementSetPieces.budget(HANG));
        if (fair == null) return;
        drops.add(new Drop(fair.at(), east(fair.at().x - clock.home().x)));
        EscapementRig.sound(level, fair.at(), EscapementRig.S_SET_CHIME, 2.0F, 1.5F);
    }

    /** The teeth: one over the running half counts down and lands; one over the locked half hangs. */
    private void tickDrops(ServerLevel level) {
        var trace = EscapementRig.fx(EscapementRig.P_TRACE);
        Set<UUID> struck = new HashSet<>();
        for (Iterator<Drop> it = drops.iterator(); it.hasNext();) {
            Drop d = it.next();
            boolean runs = d.east != lockedEast;
            if (runs) d.left--;
            if (tick % 4 == 0) {
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * 2.0 * i / 12;
                    level.sendParticles(trace, d.at.x + Math.cos(a) * EscapementSetPieces.RAIN_R, d.at.y + 0.1,
                            d.at.z + Math.sin(a) * EscapementSetPieces.RAIN_R, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            double up = EscapementSetPieces.RAIN_UP * Math.min(1.0, d.left / (double) EscapementSetPieces.RAIN_FALL);
            level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), d.at.x, d.at.y + up, d.at.z, 1, 0.05, 0.05, 0.05, 0.0);
            if (d.left > 0) continue;
            it.remove();
            BossImpact.shake(level, d.at, 10.0, 0.2F, 6);
            for (Player p : clock.players(EscapementEntity.LEASH + 4.0)) {
                if (Math.hypot(p.getX() - d.at.x, p.getZ() - d.at.z) <= EscapementSetPieces.RAIN_R
                        && Math.abs(p.getY() - d.at.y) < 3.0 && struck.add(p.getUUID())) {
                    clock.strike(p, Blow.RAIN, EscapementSetPieces.RAIN, 0.0);
                }
            }
        }
    }

    /** Its mark stands in the stopped half and someone stands in the running one: it turns to them. */
    private void retarget() {
        if (tick % 10 != 0 || !shelters(clock.getTarget())) return;
        Player nearest = null;
        for (Player p : clock.players(EscapementEntity.LEASH)) {
            if (locked(p.position())) continue;
            if (nearest == null || p.distanceToSqr(clock) < nearest.distanceToSqr(clock)) nearest = p;
        }
        if (nearest != null) clock.setTarget(nearest);
    }

    /** The curtain along the 12 to 6 line, with a glint on the stopped side every other step. */
    private void curtain(ServerLevel level, Vec3 centre, int every) {
        double side = lockedEast ? 0.6 : -0.6;
        for (double z = -CURTAIN_OUT; z <= CURTAIN_OUT; z += 1.5 * every) {
            double y = level.random.nextDouble() * CURTAIN_UP;
            level.sendParticles(EscapementRig.BRASS, centre.x, centre.y + y, centre.z + z, 1, 0.0, 0.0, 0.0, 0.0);
            if (((int) (z / 1.5) & 1) == 0) {
                level.sendParticles(EscapementRig.fx(EscapementRig.P_TRACE), centre.x + side, centre.y + 0.2, centre.z + z,
                        1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    /** A swap: the whole curtain flares at once. */
    private void flare(ServerLevel level) {
        Vec3 centre = clock.home();
        for (double z = -CURTAIN_OUT; z <= CURTAIN_OUT; z += 1.0) {
            level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), centre.x, centre.y + CURTAIN_UP / 2.0, centre.z + z,
                    4, 0.05, CURTAIN_UP / 2.0, 0.05, 0.0);
        }
        BossImpact.shake(level, centre, 24.0, 0.3F, 8);
    }

    void clear() {
        active = false;
        drops.clear();
        toLay = 0;
    }

    void save(CompoundTag tag) {
        tag.putBoolean("SplitSecond", active);
    }

    /** A split cut short by a restart starts again from its first half (stopped time is not saved). */
    void load(CompoundTag tag) {
        active = tag.getBoolean("SplitSecond");
        tick = 0;
        lockedEast = true;
        drops.clear();
        toLay = 0;
    }

    /** After a load: the first tick of a resumed split stops its half again. */
    void resume(ServerLevel level) {
        if (active && !TimeStop.stopping(clock)) hold(level);
    }
}
