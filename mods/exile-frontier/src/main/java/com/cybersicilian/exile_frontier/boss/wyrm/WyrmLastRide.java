package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.wyrm.WyrmRig.Act;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The last ride (docs/bosses/17-crucible-wyrm.md § The memorable moment; #3453). At {@link #AT} of its health, with
 * only the head's glow left, the Wyrm beaches along the whole seaward edge of the Strand and every lug on its body
 * lights at once for {@link #WINDOW} ticks: the one time the whole group can board together. Then it runs for the sea
 * gate in the north wall with the group on its back, straight across the basin at its ride's pace.
 * <ul>
 *   <li><b>Shelves.</b> As the head passes, the glass on either side of its path sets into a shelf of dark glass two
 *   wide ({@link WyrmBasin#shelf}), so there is footing one step to the side of every bead all the way to the gate.</li>
 *   <li><b>Only the head can be hurt</b>, at full damage; the riders run the dark beads up the chain to it. Nothing
 *   else attacks; it rolls every {@link WyrmRide#LAST_ROLL} ticks (in Dissonant in pairs).</li>
 *   <li><b>The gate.</b> When the ride runs out it rams the grate ({@link #RAM_TELL} ticks; crouch to hold on, as for a
 *   roll) and the basin shakes. If the head still stands it gives the dive tell: the riders step onto the shelves or
 *   are caught onto them, it dives, goes back to phase three's blows for {@link #HOME} ticks while the shelves hold
 *   {@link #SHELF_HOLD} ticks for the walk home, then beaches for another last ride with its head's damage kept.</li>
 *   <li><b>The set.</b> When it dies, wherever it is, the glass sets round it ({@link #set}): its body's path is
 *   written as dark set glass between its shelves, a causeway the group walks home along. The body and shelves are
 *   kept by {@link WyrmMonument} and crumble after {@link WyrmMonument#STANDS} ticks (rule 5, finite early).</li>
 * </ul>
 */
final class WyrmLastRide {
    static final float AT = 0.10F;
    static final int WINDOW = 60, RAM_TELL = 30, HOME = 600, SHELF_HOLD = 400;
    /** Where it lies beached (south of the centre), where the sea gate stands (north), and its half length. */
    static final double BEACH_Z = WyrmBasin.STRAND_FROM - 1.5, GATE_Z = -28.0, HALF_BODY = CrucibleWyrmEntity.BODY / 2.0;
    /** A shelf's two rows, blocks out from the middle of its path on either side. */
    static final double[] SHELF_OUT = {2.0, 3.0};

    private static final int IDLE = 0, BEACHED = 1, RUNNING = 2, RAMMING = 3;

    private final CrucibleWyrmEntity wyrm;
    private int state, tick, homeIn;
    private Vec3 gate = Vec3.ZERO;

    WyrmLastRide(CrucibleWyrmEntity wyrm) {
        this.wyrm = wyrm;
    }

    // ---- the rule, plain ----

    /** Where its head lies beached about {@code centre}: the west end of the Strand's seaward edge. */
    static Vec3 beachHead(Vec3 centre) {
        return centre.add(-HALF_BODY, 0.0, BEACH_Z);
    }

    /** The sea gate's foot in the north wall. */
    static Vec3 gate(Vec3 centre) {
        return centre.add(0.0, 0.0, GATE_Z);
    }

    /** Ticks the swim from its beach to the gate takes at its ride's pace: the last ride's length. */
    static int rideTicks(Vec3 centre) {
        return Mth.ceil(beachHead(centre).distanceTo(gate(centre)) / CrucibleWyrmEntity.SWIM);
    }

    /** The shelf cells beside a head at {@code at} swimming {@code way} (a unit vector): two rows either side. */
    static List<Vec3> shelfBeside(Vec3 at, Vec3 way) {
        Vec3 side = new Vec3(-way.z, 0.0, way.x);
        List<Vec3> out = new ArrayList<>();
        for (double d : SHELF_OUT) {
            out.add(at.add(side.scale(d)));
            out.add(at.subtract(side.scale(d)));
        }
        return out;
    }

    // ---- the fight ----

    /** Beached with its lugs lit, running for the gate, or ramming it: nothing else of the fight goes on. */
    boolean active() {
        return state != IDLE;
    }

    /** It steers its own swim (the entity's lap is off). */
    boolean steering() {
        return state != IDLE;
    }

    /** Running for the gate or ramming it: only the head can be hurt. */
    boolean headOnly() {
        return state == RUNNING || state == RAMMING;
    }

    /** Whether it may beach for the last ride now: at 10%, phase three, free of every other blow, the wait served. */
    boolean due(ServerLevel level) {
        if (state != IDLE || homeIn > 0 || wyrm.phase() < 3 || wyrm.draining() || wyrm.under()) return false;
        if (wyrm.getHealth() / wyrm.getMaxHealth() > AT) return false;
        WyrmRide ride = wyrm.ride();
        return !wyrm.windingUp() && !wyrm.attacks().leaping() && !ride.ridden() && !ride.boardable() && !ride.diving()
                && !wyrm.coil().active() && !wyrm.players(CrucibleWyrmEntity.PRESENT).isEmpty();
    }

    /** It beaches along the Strand's seaward edge, head to the west, and every lug lights. */
    void begin(ServerLevel level) {
        Vec3 centre = wyrm.home(), head = beachHead(centre);
        wyrm.dropBlows();
        wyrm.attacks().cancel();
        wyrm.crabs().clear(level);
        wyrm.setPos(head.x, head.y, head.z);
        wyrm.face(head.add(-1.0, 0.0, 0.0));
        wyrm.spine().lay(head, new Vec3(1.0, 0.0, 0.0), false); // its whole length along the edge, east of its head
        gate = gate(centre);
        state = BEACHED;
        tick = 0;
        wyrm.act(Act.BEACH_LUNGE);
        WyrmRig.sound(level, centre.add(0.0, 0.0, BEACH_Z), WyrmRig.S_LUNGE_TELL, 4.0F, 0.7F);
        BossImpact.shake(level, head, 32.0, 0.5F, 14);
        wyrm.ride().openLast(level, WINDOW, rideTicks(centre));
    }

    void tick(ServerLevel level) {
        if (homeIn > 0) homeIn--;
        if (state == IDLE) return;
        tick++;
        WyrmRide ride = wyrm.ride();
        switch (state) {
            case BEACHED -> {
                if (tick < WINDOW) return;
                if (ride.ridden()) {
                    state = RUNNING;
                    tick = 0;
                    WyrmRig.sound(level, wyrm.position(), WyrmRig.S_RIDE, 4.0F, 0.8F);
                } else {
                    fail(level, false); // nobody boarded: it slides back into the glass
                }
            }
            case RUNNING -> {
                if (!ride.ridden()) { // every rider stepped off or was thrown: the ride is lost
                    fail(level, true);
                    return;
                }
                run(level);
            }
            case RAMMING -> {
                if (tick < RAM_TELL) return;
                ram(level);
            }
            default -> { }
        }
    }

    /** One tick of the run: the head a step nearer the gate, and the glass setting beside it. */
    private void run(ServerLevel level) {
        Vec3 at = wyrm.position(), to = gate.subtract(at).multiply(1.0, 0.0, 1.0);
        double d = to.length();
        if (d < 1.0E-3) return;
        Vec3 way = to.scale(1.0 / d);
        Vec3 next = d <= CrucibleWyrmEntity.SWIM ? gate : at.add(way.scale(CrucibleWyrmEntity.SWIM));
        wyrm.setDeltaMovement(Vec3.ZERO);
        wyrm.face(next.add(way));
        wyrm.setPos(next.x, at.y, next.z);
        for (Vec3 cell : shelfBeside(next, way)) wyrm.basin().shelf(level, wyrm.home(), cell, Long.MAX_VALUE);
        if (tick % 10 == 0) WyrmRig.sound(level, next, WyrmRig.S_SET, 1.5F, 1.2F);
    }

    /** The ride has run out at the gate ({@link WyrmRide}): the ram's tell, iron grinding. */
    void atGate(ServerLevel level) {
        if (state != RUNNING) return;
        state = RAMMING;
        tick = 0;
        wyrm.act(Act.GATE_RAM);
        WyrmRig.sound(level, gate, WyrmRig.S_GATE_RAM_TELL, 5.0F, 1.0F);
    }

    /** It rams the grate: the basin shakes, standing riders are thrown, and if the head still stands it dives. */
    private void ram(ServerLevel level) {
        WyrmRig.sound(level, gate, WyrmRig.S_GATE_RAM, 6.0F, 1.0F);
        BossImpact.shake(level, gate, 64.0, 0.9F, 24);
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), gate.x, gate.y + 2.0, gate.z, 80, 3.0, 2.0, 1.0, 0.3);
        wyrm.ride().roll(level); // crouch to hold on, as for a roll
        fail(level, true);
        if (wyrm.ride().ridden()) wyrm.ride().dive(level); // those still aboard step onto the shelves or are caught
    }

    /**
     * The ride is over and the head still stands: back to phase three's blows for {@link #HOME} ticks, the shelves
     * (if any were laid) holding {@link #SHELF_HOLD} for the walk home.
     */
    private void fail(ServerLevel level, boolean ran) {
        state = IDLE;
        tick = 0;
        homeIn = HOME;
        if (ran) wyrm.basin().shelvesUntil(level.getGameTime() + SHELF_HOLD);
        else wyrm.ride().end();
    }

    /** Called off (a wipe, the leash): no beach, no run. */
    void end() {
        state = IDLE;
        tick = 0;
        homeIn = 0;
    }

    /**
     * It has died: it stops dead and the glass sets round it. Its body's path is written as dark set glass two wide
     * and two high, and with its shelves handed to {@link WyrmMonument}, which crumbles them in time.
     */
    void set(ServerLevel level) {
        Vec3 centre = wyrm.home();
        wyrm.act(Act.FINAL_SET);
        WyrmRig.sound(level, wyrm.position(), WyrmRig.S_FINAL_SET, 5.0F, 1.0F);
        List<BlockPos> cells = new ArrayList<>(wyrm.basin().keepShelves(level));
        if (!wyrm.spine().empty() && wyrm.wreck().griefs(level)) {
            int y = Mth.floor(centre.y);
            for (double arc = 0.0; arc <= CrucibleWyrmEntity.BODY; arc += 0.5) {
                Vec3 on = wyrm.spine().at(arc), way = wyrm.spine().way(arc);
                Vec3 side = new Vec3(-way.z, 0.0, way.x).scale(0.5);
                for (int s = -1; s <= 1; s += 2) {
                    for (int up = 0; up < 2; up++) {
                        BlockPos pos = new BlockPos(Mth.floor(on.x + side.x * s), y + up, Mth.floor(on.z + side.z * s));
                        if (!level.getBlockState(pos).canBeReplaced()) continue;
                        level.setBlock(pos, Blocks.TINTED_GLASS.defaultBlockState(), 3);
                        cells.add(pos);
                    }
                }
            }
        }
        WyrmMonument.stand(level, cells);
        state = IDLE;
    }

    void save(CompoundTag tag) {
        tag.putInt("LastRideHome", homeIn);
    }

    /** A last ride cut short by a restart is lost (riders are not saved): it beaches again when it is free. */
    void load(CompoundTag tag) {
        homeIn = tag.getInt("LastRideHome");
        state = IDLE;
    }
}
