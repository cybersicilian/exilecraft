package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.Blow;
import com.cybersicilian.exile_frontier.boss.wyrm.WyrmRig.Act;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The ride (docs/bosses/17-crucible-wyrm.md § Attacks, The ride, The dive, The catch, Roll; #3145), the Wyrm's verb.
 * <ul>
 *   <li><b>Boarding.</b> After a breach, a coil or a beach lunge its lugs glow for a window ({@link #WINDOW} ticks): a
 *   player who comes within {@link #REACH} blocks of its back is aboard. With anyone aboard it swims a ride: a lap of
 *   the basin, its back out of the glass, for 160, 120 or 100 ticks by phase (200 out of a coil). Its back is solid
 *   underfoot ({@code WalkableBody}) and carries whoever stands on it (the entity's client tick).</li>
 *   <li><b>The crest.</b> Four stages of glow, the ride's time left; each stage lost sounds, and the hum quickens.</li>
 *   <li><b>The Roll.</b> Every {@link #ROLL_EVERY} ticks of a ride: the fins rise and lean ({@link #ROLL_TELL} ticks),
 *   then it rolls. Crouching riders hold on; anyone standing is shrugged off.</li>
 *   <li><b>The dive.</b> When the crest goes out it gives the dive tell (15 ticks), but only alongside footing; it
 *   swims on up to {@link #MAX_WAIT} ticks to find some. Then it sinks over 20 ticks.</li>
 *   <li><b>The catch.</b> Anyone still aboard when it goes under, or standing through a roll, is flicked up onto the
 *   nearest footing ({@link WyrmBasin#footing}: never the glass, never a ringing deck) for 10%, with the grace
 *   window. A ride with nobody left aboard ends at once.</li>
 *   <li><b>The last ride</b> (#3453, {@link WyrmLastRide}): opened by {@link #openLast}. It lies still for the whole
 *   window so everyone can board, then the ride runs the time its swim to the sea gate takes; it rolls every
 *   {@link #LAST_ROLL} ticks (in Dissonant in pairs, the second tell {@link #PAIR_GAP} ticks after the first), no
 *   crabs board, and when the ride runs out it is the gate's ram that follows, not a dive.</li>
 * </ul>
 */
final class WyrmRide {
    static final int WINDOW = 40, RIDE_1 = 160, RIDE_2 = 120, RIDE_3 = 100, RIDE_COIL = 200, ROLL_EVERY = 80,
            ROLL_TELL = 20, MAX_WAIT = 80, UNDER_AFTER = 40;
    /** The last ride: ticks between rolls, and between a Dissonant pair's two tells. */
    static final int LAST_ROLL = 50, PAIR_GAP = 10;
    static final double REACH = 2.2, HOLD = 2.8, ALONGSIDE = 7.0;
    /** The catch against the Breach's 30%: 10%. */
    static final float CATCH = 0.33F;

    private final CrucibleWyrmEntity wyrm;
    private final Set<UUID> riders = new LinkedHashSet<>();
    /** Ticks the lugs still glow; the ride's ticks left and its length; ticks to the next roll, of its tell, of the
     *  dive's tell and sinking, and ticks swum past the crest looking for footing. */
    private int window, left, total, rollIn, rollTell, diveTell, sinking, waited;
    private boolean fromCoil;
    /** The last ride: its length; and a paired roll's second tell, ticks until it starts and ticks of it left. */
    private boolean last;
    private int lastTicks, pairIn, pairTell;

    WyrmRide(CrucibleWyrmEntity wyrm) {
        this.wyrm = wyrm;
    }

    /** A ride's length by phase; a coil's ride is the longest. */
    static int length(int phase, boolean coil) {
        return coil ? RIDE_COIL : phase >= 3 ? RIDE_3 : phase == 2 ? RIDE_2 : RIDE_1;
    }

    /** The crest's stage, 4 (full) to 0 (out), with {@code left} of {@code total} ticks of the ride to go. */
    static int crest(int left, int total) {
        return total <= 0 || left <= 0 ? 0 : Math.min(4, 1 + left * 4 / total);
    }

    boolean boardable() {
        return window > 0;
    }

    boolean ridden() {
        return !riders.isEmpty();
    }

    /** Diving out from under its riders: nothing new starts. */
    boolean diving() {
        return diveTell > 0 || sinking > 0;
    }

    boolean riding(Player p) {
        return riders.contains(p.getUUID());
    }

    int count() {
        return riders.size();
    }

    /** The ride's ticks left, and its whole length (the crest's read). */
    int left() {
        return left;
    }

    int total() {
        return total;
    }

    /** The fight is over with someone aboard: each is set down on footing, unhurt. */
    void landAll(ServerLevel level) {
        for (Player p : riders(level)) {
            Vec3 to = wyrm.basin().footing(wyrm.home(), p.position(), level.getGameTime());
            p.teleportTo(to.x, to.y + 0.1, to.z);
            p.resetFallDistance();
        }
        end();
    }

    List<Player> riders(ServerLevel level) {
        List<Player> out = new ArrayList<>();
        for (UUID id : riders) {
            Player p = level.getPlayerByUUID(id);
            if (p != null) out.add(p);
        }
        return out;
    }

    /** Its lugs glow: for {@code ticks} it can be boarded. {@code coil}, the ride that follows is a coil's. */
    void open(ServerLevel level, int ticks, boolean coil) {
        if (window <= 0) WyrmRig.sound(level, wyrm.position(), WyrmRig.S_BOARDABLE, 3.0F, 1.0F);
        window = Math.max(window, ticks);
        fromCoil = coil;
        wyrm.syncRide();
    }

    /** The last ride's window: every lug lit for {@code ticks}; the ride that follows lasts {@code rideTicks}. */
    void openLast(ServerLevel level, int ticks, int rideTicks) {
        last = true;
        lastTicks = rideTicks;
        open(level, ticks, false);
    }

    /** This ride is the last ride (to the sea gate). */
    boolean last() {
        return last;
    }

    /** How often it rolls on this ride. */
    static int rollEvery(boolean last) {
        return last ? LAST_ROLL : ROLL_EVERY;
    }

    void tick(ServerLevel level) {
        if (window > 0) {
            window--;
            if (wyrm.tickCount % 4 == 0) glow(level);
            if (!diving()) board(level);
            if (window == 0) wyrm.syncRide();
        }
        if (riders.isEmpty()) return;
        keep(level);
        if (riders.isEmpty()) { // everyone stepped off: the ride ends at once
            end();
            return;
        }
        if (sinking > 0) {
            if (--sinking == 0) under(level);
            return;
        }
        if (diveTell > 0) {
            if (--diveTell == 0) {
                wyrm.act(Act.DIVE);
                WyrmRig.sound(level, wyrm.position(), WyrmRig.S_DIVE, 3.0F, 1.0F);
                sinking = WyrmRig.DIVE_TICKS;
            }
            return;
        }
        if (last && window > 0) return; // it lies still until the lugs go out: everyone may board
        int was = crest(left, total);
        left--;
        if (crest(left, total) < was) wyrm.syncRide();
        if (crest(left, total) < was) WyrmRig.sound(level, wyrm.position(), WyrmRig.S_RIDE, 2.0F, 1.6F - 0.2F * crest(left, total));
        if (rollTell > 0) {
            if (--rollTell == 0) roll(level);
        } else if (--rollIn <= 0 && left > ROLL_TELL + 30) {
            rollIn = rollEvery(last);
            rollTell = ROLL_TELL;
            wyrm.act(Act.ROLL);
            WyrmRig.sound(level, wyrm.position(), WyrmRig.S_ROLL_TELL, 3.0F, 1.0F);
            // Dissonant's last ride: rolls come in pairs, the same tell twice
            if (last && com.cybersicilian.exile_frontier.boss.Resonance.dissonant(level.getServer())) pairIn = PAIR_GAP;
        }
        if (pairIn > 0 && --pairIn == 0) {
            pairTell = ROLL_TELL;
            wyrm.act(Act.ROLL);
            WyrmRig.sound(level, wyrm.position(), WyrmRig.S_ROLL_TELL, 3.0F, 1.15F);
        } else if (pairTell > 0 && --pairTell == 0) {
            roll(level);
        }
        if (riders.isEmpty()) return; // a roll threw the last rider: the ride is over (end() has run), no dive tell
        if (left > 0) return;
        if (last) { // the gate: its ram, then the dive if the head still stands (WyrmLastRide)
            wyrm.lastRide().atGate(level);
            return;
        }
        // The crest is out. The dive tell starts only alongside footing: it swims on to find some.
        Vec3 mid = wyrm.spine().at(CrucibleWyrmEntity.BODY / 2.0);
        if (wyrm.basin().alongside(wyrm.home(), mid, ALONGSIDE, level.getGameTime()) || ++waited >= MAX_WAIT) dive(level);
    }

    /** The dive tell: every bead flashes white and the lugs rattle. */
    void dive(ServerLevel level) {
        if (diving()) return;
        diveTell = WyrmRig.DIVE_TELL_TICKS;
        rollTell = 0;
        pairIn = 0;
        pairTell = 0;
        wyrm.act(Act.DIVE_TELL);
        WyrmRig.sound(level, wyrm.position(), WyrmRig.S_DIVE_TELL, 4.0F, 1.0F);
    }

    /** It is under: whoever is still aboard is caught, and it stays down a moment. */
    private void under(ServerLevel level) {
        for (Player p : riders(level)) shrug(level, p);
        end();
        wyrm.goUnder(UNDER_AFTER);
    }

    /** Every rider thrown at once (a phase change, the leash): each is caught onto footing. */
    void throwAll(ServerLevel level) {
        for (Player p : riders(level)) shrug(level, p);
        end();
    }

    void end() {
        riders.clear();
        window = 0;
        left = 0;
        total = 0;
        rollTell = 0;
        diveTell = 0;
        sinking = 0;
        waited = 0;
        last = false;
        pairIn = 0;
        pairTell = 0;
        wyrm.syncRide();
    }

    /** Whoever comes within reach of its lit back is aboard; the first aboard starts the ride. */
    private void board(ServerLevel level) {
        for (Player p : wyrm.players(CrucibleWyrmEntity.BODY + 8.0)) {
            if (riders.contains(p.getUUID()) || wyrm.director().inGrace(p.getUUID(), level.getGameTime())) continue;
            if (wyrm.offSpine(p.position()) > REACH || p.getY() < wyrm.getY() - 1.0) continue;
            if (riders.isEmpty()) {
                total = left = last ? lastTicks : length(wyrm.phase(), fromCoil);
                rollIn = last ? LAST_ROLL : ROLL_EVERY / 2;
                waited = 0;
                if (!last) wyrm.crabs().afterBoarding(level); // nothing else attacks on the last ride
            }
            riders.add(p.getUUID());
            wyrm.syncRide();
        }
    }

    /** A rider who walked off its back, fell or left is no longer aboard. */
    private void keep(ServerLevel level) {
        boolean changed = riders.removeIf(id -> {
            Player p = level.getPlayerByUUID(id);
            return p == null || !p.isAlive() || p.isSpectator() || wyrm.offSpine(p.position()) > HOLD
                    || p.getY() < wyrm.getY() - 0.5;
        });
        for (Player p : riders(level)) p.resetFallDistance();
        if (changed) wyrm.syncRide();
    }

    /** It rolls: crouching riders hold on, anyone standing is shrugged off. */
    void roll(ServerLevel level) {
        for (Player p : riders(level)) {
            if (!p.isCrouching()) shrug(level, p);
        }
        if (riders.isEmpty()) end();
    }

    /** The catch: the fin under {@code p} flicks them up and onto the nearest footing, for 10% and the grace window. */
    void shrug(ServerLevel level, Player p) {
        riders.remove(p.getUUID());
        wyrm.act(Act.SHRUG);
        WyrmRig.sound(level, p.position(), WyrmRig.S_SHRUG, 2.5F, 1.0F);
        Vec3 to = wyrm.basin().footing(wyrm.home(), p.position(), level.getGameTime());
        p.teleportTo(to.x, to.y + 0.1, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.resetFallDistance();
        wyrm.strike(p, Blow.SHRUG, CATCH, 0.0);
        wyrm.director().grace(p.getUUID(), level.getGameTime());
        wyrm.syncRide();
    }

    /** The lugs along its back, lit. */
    private void glow(ServerLevel level) {
        for (double arc = 1.0; arc <= CrucibleWyrmEntity.BODY; arc += 2.0) {
            Vec3 at = wyrm.spine().at(arc);
            level.sendParticles(WyrmRig.fx(WyrmRig.P_SPARK), at.x, wyrm.getY() + CrucibleWyrmEntity.BACK + 0.2, at.z, 1, 0.5, 0.1, 0.5, 0.0);
        }
    }
}
