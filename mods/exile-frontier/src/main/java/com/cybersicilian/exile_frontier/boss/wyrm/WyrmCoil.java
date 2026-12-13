package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.Blow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Coil (docs/bosses/17-crucible-wyrm.md § Phase 2; #3145). A ring glows round a sound forge deck ({@link #TELL}
 * ticks, the plan's fin line closing); the Wyrm swims onto it and rings the deck with its body at radius
 * {@link #WIDE}, then tightens to {@link #TIGHT} over {@link #CLOSE} ticks. Inside the ring the heat takes 5% a
 * second; touching its side takes 20%. Two ways out: the gap by its head, where its side does not burn, or up. Every
 * lug in the ring glows, and stepping onto its back uncoils it into its longest ride (200 ticks). It lets go of a deck
 * whose bell begins to ring.
 */
final class WyrmCoil {
    static final int TELL = 40, CLOSE = 100, HELD = 40;
    static final double WIDE = 6.0, TIGHT = 3.0, PACE = 0.5, GAP = 2.5, TOUCH = 1.4;
    /** Against the Breach's 30%: the heat's 5% a second, and its side's 20%. */
    static final float HEAT = 0.17F, SIDE = 0.67F;

    private final CrucibleWyrmEntity wyrm;
    private int deck = -1, tell, closing;

    WyrmCoil(CrucibleWyrmEntity wyrm) {
        this.wyrm = wyrm;
    }

    /** From its tell on: it swims the coil's ring, not its lap. */
    boolean active() {
        return deck >= 0;
    }

    Vec3 centre() {
        return WyrmBasin.deck(wyrm.home(), Math.max(0, deck));
    }

    /** The ring's radius {@code closed} ticks into its tightening. */
    static double radius(int closed) {
        return WIDE - (WIDE - TIGHT) * Mth.clamp(closed / (double) CLOSE, 0.0, 1.0);
    }

    double radius() {
        return radius(closing);
    }

    double speed() {
        return PACE;
    }

    /** Coils the sound deck {@code target} stands on. False when they stand on none, or it is already at something. */
    boolean start(ServerLevel level, LivingEntity target) {
        if (active() || wyrm.ride().ridden() || wyrm.ride().boardable()) return false;
        Vec3 home = wyrm.home();
        int d = wyrm.basin().nearestDeck(home, target.position());
        if (d < 0 || WyrmBasin.ringOf(home, d, target.position()) < 0) return false;
        if (!wyrm.director().admit(target.getUUID(), level.getGameTime(), TELL)) return false;
        deck = d;
        tell = TELL;
        closing = 0;
        WyrmRig.sound(level, centre(), WyrmRig.S_COIL_TELL, 3.0F, 1.0F);
        return true;
    }

    void tick(ServerLevel level) {
        if (!active()) return;
        if (!wyrm.basin().sound(deck)) { // its bell has begun: it lets go
            end();
            return;
        }
        Vec3 c = centre();
        if (tell > 0) {
            tell--;
            if (tell % 4 == 0) new GroundMark(c, WIDE, WyrmRig.KILN).draw(level, 1.0 - tell / (double) TELL);
            return;
        }
        closing++;
        wyrm.ride().open(level, 2, true); // every lug in the ring glows
        if (wyrm.ride().ridden() || closing >= CLOSE + HELD) { // boarded: it uncoils into the ride; or it gives up
            end();
            return;
        }
        if (closing % 4 == 0) { // the gap by its head, lit
            level.sendParticles(WyrmRig.fx(WyrmRig.P_SPARK), wyrm.getX(), wyrm.getY() + 1.2, wyrm.getZ(), 4, 0.8, 0.2, 0.8, 0.0);
        }
        if (closing % 20 != 0) return;
        double r = radius();
        for (Player p : wyrm.players(CrucibleWyrmEntity.BODY)) {
            double off = wyrm.offSpine(p.position());
            if (p.getY() >= wyrm.getY() + CrucibleWyrmEntity.BACK - 0.3 && off <= WyrmRide.HOLD) continue; // up on its back
            double fromHead = Math.hypot(p.getX() - wyrm.getX(), p.getZ() - wyrm.getZ());
            if (off <= TOUCH && fromHead > GAP) wyrm.strike(p, Blow.COIL, SIDE, 0.0);
            else if (Math.hypot(p.getX() - c.x, p.getZ() - c.z) < r - 1.0) wyrm.strike(p, Blow.COIL, HEAT, 0.0);
        }
    }

    void end() {
        deck = -1;
        tell = 0;
        closing = 0;
    }
}
