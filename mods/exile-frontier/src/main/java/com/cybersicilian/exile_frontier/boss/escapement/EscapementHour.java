package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity.Blow;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Striking Hour (docs/bosses/16-escapement.md § Phase 3; #3144), once, at 15%: twelve tolls, then a lock of
 * {@link #LOCK} ticks in which the clock lays eleven wedge outlines on the dial (30° each, radius 3 to 17), one every
 * {@link #LAY_EVERY} ticks, in clock order from the wedge after the one the stopped hour hand points into. That wedge
 * is never lit. At release the wedges strike in the order they were laid, {@link #CASCADE} ticks apart, for 40% and a
 * knock up; a struck wedge shows cracked for {@link #CRACKED} ticks and is safe to step into.
 */
final class EscapementHour {
    static final int TOLLS = 12, TOLL_EVERY = 5, TELL = TOLLS * TOLL_EVERY, LOCK = 240, LAY_EVERY = 15, CASCADE = 6,
            CRACKED = 40;
    /** The health share it comes at, and its weight against the Pallet Strike's 30% (40%). */
    static final float AT = 0.15F, HOUR = 1.33F;
    static final double FROM = GreatDial.HUB, TO = GreatDial.MIDDLE;

    private final EscapementEntity clock;
    private final List<Integer> lit = new ArrayList<>();
    private final int[] cracked = new int[GreatDial.SEGMENTS];
    private int spared = -1, tick, cascade = -1;

    EscapementHour(EscapementEntity clock) {
        this.clock = clock;
    }

    /** The eleven wedges in the order they are laid and struck: clockwise from the one after {@code spared}. */
    static int[] order(int spared) {
        int[] out = new int[GreatDial.SEGMENTS - 1];
        for (int i = 0; i < out.length; i++) out[i] = (spared + 1 + i) % GreatDial.SEGMENTS;
        return out;
    }

    /** Whether a spot {@code dx}, {@code dz} from the arbor stands in wedge {@code wedge}. */
    static boolean inWedge(int wedge, double dx, double dz) {
        double r = Math.sqrt(dx * dx + dz * dz);
        return r >= FROM && r <= TO && GreatDial.hour(dx, dz) == wedge;
    }

    /** Its lock begins: the wedge under the hour hand is spared. */
    void begin(int sparedWedge) {
        lit.clear();
        spared = sparedWedge;
        tick = 0;
        cascade = -1;
    }

    boolean laying() {
        return spared >= 0 && cascade < 0;
    }

    /** One tick of its lock: the next wedge is laid, and those laid are drawn. */
    void tick(ServerLevel level) {
        if (!laying()) return;
        tick++;
        Vec3 centre = clock.home();
        int[] order = order(spared);
        if (tick % LAY_EVERY == 0 && lit.size() < order.length) {
            int wedge = order[lit.size()];
            lit.add(wedge);
            Vec3 mid = centre.add(GreatDial.along((wedge + 0.5) * Math.PI / 6.0).scale((FROM + TO) / 2.0));
            EscapementRig.sound(level, mid, EscapementRig.S_SET_CHIME, 2.5F, 0.8F + lit.size() * 0.04F);
        }
        if (tick % 4 == 0) for (int wedge : lit) outline(level, centre, wedge);
    }

    /** The lock lets go: the wedges strike in the order they were laid. */
    void release() {
        if (spared >= 0) cascade = 0;
    }

    /** Every tick, locked or not: the cascade after a release, and the cracked plate it leaves. */
    void tickCascade(ServerLevel level) {
        Vec3 centre = clock.home();
        for (int i = 0; i < cracked.length; i++) {
            if (cracked[i] <= 0) continue;
            cracked[i]--;
            if (cracked[i] % 5 == 0) {
                Vec3 mid = centre.add(GreatDial.along((i + 0.5) * Math.PI / 6.0).scale((FROM + TO) / 2.0));
                level.sendParticles(EscapementRig.fx(EscapementRig.P_DUST), mid.x, mid.y + 0.1, mid.z, 6, 2.5, 0.05, 2.5, 0.0);
            }
        }
        if (cascade < 0) return;
        if (cascade % CASCADE == 0) {
            int i = cascade / CASCADE;
            if (i >= lit.size()) {
                clear();
                return;
            }
            strike(level, centre, lit.get(i));
        }
        cascade++;
    }

    private void strike(ServerLevel level, Vec3 centre, int wedge) {
        Vec3 mid = centre.add(GreatDial.along((wedge + 0.5) * Math.PI / 6.0).scale((FROM + TO) / 2.0));
        EscapementRig.sound(level, mid, EscapementRig.S_STRIKE_HOUR, 4.0F, 1.0F);
        BossImpact.shake(level, mid, 20.0, 0.5F, 6);
        level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), mid.x, mid.y + 0.5, mid.z, 40, 3.0, 0.4, 3.0, 0.2);
        cracked[wedge] = CRACKED;
        for (Player p : clock.players(EscapementEntity.LEASH + 4.0)) {
            if (Math.abs(p.getY() - centre.y) > 3.0 || !inWedge(wedge, p.getX() - centre.x, p.getZ() - centre.z)) continue;
            if (clock.strike(p, Blow.HOUR, HOUR, 0.0)) {
                p.setDeltaMovement(p.getDeltaMovement().multiply(0.3, 0.0, 0.3).add(0.0, 0.9, 0.0));
                p.hurtMarked = true;
            }
        }
    }

    /** A wedge's two edges and its outer arc, in amber. */
    private static void outline(ServerLevel level, Vec3 centre, int wedge) {
        var trace = EscapementRig.fx(EscapementRig.P_TRACE);
        double from = wedge * Math.PI / 6.0, to = from + Math.PI / 6.0;
        for (double r = FROM; r <= TO; r += 1.5) {
            for (double edge : new double[] {from, to}) {
                Vec3 at = centre.add(GreatDial.along(edge).scale(r));
                level.sendParticles(trace, at.x, at.y + 0.1, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        for (int i = 1; i < 6; i++) {
            Vec3 at = centre.add(GreatDial.along(from + (to - from) * i / 6.0).scale(TO));
            level.sendParticles(trace, at.x, at.y + 0.1, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    void clear() {
        lit.clear();
        spared = -1;
        cascade = -1;
    }
}
