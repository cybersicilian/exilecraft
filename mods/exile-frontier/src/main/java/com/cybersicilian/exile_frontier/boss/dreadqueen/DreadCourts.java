package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.boss.RaisedAdds;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Dread Queen's courts (docs/bosses/29-dread-queen.md § Lever, § Attacks; #3113): four standards, each a colour,
 * each carried by one rider or, from the Levy on, by a pair. A standard <b>flies</b> while any of its riders is in the
 * saddle. With every seat of it empty it is <b>struck</b>: its cloth lies where the last knight fell, she staggers, and
 * the unseated knights fight on foot until they climb back. While it lies:
 * <ul>
 *   <li>a player who stands at the cloth {@link #TAKE} ticks <b>takes the colours</b> (a hand hold): the standard is
 *   gone for good, its knights and horses with it;</li>
 *   <li>from phase two the nearest thrall goes to lift it (Call the Banners), and the riders are back in the saddle
 *   the moment it gets there.</li>
 * </ul>
 * The Levy (phase two) calls every court out afresh, in pairs unless one player fights alone. Dissonant's Four Courts
 * has the horn call one colour at a time: only that court charges, and only its fall staggers her; another colour
 * unhorsed is back up at once. Under Hollow, the first time every standard is down at once a fifth rider comes out
 * under a white one and she is Commanding again.
 */
final class DreadCourts {
    static final int COURTS = 4, WHITE = 4;
    /** Each court's dye, by colour: crimson, azure, gold, green, and the Review's white. */
    static final int[] DYE = {0xB02E26, 0x3C44AA, 0xFED83D, 0x5E7C16, 0xF9FFFE};
    /** Ticks at the cloth that take the colours, and how near counts as at it. */
    static final int TAKE = 40;
    static final double TAKE_REACH = 2.0, RAISE_REACH = 2.0;
    /** A pair's second rider follows this far behind the first, in radians of the track. */
    static final double PAIR_GAP = 0.35;
    /** How far out the stable doors stand: the riders come in from there at a walk. */
    static final double DOOR = 20.0;
    /** The four stable doors' bearings about the hall's centre (the Hall of Standards cuts its doors on them). */
    static final double[] DOORS = {0.57, Math.PI - 0.57, Math.PI + 0.57, -0.57};
    static final String KNIGHT_TAG = "exile_frontier.queen_knight";
    static final int KNIGHT_CAP = 10;
    /** Dissonant: ticks from a called colour's fall to the next call, and between the horn's blasts. */
    static final int CALL_REST = 60, BLAST = 8;

    static final class Court {
        final int colour;
        final List<DreadRiderEntity> riders = new ArrayList<>();
        /** Where its struck cloth lies, or null while it flies (or was taken). */
        @Nullable Vec3 cloth;
        int hold;
        boolean taken;

        Court(int colour) {
            this.colour = colour;
        }

        boolean flying() {
            for (DreadRiderEntity r : riders) {
                if (r.isAlive() && r.mounted()) return true;
            }
            return false;
        }

        /** Down: struck and lying, or taken. A court never called out (the white one, most of the fight) is neither. */
        boolean down() {
            return taken || (!riders.isEmpty() && !flying());
        }
    }

    private final DreadQueenEntity queen;
    private final Court[] courts = new Court[COURTS + 1];
    private final RaisedAdds knights;
    private boolean hollowUsed;
    /** Dissonant: the colour the horn has called (-1 none), ticks to the next call, and blasts of this call left. */
    private int called = -1, callIn, blasts, blastIn;

    DreadCourts(DreadQueenEntity queen) {
        this.queen = queen;
        for (int i = 0; i < courts.length; i++) courts[i] = new Court(i);
        this.knights = new RaisedAdds(queen, KNIGHT_TAG, KNIGHT_CAP, DreadQueenEntity.PRESENT,
                () -> RaisedAdds.typeOr("iceandfire:dread_knight", EntityType.WITHER_SKELETON));
    }

    static boolean ours(@Nullable net.minecraft.world.entity.Entity e) {
        return RaisedAdds.ours(e, KNIGHT_TAG);
    }

    // ---- calling them out ----

    boolean called() {
        for (Court c : courts) {
            if (!c.riders.isEmpty() || c.taken) return true;
        }
        return false;
    }

    /**
     * Every court called out afresh (the summon, the Levy, the Review): its old riders and knights on foot go, its
     * colours hang again, and its riders come in from their stable door, two to a standard if {@code pairs}.
     */
    void levy(ServerLevel level, boolean pairs) {
        for (int i = 0; i < COURTS; i++) dismiss(level, courts[i]);
        knights.clear(level);
        for (int i = 0; i < COURTS; i++) {
            ride(level, courts[i], DOORS[i]);
            if (pairs) ride(level, courts[i], DOORS[i] - PAIR_GAP);
        }
    }

    /** The fifth rider, under the white standard: the Review's, and Hollow's counter. */
    void white(ServerLevel level) {
        Court c = courts[WHITE];
        dismiss(level, c);
        ride(level, c, Math.PI * 0.5);
    }

    void dismissWhite(ServerLevel level) {
        dismiss(level, courts[WHITE]);
    }

    private void ride(ServerLevel level, Court court, double angle) {
        Vec3 c = queen.centre();
        DreadRiderEntity rider = new DreadRiderEntity(FrontierRegistries.DREAD_RIDER.get(), level);
        rider.serve(queen, c, angle, court.colour);
        float yaw = (float) Math.toDegrees(angle) + 90.0F; // facing in, toward the dais
        rider.moveTo(c.x + Math.cos(angle) * DOOR, c.y, c.z + Math.sin(angle) * DOOR, yaw, 0.0F);
        level.addFreshEntity(rider);
        court.riders.add(rider);
    }

    private void dismiss(ServerLevel level, Court court) {
        for (DreadRiderEntity r : court.riders) {
            for (Mob m : knights.marked(level, r.getId())) m.discard();
            r.discard();
        }
        court.riders.clear();
        court.cloth = null;
        court.hold = 0;
        court.taken = false;
    }

    // ---- what the queen and her attacks ask ----

    List<DreadRiderEntity> riders() {
        List<DreadRiderEntity> out = new ArrayList<>();
        for (Court c : courts) out.addAll(c.riders);
        return out;
    }

    /** True while any standard flies. */
    boolean commanding() {
        for (Court c : courts) {
            if (c.flying()) return true;
        }
        return false;
    }

    /** How many standards are down at this moment (struck or taken), of those called out. */
    int down() {
        int n = 0;
        for (Court c : courts) {
            if (c.down()) n++;
        }
        return n;
    }

    /**
     * The riders she may send down a lane: in the saddle, sound of leg, not already charging; under Dissonant's Four
     * Courts only the called colour's.
     */
    List<DreadRiderEntity> free() {
        List<DreadRiderEntity> out = new ArrayList<>();
        for (Court c : courts) {
            if (queen.phase() >= 4 && called >= 0 && c.colour != called) continue;
            for (DreadRiderEntity r : c.riders) {
                if (r.isAlive() && r.mounted() && !r.charging() && !r.lame()) out.add(r);
            }
        }
        return out;
    }

    /** The colour the horn has called, or -1 (Dissonant's Four Courts). */
    int calledColour() {
        return called;
    }

    boolean mayRemount(DreadRiderEntity rider) {
        return !courts[court(rider)].taken;
    }

    private static int court(DreadRiderEntity rider) {
        return Math.max(0, Math.min(WHITE, rider.colour()));
    }

    // ---- unseating ----

    /**
     * A knight is out of the saddle: whoever she holds on her sword is dropped, the knight fights on foot where it
     * fell, and if that was its standard's last seat the standard is struck.
     */
    void unseated(ServerLevel level, DreadRiderEntity rider) {
        Court c = courts[court(rider)];
        queen.unseated(rider);
        knights.raise(level, rider.position(), rider.getId());
        if (queen.review().running()) queen.review().riderDown();
        if (c.flying() || c.taken) return;
        c.cloth = rider.position();
        c.hold = 0;
        level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_DUST), c.cloth.x, c.cloth.y + 0.4, c.cloth.z, 24, 0.6, 0.3, 0.6, 0.05);
        BossSound.play(level, c.cloth, "entity.dread_queen.cloth", 4.0F, 1.0F); // heard across the hall
        if (queen.review().running()) return; // the Review counts its own
        if (queen.phase() >= 4 && called >= 0 && c.colour != called) { // not the colour the horn called
            c.cloth = null;
            for (DreadRiderEntity r : c.riders) r.raise();
            return;
        }
        if (c.colour == called) {
            called = -1;
            callIn = CALL_REST;
        }
        queen.standardStruck();
    }

    /** A knight is back in the saddle: its knight on foot is gone, and its standard flies again. */
    void remounted(DreadRiderEntity rider) {
        Court c = courts[court(rider)];
        if (rider.level() instanceof ServerLevel level) {
            for (Mob m : knights.marked(level, rider.getId())) m.discard();
        }
        c.cloth = null;
        c.hold = 0;
    }

    // ---- every tick ----

    void tick(ServerLevel level) {
        for (Court c : courts) {
            c.riders.removeIf(r -> r.isRemoved());
            if (c.cloth == null || c.taken) continue;
            if (queen.tickCount % 5 == 0) {
                level.sendParticles(dust(c.colour), c.cloth.x, c.cloth.y + 0.3, c.cloth.z, 4, 0.5, 0.15, 0.5, 0.0);
            }
            take(level, c);
            if (!c.taken && queen.phase() >= 2) banners(level, c);
        }
        hollow(level);
        horn(level);
    }

    /** Taking the colours: a hand on the cloth for {@link #TAKE} ticks; it slips back twice as fast when let go. */
    private void take(ServerLevel level, Court c) {
        Vec3 cloth = c.cloth;
        boolean held = false;
        for (Player p : queen.players(DreadQueenEntity.PRESENT)) {
            if (p.distanceToSqr(cloth) <= TAKE_REACH * TAKE_REACH) {
                held = true;
                break;
            }
        }
        if (!held) {
            c.hold = Math.max(0, c.hold - 2);
            return;
        }
        if (c.hold % 10 == 0) {
            BossSound.play(level, cloth, "entity.dread_queen.colours", 1.5F, 0.8F + 0.2F * c.hold / 10);
            level.sendParticles(dust(c.colour), cloth.x, cloth.y + 1.0, cloth.z, 8, 0.3, 0.5, 0.3, 0.0);
        }
        if (++c.hold < TAKE) return;
        c.taken = true;
        c.cloth = null;
        level.sendParticles(dust(c.colour), cloth.x, cloth.y + 1.0, cloth.z, 40, 0.6, 0.8, 0.6, 0.0);
        BossSound.play(level, cloth, "entity.dread_queen.cloth", 4.0F, 0.6F);
        for (DreadRiderEntity r : c.riders) {
            for (Mob m : knights.marked(level, r.getId())) m.discard();
            r.fall(); // no colours, no court: knight and horse go down together
        }
    }

    /** Call the Banners: the nearest thrall makes for the cloth, and lifts it when it gets there. */
    private void banners(ServerLevel level, Court c) {
        Mob thrall = queen.thralls().nearest(level, c.cloth);
        if (thrall == null) return;
        if (thrall.distanceToSqr(c.cloth) <= RAISE_REACH * RAISE_REACH) {
            BossSound.play(level, c.cloth, "entity.dread_queen.command", 2.0F, 1.4F);
            c.cloth = null;
            c.hold = 0;
            for (DreadRiderEntity r : c.riders) r.raise();
        } else if (queen.tickCount % 10 == 0) {
            thrall.getNavigation().moveTo(c.cloth.x, c.cloth.y, c.cloth.z, 1.3);
        }
    }

    /**
     * Hollow's counter, once a fight: with all four standards down at once, a fifth rider comes out under a white one
     * (shown on the dais, with the horn) and she is Commanding again.
     */
    private void hollow(ServerLevel level) {
        if (hollowUsed || queen.review().running() || !Resonance.hollow(level.getServer())) return;
        int down = 0;
        for (int i = 0; i < COURTS; i++) {
            if (courts[i].down()) down++;
        }
        if (down < COURTS) return;
        hollowUsed = true;
        white(level);
        Vec3 at = queen.position();
        level.sendParticles(dust(WHITE), at.x, at.y + 3.0, at.z, 60, 1.2, 1.5, 1.2, 0.0);
        BossSound.play(level, at, "entity.dread_queen.command", 4.0F, 0.5F);
    }

    /**
     * Dissonant's Four Courts: with no colour called and a standard flying, the horn calls one: as many blasts as the
     * colour's place (one for crimson to four for green), and the dais and that court's riders wreathed in its dye.
     */
    private void horn(ServerLevel level) {
        if (queen.phase() < 4) {
            called = -1;
            return;
        }
        if (blasts > 0 && --blastIn <= 0) {
            blasts--;
            blastIn = BLAST;
            BossSound.play(level, queen.position(), "entity.dread_queen.horn", 4.0F, 0.8F + 0.1F * called);
        }
        if (called >= 0) {
            if (!courts[called].flying()) { // it fell some other way (its colours were taken)
                called = -1;
                callIn = CALL_REST;
            } else if (queen.tickCount % 10 == 0) {
                Vec3 at = queen.position();
                level.sendParticles(dust(called), at.x, at.y + 4.5, at.z, 6, 0.4, 0.3, 0.4, 0.0);
                for (DreadRiderEntity r : courts[called].riders) {
                    level.sendParticles(dust(called), r.getX(), r.getY() + 4.5, r.getZ(), 4, 0.3, 0.6, 0.3, 0.0);
                }
            }
            return;
        }
        if (callIn > 0) {
            callIn--;
            return;
        }
        List<Court> flying = new ArrayList<>();
        for (int i = 0; i < COURTS; i++) {
            if (courts[i].flying()) flying.add(courts[i]);
        }
        if (flying.isEmpty()) return;
        called = flying.get(queen.getRandom().nextInt(flying.size())).colour;
        blasts = called + 1;
        blastIn = 0;
    }

    static DustParticleOptions dust(int colour) {
        int rgb = DYE[Math.max(0, Math.min(DYE.length - 1, colour))];
        return new DustParticleOptions(new Vector3f((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F,
                (rgb & 0xFF) / 255.0F), 1.5F);
    }

    // ---- the fight's end ----

    /** She fell: her riders go down with her, and the knights on foot are gone. */
    void fall(ServerLevel level) {
        for (Court c : courts) c.riders.forEach(DreadRiderEntity::fall);
        knights.clear(level);
    }

    /** A reset: every rider back to its stable, every knight on foot gone. */
    void clear(ServerLevel level) {
        for (Court c : courts) dismiss(level, c);
        knights.clear(level);
    }

    boolean hollowUsed() {
        return hollowUsed;
    }

    void setHollowUsed(boolean used) {
        hollowUsed = used;
    }

    /** For tests: court {@code colour}'s riders. */
    List<DreadRiderEntity> ridersOf(int colour) {
        return courts[colour].riders;
    }

    /** For tests: whether court {@code colour}'s colours were taken, and where its cloth lies. */
    boolean taken(int colour) {
        return courts[colour].taken;
    }

    @Nullable Vec3 cloth(int colour) {
        return courts[colour].cloth;
    }
}
