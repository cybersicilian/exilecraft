package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity.Blow;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;

/**
 * The wheel the Arc Tyrant's current runs on (docs/bosses/18-arc-tyrant.md § Summon and arena; #3146), kept by the
 * Tyrant about its centre and laid when the fight begins, so it stands in the built Spire Forest and on any floor it is
 * called onto. Everything it lays goes when the fight ends ({@link FightBlocks.Laid}).
 * <ul>
 *   <li><b>Spires</b>: six columns of lightning rod on its ring, each under a 3 × 3 copper cap where it perches, and
 *   the throne spire at the centre, taller.</li>
 *   <li><b>Breaker stands</b>: by each spire, {@link #STAND_IN} blocks in toward the centre and {@link #STAND_ASIDE}
 *   clockwise of its spoke, a 2 × 2 copper platform with a knife switch (a lever) and a lamp (a copper bulb, lit while
 *   its spire is live). Throw the switch and the spire is <b>grounded</b>; it springs back to live after
 *   {@link #SPRING} ticks, its ratchet clicking five times in the last 25. A stand holds while the Tyrant lies earthed
 *   at its spire, and <b>latches</b> through a Crown Charge. No stand is under a Sag's chord or on a spoke.</li>
 *   <li><b>Spokes</b> (from phase 2): the six radials from radius {@link #SPOKE_FROM} to the spires. Two opposite ones
 *   are live at a time, walls of arcs two high; touching one takes 20% and throws you back the way you came. The pair
 *   moves on every 200 ticks (160 in phase 3), and the next pair brightens {@link #SPOKE_TELL} ticks before.</li>
 *   <li><b>Live Water</b> (every 300, 260, 240 ticks by phase): the wedge clockwise of its spire glows and ripples
 *   ({@link #WATER_TELL}), then whatever water lies in it is live for {@link #WATER_TICKS}: 8% a second to anyone in
 *   the water, doubled beside a live spoke. Two opposite wedges in phase 3.</li>
 * </ul>
 */
final class TyrantWheel {
    static final int SPIRES = ArcTyrantEntity.SPIRES, SPRING = 100, CLICKS_FROM = 25, SPOKE_TELL = 40, WATER_TELL = 30,
            WATER_TICKS = 60, THRONE_UP = 36;
    static final double STAND_IN = 5.5, STAND_ASIDE = 3.0, SPOKE_FROM = 3.0, SPOKE_HALF = 0.6, ON_STAND = 1.6;
    /** Against the Landfall's 25%: a live spoke's 20%, live water's 8% a second. */
    static final float SPOKE = 0.8F, WATER = 0.32F;
    private static final long FOR_THE_FIGHT = Long.MAX_VALUE;

    private final ArcTyrantEntity tyrant;
    private final FightBlocks.Laid laid = new FightBlocks.Laid((level, pos, early) -> {
        BlockState now = level.getBlockState(pos);
        if (now.is(Blocks.LIGHTNING_ROD) || now.is(Blocks.WAXED_CUT_COPPER) || now.is(Blocks.WAXED_COPPER_GRATE)
                || now.is(Blocks.LEVER) || now.is(Blocks.WAXED_COPPER_BULB)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16); // no shape update: a switch is not popped off as an item
        }
    });
    /** Each stand: ticks left grounded (0, live), and whether it is latched. */
    private final int[] thrown = new int[SPIRES];
    private final boolean[] latched = new boolean[SPIRES];
    private final Map<UUID, Long> stung = new HashMap<>();
    private boolean raised, latching, dead;
    /** The live pair of spokes (k and k + 3), ticks until it moves on; Live Water's wedge, its tell and its ticks. */
    private int pair, pairIn = 200, waterIn = 300, waterTell, waterFor, wedge;

    TyrantWheel(ArcTyrantEntity tyrant) {
        this.tyrant = tyrant;
    }

    // ---- geometry (plain arithmetic: the GameTests read it without a world) ----

    /** Spire {@code i}'s bearing about the centre, radians (the same the entity perches by). */
    static double bearing(int i) {
        return Math.PI * 2.0 * i / SPIRES;
    }

    /** Stand {@code i}'s middle, on the floor, about {@code centre}. */
    static Vec3 stand(Vec3 centre, int i) {
        double a = bearing(i), r = ArcTyrantEntity.SPIRE_RING - STAND_IN;
        return new Vec3(centre.x + Math.cos(a) * r - Math.sin(a) * STAND_ASIDE, centre.y,
                centre.z + Math.sin(a) * r + Math.cos(a) * STAND_ASIDE);
    }

    /** How far {@code at} is from spoke {@code i}'s line (level), or -1 when it is not alongside its length. */
    static double offSpoke(Vec3 centre, int i, Vec3 at) {
        double a = bearing(i), dx = at.x - centre.x, dz = at.z - centre.z;
        double along = dx * Math.cos(a) + dz * Math.sin(a);
        if (along < SPOKE_FROM || along > ArcTyrantEntity.SPIRE_RING - 1.0) return -1.0;
        return Math.abs(-dx * Math.sin(a) + dz * Math.cos(a));
    }

    /** The wedge {@code at} lies in: 0 to 5, wedge {@code i} between spoke {@code i} and the next one round. */
    static int wedgeOf(Vec3 centre, Vec3 at) {
        double a = Math.atan2(at.z - centre.z, at.x - centre.x);
        if (a < 0.0) a += Math.PI * 2.0;
        return Mth.clamp((int) (a / (Math.PI * 2.0 / SPIRES)), 0, SPIRES - 1);
    }

    /** Whether spoke {@code i} is one of live pair {@code pair}'s two. */
    static boolean inPair(int pair, int i) {
        return i % 3 == pair % 3;
    }

    static int spokeEvery(int phase) {
        return phase >= 3 ? 160 : 200;
    }

    static int waterEvery(int phase) {
        return phase >= 3 ? 240 : phase == 2 ? 260 : 300;
    }

    // ---- the breakers ----

    boolean raised() {
        return raised;
    }

    /** Spire {@code i} is grounded: its breaker is thrown. */
    boolean grounded(int i) {
        return thrown[i] > 0 || latched[i];
    }

    int groundedCount() {
        int n = 0;
        for (int i = 0; i < SPIRES; i++) if (grounded(i)) n++;
        return n;
    }

    /** Whether stand {@code i} has its switch (it was laid, and nobody has broken it). */
    boolean switched(ServerLevel level, int i) {
        return raised && level.getBlockState(lever(i)).is(Blocks.LEVER);
    }

    /** Whether {@code p} stands on stand {@code i}. */
    boolean onStand(Vec3 centre, int i, Player p) {
        Vec3 s = stand(centre, i);
        return Math.abs(p.getX() - s.x) <= ON_STAND && Math.abs(p.getZ() - s.z) <= ON_STAND && p.getY() >= s.y + 0.4
                && p.getY() <= s.y + 3.0;
    }

    /** Whether {@code p} stands on any grounded stand: the Crown Discharge's safe squares. */
    boolean onGroundedStand(Vec3 centre, Player p) {
        for (int i = 0; i < SPIRES; i++) if (grounded(i) && onStand(centre, i, p)) return true;
        return false;
    }

    /** A Crown Charge begins or ends: while it runs a thrown breaker latches. Ending, every stand goes live again. */
    void latching(ServerLevel level, boolean on) {
        latching = on;
        if (on) {
            for (int i = 0; i < SPIRES; i++) if (thrown[i] > 0) latched[i] = true;
        } else {
            for (int i = 0; i < SPIRES; i++) kick(level, i);
        }
    }

    /** The whole Ring Main is dark (a Crown Charge, the Grand Earthing): no spoke, no water. */
    void dead(boolean on) {
        dead = on;
        if (on) {
            waterTell = 0;
            waterFor = 0;
        }
    }

    /** Stand {@code i} is kicked back to live (its spring, a Trip, a Backfeed). */
    void kick(ServerLevel level, int i) {
        boolean was = grounded(i);
        thrown[i] = 0;
        latched[i] = false;
        show(level, i);
        if (was) TyrantRig.sound(level, stand(tyrant.centre(), i), TyrantRig.S_BREAKER_RETURN, 2.0F, 0.8F);
    }

    private BlockPos base(int i) {
        Vec3 s = stand(tyrant.centre(), i);
        return BlockPos.containing(s.x - 0.5, s.y, s.z - 0.5);
    }

    private BlockPos lever(int i) {
        return base(i).above();
    }

    private BlockPos lamp(int i) {
        return base(i).offset(1, 1, 1);
    }

    /** The stand's switch and lamp show what it is: the handle down and the lamp out while grounded. */
    private void show(ServerLevel level, int i) {
        boolean down = grounded(i);
        BlockState lever = level.getBlockState(lever(i));
        if (lever.is(Blocks.LEVER) && lever.getValue(LeverBlock.POWERED) != down) {
            level.setBlock(lever(i), lever.setValue(LeverBlock.POWERED, down), 3);
        }
        BlockState lamp = level.getBlockState(lamp(i));
        if (lamp.is(Blocks.WAXED_COPPER_BULB) && lamp.getValue(CopperBulbBlock.LIT) == down) {
            level.setBlock(lamp(i), lamp.setValue(CopperBulbBlock.LIT, !down), 3);
        }
    }

    // ---- laying ----

    /** The fight begins: the spires, the throne and the six stands go up. */
    void raise(ServerLevel level) {
        if (raised) return;
        raised = true;
        Vec3 c = tyrant.centre();
        column(level, BlockPos.containing(c), THRONE_UP);
        for (int i = 0; i < SPIRES; i++) {
            column(level, BlockPos.containing(tyrant.foot(i)), (int) ArcTyrantEntity.CAP_UP);
            BlockPos b = base(i);
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) put(level, b.offset(dx, 0, dz), Blocks.WAXED_CUT_COPPER.defaultBlockState());
            }
            put(level, lever(i), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
            put(level, lamp(i), Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true));
        }
    }

    /** A spire: lightning rods from the floor to a 3 × 3 cap whose top is {@code up} blocks above it. */
    private void column(ServerLevel level, BlockPos foot, int up) {
        for (int y = 0; y < up - 1; y++) put(level, foot.above(y), Blocks.LIGHTNING_ROD.defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) put(level, foot.offset(dx, up - 1, dz), Blocks.WAXED_COPPER_GRATE.defaultBlockState());
        }
    }

    private void put(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.isLoaded(pos) && level.getBlockState(pos).canBeReplaced()) laid.place(level, pos, state, FOR_THE_FIGHT);
    }

    // ---- its tick ----

    /** One server tick: the breakers' handles and springs, the live spokes, the live water. */
    void tick(ServerLevel level) {
        if (!raised) return;
        Vec3 c = tyrant.centre();
        breakers(level, c);
        if (dead) return;
        if (tyrant.phase() >= 2) spokes(level, c);
        if (!tyrant.earthed()) water(level, c);
    }

    private void breakers(ServerLevel level, Vec3 c) {
        for (int i = 0; i < SPIRES; i++) {
            BlockState lever = level.getBlockState(lever(i));
            boolean down = lever.is(Blocks.LEVER) && lever.getValue(LeverBlock.POWERED);
            if (down && !grounded(i)) { // someone threw it
                thrown[i] = SPRING;
                latched[i] = latching;
                show(level, i);
                TyrantRig.sound(level, stand(c, i), TyrantRig.S_BREAKER_THROW, 3.0F, 1.0F);
            } else if (!down && grounded(i) && lever.is(Blocks.LEVER)) {
                show(level, i); // a thrown breaker is not pulled back by hand: it springs, or is kicked
            }
            if (thrown[i] <= 0 || latched[i]) continue;
            if (tyrant.earthed() && tyrant.spire() == i) continue; // held while it lies at this spire's foot
            thrown[i]--;
            if (thrown[i] > 0 && thrown[i] <= CLICKS_FROM && thrown[i] % 5 == 0) {
                TyrantRig.sound(level, stand(c, i), TyrantRig.S_BREAKER_CLICK, 1.5F, 1.0F + (CLICKS_FROM - thrown[i]) / 50.0F);
            }
            if (thrown[i] == 0) kick(level, i);
        }
    }

    boolean spokeLive(int i) {
        return raised && !dead && tyrant.phase() >= 2 && inPair(pair, i);
    }

    private void spokes(ServerLevel level, Vec3 c) {
        if (--pairIn <= 0) {
            pair = (pair + 1) % 3;
            pairIn = spokeEvery(tyrant.phase());
        }
        if (pairIn == SPOKE_TELL) {
            for (int i = 0; i < SPIRES; i++) {
                if (inPair(pair + 1, i)) TyrantRig.sound(level, tyrant.foot(i), TyrantRig.S_SPOKE_RISE, 2.5F, 1.0F);
            }
        }
        long now = level.getGameTime();
        for (int i = 0; i < SPIRES; i++) {
            boolean live = inPair(pair, i), next = pairIn <= SPOKE_TELL && inPair(pair + 1, i);
            if (!live && !next) continue;
            double a = bearing(i);
            if (now % (live ? 2 : 6) == 0) {
                for (double r = SPOKE_FROM; r <= ArcTyrantEntity.SPIRE_RING - 1.0; r += live ? 0.75 : 1.5) {
                    level.sendParticles(TyrantRig.ARC, c.x + Math.cos(a) * r, c.y + (live ? 0.3 + tyrant.getRandom().nextDouble() * 1.7 : 0.15),
                            c.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            if (!live) continue;
            for (Player p : tyrant.players(ArcTyrantEntity.PRESENT)) {
                double off = offSpoke(c, i, p.position());
                if (off < 0.0 || off > SPOKE_HALF || p.getY() > c.y + 2.0 || p.getY() < c.y - 1.0) continue;
                Long last = stung.get(p.getUUID());
                if (last != null && now - last < 20) continue;
                stung.put(p.getUUID(), now);
                // thrown back the way they came: off the side of the line they are on, or were moving from
                double side = -(p.getX() - c.x) * Math.sin(a) + (p.getZ() - c.z) * Math.cos(a);
                Vec3 v = p.getDeltaMovement();
                double came = -(-v.x * Math.sin(a) + v.z * Math.cos(a));
                double sign = Math.abs(came) > 0.02 ? Math.signum(came) : side >= 0.0 ? 1.0 : -1.0;
                Vec3 from = p.position().subtract(-Math.sin(a) * sign, 0.0, Math.cos(a) * sign);
                tyrant.strike(p, Blow.SPOKE, SPOKE, from, 2.0);
            }
        }
    }

    private void water(ServerLevel level, Vec3 c) {
        if (waterTell > 0) {
            ripple(level, c, 4);
            if (--waterTell == 0) waterFor = WATER_TICKS;
            return;
        }
        if (waterFor > 0) {
            waterFor--;
            ripple(level, c, 8);
            if (waterFor % 20 != 0) return;
            for (Player p : tyrant.players(ArcTyrantEntity.PRESENT)) {
                if (!p.isInWater() || !wet(wedgeOf(c, p.position()))) continue;
                int w = wedgeOf(c, p.position());
                boolean doubled = tyrant.phase() == 2 && (spokeLive(w) || spokeLive((w + 1) % SPIRES));
                tyrant.strike(p, Blow.WATER, doubled ? WATER * 2.0F : WATER, p.position(), 0.0);
            }
            return;
        }
        if (--waterIn > 0) return;
        waterIn = waterEvery(tyrant.phase());
        wedge = tyrant.spire(); // the pool in front of its spire
        waterTell = WATER_TELL;
        TyrantRig.sound(level, tyrant.foot(tyrant.spire()), TyrantRig.S_WATER_FIZZ, 3.0F, 1.0F);
    }

    /** Whether wedge {@code w} is the live one (or, in phase 3, the one opposite it). */
    private boolean wet(int w) {
        return w == wedge || (tyrant.phase() >= 3 && w == (wedge + 3) % SPIRES);
    }

    private void ripple(ServerLevel level, Vec3 c, int count) {
        for (int n = 0; n < count; n++) {
            int w = tyrant.phase() >= 3 && tyrant.getRandom().nextBoolean() ? (wedge + 3) % SPIRES : wedge;
            double a = bearing(w) + tyrant.getRandom().nextDouble() * Math.PI * 2.0 / SPIRES;
            double r = SPOKE_FROM + tyrant.getRandom().nextDouble() * (ArcTyrantEntity.SPIRE_RING - SPOKE_FROM);
            level.sendParticles(TyrantRig.ARC, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    // ---- ending ----

    void clear(ServerLevel level) {
        laid.undoAll(level);
        raised = false;
        latching = false;
        dead = false;
        stung.clear();
        for (int i = 0; i < SPIRES; i++) {
            thrown[i] = 0;
            latched[i] = false;
        }
        pairIn = 200;
        waterIn = 300;
        waterTell = 0;
        waterFor = 0;
    }

    void save(CompoundTag tag) {
        laid.save(tag, "Wheel");
        tag.putBoolean("WheelRaised", raised);
    }

    void load(CompoundTag tag) {
        laid.load(tag, "Wheel");
        raised = tag.getBoolean("WheelRaised");
    }

    /** For tests: stand {@code i} thrown (and latched, with {@code latch}). */
    void throwForTest(int i, boolean latch) {
        thrown[i] = SPRING;
        latched[i] = latch;
    }
}
