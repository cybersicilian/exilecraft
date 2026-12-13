package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.Blow;
import com.cybersicilian.exile_frontier.boss.wyrm.WyrmRig.Act;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Crucible Wyrm's Resonance modes (docs/bosses/17-crucible-wyrm.md § Resonance modes; #3453).
 * <ul>
 *   <li><b>Dissonant, the tide</b> (phase three, from {@link #TIDE_AT} of its health): every {@link #ROW_EVERY} ticks
 *   one row of the Strand's seaward edge goes to shallow glass, warned by a bell for the {@link #BELL} ticks before
 *   it, six rows at most ({@link WyrmBasin#tideIn}). Standing in the shallows burns {@link #SHALLOWS} a second;
 *   Pyrrhium boots wade it.</li>
 *   <li><b>Dissonant, cullet rain</b>: every {@link #CULLET_EVERY} ticks, never with a rider aboard, the Wyrm breaches
 *   straight up {@link #CULLET_UP} blocks ({@link #CULLET_TELL}-tick tell) and bursts its spent shells into a fall of
 *   glass shards: {@link #SHARDS} circles two blocks across glow on the Strand {@link #SHARD_TELL} ticks before each
 *   lands, for 15%. Every other one is at a player; the rest fall where the Strand is left.</li>
 *   <li><b>Hollow, fight from the Strand and it beaches there</b>: it watches where the group stands, a sample a
 *   second over the last {@link #WATCH} seconds. If more than half of that time was on the Strand, its breaches
 *   become beach lunges along the Strand ({@link #beaches}), each with the lunge's own 40-tick blister tell.</li>
 * </ul>
 * In Dissonant's last ride the rolls come in pairs ({@link WyrmRide}).
 */
final class WyrmModes {
    static final float TIDE_AT = 0.25F;
    static final int ROW_EVERY = 1200, BELL = 200, CULLET_EVERY = 400, CULLET_TELL = 40, CULLET_RUN = 30, SHARDS = 12,
            SHARD_TELL = 40, SHARD_EVERY = 4, WATCH = 60;
    static final double CULLET_UP = 25.0, SHARD_R = 1.0;
    /** Against the Breach's 30%: a shard's 15%, the shallows' 4% a second. */
    static final float SHARD = 0.5F, SHALLOWS = 0.13F;

    /** One falling shard: where, and ticks until it lands. */
    private static final class Shard {
        final Vec3 at;
        int in;

        Shard(Vec3 at, int in) {
            this.at = at;
            this.in = in;
        }
    }

    private final CrucibleWyrmEntity wyrm;
    private final List<Shard> shards = new ArrayList<>();
    /** Ticks into the tide's count toward its next row, and until the next cullet rain. */
    private int rowIn, culletIn = CULLET_EVERY / 2;
    private Leap rise;
    private int riseTick;
    /** Hollow's watch: each second's players on the Strand and players in all, newest last. */
    private final int[] onStrand = new int[WATCH], inAll = new int[WATCH];
    private int watched;

    WyrmModes(CrucibleWyrmEntity wyrm) {
        this.wyrm = wyrm;
    }

    // ---- the rule, plain ----

    /** Whether more than half of the watched player-seconds were on the Strand. */
    static boolean strandBound(int[] onStrand, int[] inAll) {
        int on = 0, all = 0;
        for (int i = 0; i < inAll.length; i++) {
            on += onStrand[i];
            all += inAll[i];
        }
        return all > 0 && on * 2 > all;
    }

    /** Whether the tide is running: Dissonant, phase three, at a quarter health or under. */
    static boolean tideRuns(boolean dissonant, int phase, float healthShare) {
        return dissonant && phase >= 3 && healthShare <= TIDE_AT;
    }

    // ---- the fight ----

    private boolean tide() {
        return tideRuns(Resonance.dissonant(wyrm.level().getServer()), wyrm.phase(), wyrm.getHealth() / wyrm.getMaxHealth());
    }

    /** Rising or falling in a cullet rain: its blows wait. */
    boolean rising() {
        return rise != null;
    }

    /** Hollow: the group has fought from the Strand, so its breaches come as beach lunges there. */
    boolean beaches() {
        return Resonance.hollow(wyrm.level().getServer()) && strandBound(onStrand, inAll);
    }

    /** Whether a cullet rain is due: the tide runs, nobody rides it, its wait is served. */
    boolean culletDue() {
        return tide() && culletIn <= 0 && rise == null && !wyrm.ride().ridden() && !wyrm.ride().boardable();
    }

    void tick(ServerLevel level) {
        Vec3 centre = wyrm.home();
        WyrmBasin basin = wyrm.basin();
        if (wyrm.tickCount % 20 == 0) watch(level, centre);
        if (rise != null) tickRise(level);
        tickShards(level);
        if (!tide()) return;
        if (culletIn > 0) culletIn--;
        if (basin.tide() < WyrmBasin.TIDE_MOST) {
            rowIn++;
            int left = ROW_EVERY - rowIn;
            if (left <= BELL && left % 20 == 0) { // the bell before the row goes, and the row it will take shown
                WyrmRig.sound(level, WyrmBasin.strand(centre, wyrm.position()), WyrmRig.S_FORGE_BELL, 4.0F, 0.8F);
                edge(level, centre, WyrmBasin.STRAND_FROM + basin.tide() + 0.5);
            }
            if (rowIn >= ROW_EVERY) {
                rowIn = 0;
                basin.tideIn();
                edge(level, centre, WyrmBasin.STRAND_FROM + basin.tide() - 0.5);
                WyrmRig.sound(level, WyrmBasin.strand(centre, wyrm.position()), WyrmRig.S_SLOP, 4.0F, 0.7F);
            }
        }
        if (basin.tide() > 0 && wyrm.tickCount % 20 == 0) {
            for (double row = 0.5; row < basin.tide(); row += 1.0) edge(level, centre, WyrmBasin.STRAND_FROM + row);
            for (Player p : wyrm.players(CrucibleWyrmEntity.PRESENT)) {
                if (p.onGround() && Math.abs(p.getY() - centre.y) < 2.0 && basin.inShallows(centre, p.position()) && !wades(p)) {
                    wyrm.strike(p, Blow.SLOP, SHALLOWS, 0.0);
                }
            }
        }
    }

    /** Pyrrhium boots wade the shallows. */
    private static boolean wades(Player p) {
        var boots = p.getItemBySlot(EquipmentSlot.FEET);
        return !boots.isEmpty() && BuiltInRegistries.ITEM.getKey(boots.getItem()).getPath().contains("pyrrhium");
    }

    /** Embers along one row of the Strand's edge. */
    private void edge(ServerLevel level, Vec3 centre, double radius) {
        for (double off = -WyrmBasin.STRAND_HALF; off <= WyrmBasin.STRAND_HALF; off += 1.5 / radius) {
            level.sendParticles(WyrmRig.fx(WyrmRig.P_EMBER), centre.x + Math.sin(off) * radius, centre.y + 0.15,
                    centre.z + Math.cos(off) * radius, 1, 0.2, 0.0, 0.2, 0.0);
        }
    }

    private void watch(ServerLevel level, Vec3 centre) {
        int at = watched++ % WATCH;
        onStrand[at] = 0;
        inAll[at] = 0;
        for (Player p : wyrm.players(CrucibleWyrmEntity.PRESENT)) {
            inAll[at]++;
            if (WyrmBasin.onStrand(centre, p.position())) onStrand[at]++;
        }
    }

    // ---- cullet rain ----

    /** The Wyrm's whole length rises straight up out of the glass and bursts its spent shells over the Strand. */
    boolean cullet(ServerLevel level, LivingEntity target) {
        if (!culletDue()) return false;
        if (!wyrm.director().admit(target.getUUID(), level.getGameTime(), CULLET_TELL + CULLET_RUN)) return false;
        culletIn = CULLET_EVERY;
        Vec3 from = wyrm.position();
        wyrm.act(Act.BREACH);
        WyrmRig.sound(level, from, WyrmRig.S_BREACH_TELL, 4.0F, 0.7F);
        wyrm.windUp(CULLET_TELL, new GroundMark(from, WyrmAttacks.RING, WyrmRig.KILN), () -> {
            rise = new Leap(from, from, CULLET_RUN, CULLET_UP);
            riseTick = 0;
        });
        return true;
    }

    private void tickRise(ServerLevel level) {
        Leap l = rise;
        l.carry(wyrm, ++riseTick);
        if (riseTick == l.ticks() / 2) burst(level); // at the top of its rise the shells burst
        if (riseTick < l.ticks()) return;
        Leap.release(wyrm);
        wyrm.setNoGravity(true); // it swims: it has no weight in the glass
        rise = null;
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), wyrm.getX(), wyrm.getY() + 0.5, wyrm.getZ(), 40, 2.5, 0.4, 2.5, 0.25);
    }

    /** The shells burst: twelve circles glow on the Strand, every other one under a player. */
    private void burst(ServerLevel level) {
        Vec3 centre = wyrm.home();
        WyrmRig.sound(level, wyrm.position(), WyrmRig.S_CULLET, 5.0F, 1.0F);
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SHARD), wyrm.getX(), wyrm.getY() + 2.0, wyrm.getZ(), 80, 2.0, 3.0, 2.0, 0.4);
        List<Player> players = wyrm.players(CrucibleWyrmEntity.PRESENT);
        for (int i = 0; i < SHARDS; i++) {
            Vec3 at;
            if (i % 2 == 0 && !players.isEmpty()) {
                at = players.get((i / 2) % players.size()).position();
            } else {
                double off = (wyrm.getRandom().nextDouble() * 2.0 - 1.0) * WyrmBasin.STRAND_HALF * 0.9;
                double r = WyrmBasin.STRAND_FROM + wyrm.basin().tide() + 1.0 + wyrm.getRandom().nextDouble() * 5.0;
                at = centre.add(Math.sin(off) * r, 0.0, Math.cos(off) * r);
            }
            shards.add(new Shard(at, SHARD_TELL + i * SHARD_EVERY));
        }
    }

    private void tickShards(ServerLevel level) {
        if (shards.isEmpty()) return;
        Set<UUID> struck = new HashSet<>();
        for (Iterator<Shard> it = shards.iterator(); it.hasNext();) {
            Shard s = it.next();
            s.in--;
            if (s.in % 4 == 0 && s.in > 0) {
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI * 2.0 * k / 8;
                    level.sendParticles(WyrmRig.KILN, s.at.x + Math.cos(a) * SHARD_R, s.at.y + 0.1, s.at.z + Math.sin(a) * SHARD_R,
                            1, 0.0, 0.0, 0.0, 0.0);
                }
                level.sendParticles(WyrmRig.fx(WyrmRig.P_SHARD), s.at.x, s.at.y + s.in * 0.5, s.at.z, 1, 0.1, 0.1, 0.1, 0.0);
            }
            if (s.in > 0) continue;
            it.remove();
            level.sendParticles(WyrmRig.fx(WyrmRig.P_SHARD), s.at.x, s.at.y + 0.3, s.at.z, 16, 0.6, 0.3, 0.6, 0.15);
            WyrmRig.sound(level, s.at, WyrmRig.S_SET, 1.5F, 1.6F);
            BossImpact.shake(level, s.at, 8.0, 0.15F, 4);
            for (Player p : wyrm.players(CrucibleWyrmEntity.PRESENT)) {
                if (Math.hypot(p.getX() - s.at.x, p.getZ() - s.at.z) <= SHARD_R + 0.3 && Math.abs(p.getY() - s.at.y) < 3.0
                        && struck.add(p.getUUID())) {
                    wyrm.strike(p, Blow.GLOB, SHARD, 0.0);
                }
            }
        }
    }

    /** Called off (a phase change, a wipe, its death): nothing of it is left in the air. */
    void cancel() {
        if (rise != null) {
            Leap.release(wyrm);
            wyrm.setNoGravity(true);
        }
        rise = null;
        shards.clear();
    }

    /** The fight is over without a kill: the tide goes out with the basin ({@link WyrmBasin#clear}). */
    void reset() {
        cancel();
        rowIn = 0;
        culletIn = CULLET_EVERY / 2;
        java.util.Arrays.fill(onStrand, 0);
        java.util.Arrays.fill(inAll, 0);
    }

    void save(CompoundTag tag) {
        tag.putInt("TideRow", rowIn);
    }

    void load(CompoundTag tag) {
        rowIn = tag.getInt("TideRow");
    }
}
