package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_core.body.Grounding;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity.Blow;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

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
 *   the water, doubled beside a live spoke. Two opposite wedges in phase 3. A Grounding band halves it.</li>
 *   <li><b>Pools, causeways and the parapet</b> (#3453): each wedge's floor between radius {@link #POOL_FROM} and
 *   {@link #POOL_TO} is dug one deep and flooded, but for the spokes' busbars, a dry causeway one wide from the centre
 *   plate to each stand, and three 2 × 2 islands a wedge; a copper parapet {@link #PARAPET_UP} high rings it at radius
 *   {@link #PARAPET}. The floor it dug is put back as it was when the fight ends. Nothing it laid can be dug out while
 *   it stands ({@link TyrantGuard}). In Hollow the parapet is sealed: arcs run its top, and touching it takes 20% and
 *   throws you back in.</li>
 *   <li><b>Wiring</b> (#3453): a run of Fulgurium wire laid before the call from beside one stand to beside another
 *   links the two. A stand has one terminal, so stands link in pairs at most. A linked pair throws, springs back and
 *   trips together. A Busbar Lash or a Landfall across the run burns it through: sparks run it {@link #BURN} ticks
 *   first.</li>
 * </ul>
 * The plan's wheel is twice this size (spires at radius 24, pools 8 to 21, the parapet at 30); every radius here is
 * the plan's against slice 1's ring of 12.
 */
final class TyrantWheel {
    static final int SPIRES = ArcTyrantEntity.SPIRES, SPRING = 100, CLICKS_FROM = 25, SPOKE_TELL = 40, WATER_TELL = 30,
            WATER_TICKS = 60, THRONE_UP = 36;
    static final double STAND_IN = 5.5, STAND_ASIDE = 3.0, SPOKE_FROM = 3.0, SPOKE_HALF = 0.6, ON_STAND = 1.6;
    /** The pools' band, the dry strip a spoke's busbar and a causeway keep, the parapet's ring and height (#3453). */
    static final double POOL_FROM = 4.5, POOL_TO = 10.5, SPOKE_DRY = 0.75, STAND_DRY = 1.0, CAUSEWAY_HALF = 0.75, PARAPET = 15.0,
            PARAPET_TOUCH = 1.2;
    static final int PARAPET_UP = 3, ISLANDS = 3, BURN = 20, WIRE_MOST = 512;
    /** Each wedge's three islands: how far round the wedge (0 at its spoke, 1 at the next) and how far out. */
    private static final double[] ISLAND_TURN = {0.75, 0.60, 0.22}, ISLAND_OUT = {6.5, 9.5, 9.5};
    /** Against the Landfall's 25%: a live spoke's 20%, live water's 8% a second. */
    static final float SPOKE = 0.8F, WATER = 0.32F;
    private static final long FOR_THE_FIGHT = Long.MAX_VALUE;

    private final ArcTyrantEntity tyrant;
    private final FightBlocks.Laid laid = new FightBlocks.Laid((level, pos, early) -> {
        BlockState now = level.getBlockState(pos);
        if (now.is(Blocks.LIGHTNING_ROD) || now.is(Blocks.WAXED_CUT_COPPER) || now.is(Blocks.WAXED_COPPER_GRATE)
                || now.is(Blocks.LEVER) || now.is(Blocks.WAXED_COPPER_BULB) || now.is(Blocks.WAXED_OXIDIZED_CUT_COPPER)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16); // no shape update: a switch is not popped off as an item
        }
    });
    /** Each stand: ticks left grounded (0, live), and whether it is latched. */
    private final int[] thrown = new int[SPIRES];
    private final boolean[] latched = new boolean[SPIRES];
    private final Map<UUID, Long> stung = new HashMap<>();
    private boolean raised, latching, dead;
    /** The floor the pools dug, as it was. */
    private final Map<BlockPos, BlockState> floor = new HashMap<>();
    /** Wiring: each stand's partner (-1, none), who threw it last, the linked runs' cells by their pair (its lower
     *  stand), the cells a blow crossed, and ticks each pair's run still sparks before it burns through. */
    private final int[] partner = {-1, -1, -1, -1, -1, -1};
    private final UUID[] thrower = new UUID[SPIRES];
    private final Map<BlockPos, Integer> wires = new HashMap<>();
    private final Set<BlockPos> burnt = new HashSet<>();
    private final int[] burning = new int[SPIRES];
    /** Loaded mid-fight: the wiring is read from the world again on the next tick (it is not saved). */
    private boolean relinkOnTick;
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

    /** Whether {@code (dx, dz)} from the centre lies on the dry causeway from the centre plate to stand {@code i}. */
    static boolean onCauseway(int i, double dx, double dz) {
        Vec3 s = stand(Vec3.ZERO, i);
        double len = Math.hypot(s.x, s.z), ux = s.x / len, uz = s.z / len, along = dx * ux + dz * uz;
        return along >= 0.0 && along <= len && Math.abs(-dx * uz + dz * ux) <= CAUSEWAY_HALF;
    }

    /** Island {@code n} (0 to 2) of wedge {@code w}: its middle, from the centre. */
    static Vec3 island(int w, int n) {
        double a = bearing(w) + Math.PI * 2.0 / SPIRES * ISLAND_TURN[n];
        return new Vec3(Math.cos(a) * ISLAND_OUT[n], 0.0, Math.sin(a) * ISLAND_OUT[n]);
    }

    /**
     * Whether the floor cell {@code (dx, dz)} from the centre is pool: in the band, and not a spoke's busbar, a
     * causeway, a stand's ground or an island. The centre plate and the outer walk are dry.
     */
    static boolean pool(double dx, double dz) {
        double r = Math.hypot(dx, dz);
        if (r < POOL_FROM || r > POOL_TO) return false;
        Vec3 at = new Vec3(dx, 0.0, dz);
        for (int i = 0; i < SPIRES; i++) {
            double off = offSpoke(Vec3.ZERO, i, at);
            if (off >= 0.0 && off <= SPOKE_DRY) return false;
            if (onCauseway(i, dx, dz)) return false;
            Vec3 s = stand(Vec3.ZERO, i);
            if (Math.abs(dx - s.x) <= STAND_DRY && Math.abs(dz - s.z) <= STAND_DRY) return false;
            for (int n = 0; n < ISLANDS; n++) {
                Vec3 isle = island(i, n);
                // a 2 × 2 of whole cells: the cell its middle is in, and the next one along each way
                double ox = Math.floor(dx + 0.5) - Math.floor(isle.x), oz = Math.floor(dz + 0.5) - Math.floor(isle.z);
                if (ox >= 0.0 && ox <= 1.0 && oz >= 0.0 && oz <= 1.0) return false;
            }
        }
        return true;
    }

    /** Whether the cell {@code (dx, dz)} from the centre is the parapet's ring. */
    static boolean parapet(double dx, double dz) {
        return Math.abs(Math.hypot(dx, dz) - PARAPET) <= 0.5;
    }

    /**
     * Which stands pair, from which are joined by wire ({@code joined[i][j]}): a stand has one terminal, so each takes
     * the first stand round the wheel it is joined to that is still free. -1, unpaired.
     */
    static int[] pairs(boolean[][] joined) {
        int[] with = new int[joined.length];
        java.util.Arrays.fill(with, -1);
        for (int i = 0; i < joined.length; i++) {
            if (with[i] >= 0) continue;
            for (int j = i + 1; j < joined.length; j++) {
                if (with[j] >= 0 || !(joined[i][j] || joined[j][i])) continue;
                with[i] = j;
                with[j] = i;
                break;
            }
        }
        return with;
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

    /** Stand {@code i}'s wired partner, or -1. */
    int partner(int i) {
        return partner[i];
    }

    /** Who threw stand {@code i}'s breaker last (a wired partner's thrower threw both). */
    @Nullable UUID thrower(int i) {
        return thrower[i];
    }

    /** Whether the wheel laid the block at {@code pos}: it does not break while the fight runs. */
    boolean holds(BlockPos pos) {
        return raised && laid.has(pos);
    }

    /** Stand {@code i} is kicked back to live (its spring, a Trip, a Backfeed), and its wired partner with it. */
    void kick(ServerLevel level, int i) {
        kickOne(level, i);
        if (partner[i] >= 0 && grounded(partner[i])) kickOne(level, partner[i]);
    }

    private void kickOne(ServerLevel level, int i) {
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
        BlockPos mid = BlockPos.containing(c);
        int reach = (int) PARAPET + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (!parapet(dx, dz)) continue;
                for (int y = 0; y < PARAPET_UP; y++) put(level, mid.offset(dx, y, dz), Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState());
            }
        }
        flood(level, mid);
        link(level);
    }

    // ---- the pools ----

    /** A cell holds water beside it: a whole block. */
    private static boolean wall(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isCollisionShapeFullBlock(level, pos);
    }

    /**
     * Digs the pools one deep and floods them. A cell is dug only where the floor is a plain whole block with open
     * air over it and a whole block under it, and only if the pool about it holds its water: any cell with an open
     * side is left dry, and its neighbours after it, until what is left is tight.
     */
    private void flood(ServerLevel level, BlockPos mid) {
        Set<BlockPos> cells = new HashSet<>();
        int reach = (int) POOL_TO + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (!pool(dx, dz)) continue;
                BlockPos p = mid.offset(dx, -1, dz);
                if (!level.isLoaded(p)) continue;
                BlockState state = level.getBlockState(p);
                if (wall(level, p) && !state.hasBlockEntity() && state.getDestroySpeed(level, p) >= 0.0F
                        && wall(level, p.below()) && level.getBlockState(p.above()).isAir()) cells.add(p.immutable());
            }
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Iterator<BlockPos> it = cells.iterator(); it.hasNext(); ) {
                BlockPos p = it.next();
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos n = p.relative(side);
                    if (cells.contains(n) || wall(level, n)) continue;
                    it.remove();
                    changed = true;
                    break;
                }
            }
        }
        for (BlockPos p : cells) {
            floor.put(p, level.getBlockState(p));
            level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
        }
    }

    /** The fight ends: the floor the pools dug is put back as it was. */
    private void drain(ServerLevel level) {
        for (Map.Entry<BlockPos, BlockState> e : floor.entrySet()) {
            BlockState now = level.getBlockState(e.getKey());
            if (now.is(Blocks.WATER) || now.isAir()) level.setBlock(e.getKey(), e.getValue(), 2 | 16);
        }
        floor.clear();
    }

    // ---- the wiring ----

    private static boolean wire(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(TyrantRegistry.FULGURIUM_WIRE.get());
    }

    /** Whether floor cell {@code pos} is beside stand {@code i}'s 2 × 2 platform: where its terminal takes a wire. */
    private boolean atTerminal(int i, BlockPos pos) {
        BlockPos b = base(i);
        int dx = pos.getX() - b.getX(), dz = pos.getZ() - b.getZ();
        if (Math.abs(pos.getY() - b.getY()) > 1) return false;
        boolean inX = dx >= 0 && dx <= 1, inZ = dz >= 0 && dz <= 1;
        return (inX && (dz == -1 || dz == 2)) || (inZ && (dx == -1 || dx == 2));
    }

    /**
     * Reads the wire on the floor: follows each run from beside a stand, cell to cell (level, or a step up or down),
     * and pairs the stands a run joins ({@link #pairs}). Run again when a run burns through.
     */
    private void link(ServerLevel level) {
        wires.clear();
        boolean[][] joined = new boolean[SPIRES][SPIRES];
        @SuppressWarnings("unchecked")
        Set<BlockPos>[] runs = new Set[SPIRES];
        for (int i = 0; i < SPIRES; i++) {
            Set<BlockPos> seen = new HashSet<>();
            ArrayDeque<BlockPos> open = new ArrayDeque<>();
            BlockPos b = base(i);
            for (int dx = -1; dx <= 2; dx++) {
                for (int dz = -1; dz <= 2; dz++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        BlockPos p = b.offset(dx, dy, dz);
                        if (atTerminal(i, p) && wire(level, p) && seen.add(p)) open.add(p);
                    }
                }
            }
            while (!open.isEmpty() && seen.size() < WIRE_MOST) {
                BlockPos p = open.poll();
                for (int j = 0; j < SPIRES; j++) if (j != i && atTerminal(j, p)) joined[i][j] = true;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    for (int dy = -1; dy <= 1; dy++) {
                        BlockPos n = p.relative(side).above(dy);
                        if (level.isLoaded(n) && wire(level, n) && seen.add(n)) open.add(n);
                    }
                }
            }
            runs[i] = seen;
        }
        int[] with = pairs(joined);
        for (int i = 0; i < SPIRES; i++) {
            partner[i] = with[i];
            if (with[i] > i) for (BlockPos p : runs[i]) wires.put(p, i);
        }
    }

    /**
     * A blow crossed the floor (a Busbar Lash's lane, a Landfall's ring): every linked run with a cell that
     * {@code struck} holds for starts to spark, and burns through at those cells {@link #BURN} ticks on.
     */
    void scorch(ServerLevel level, Predicate<Vec3> struck) {
        for (Map.Entry<BlockPos, Integer> e : wires.entrySet()) {
            if (!struck.test(Vec3.atBottomCenterOf(e.getKey()))) continue;
            burnt.add(e.getKey());
            if (burning[e.getValue()] == 0) {
                burning[e.getValue()] = BURN;
                TyrantRig.sound(level, Vec3.atCenterOf(e.getKey()), TyrantRig.S_WIRE_BURN, 2.0F, 1.0F);
            }
        }
    }

    private void wiring(ServerLevel level) {
        boolean relink = relinkOnTick;
        relinkOnTick = false;
        for (int pair = 0; pair < SPIRES; pair++) {
            if (burning[pair] <= 0) continue;
            if (burning[pair] % 2 == 0) {
                for (Map.Entry<BlockPos, Integer> e : wires.entrySet()) {
                    if (e.getValue() != pair || tyrant.getRandom().nextInt(3) != 0) continue;
                    BlockPos p = e.getKey();
                    level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), p.getX() + 0.5, p.getY() + 0.2, p.getZ() + 0.5, 1, 0.2, 0.05, 0.2, 0.02);
                }
            }
            if (--burning[pair] > 0) continue;
            for (Iterator<BlockPos> it = burnt.iterator(); it.hasNext(); ) {
                BlockPos p = it.next();
                Integer of = wires.get(p);
                if (of == null || of != pair) continue;
                if (wire(level, p)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3); // burnt through: nothing drops
                it.remove();
            }
            relink = true;
        }
        if (relink) {
            link(level);
            burnt.removeIf(p -> !wires.containsKey(p));
        }
    }

    // ---- Hollow: the parapet seals ----

    private void seal(ServerLevel level, Vec3 c) {
        long now = level.getGameTime();
        if (now % 4 == 0) {
            for (int k = 0; k < 12; k++) {
                double a = tyrant.getRandom().nextDouble() * Math.PI * 2.0;
                level.sendParticles(TyrantRig.ARC, c.x + Math.cos(a) * PARAPET, c.y + PARAPET_UP + 0.2, c.z + Math.sin(a) * PARAPET, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        for (Player p : tyrant.players(ArcTyrantEntity.PRESENT)) {
            double dx = p.getX() - c.x, dz = p.getZ() - c.z, r = Math.hypot(dx, dz);
            if (r < PARAPET - PARAPET_TOUCH || r > PARAPET + PARAPET_TOUCH || p.getY() > c.y + PARAPET_UP + 2.0 || p.getY() < c.y - 1.0) continue;
            Long last = stung.get(p.getUUID());
            if (last != null && now - last < 20) continue;
            stung.put(p.getUUID(), now);
            // thrown back in: away from a point just outside them
            tyrant.strike(p, Blow.SPOKE, SPOKE, p.position().add(dx / r, 0.0, dz / r), 3.0);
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
        wiring(level);
        if (Resonance.hollow(level.getServer())) seal(level, c);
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
                Vec3 at = stand(c, i);
                Player by = level.getNearestPlayer(at.x, at.y + 1.0, at.z, 6.0, false);
                thrower[i] = by == null ? null : by.getUUID();
                TyrantRig.sound(level, at, TyrantRig.S_BREAKER_THROW, 3.0F, 1.0F);
                int with = partner[i];
                if (with >= 0 && !grounded(with)) { // its wired partner goes down with it
                    thrown[with] = SPRING;
                    latched[with] = latching;
                    thrower[with] = thrower[i];
                    show(level, with);
                    TyrantRig.sound(level, stand(c, with), TyrantRig.S_BREAKER_THROW, 3.0F, 1.1F);
                }
            } else if (!down && grounded(i) && lever.is(Blocks.LEVER)) {
                show(level, i); // a thrown breaker is not pulled back by hand: it springs, or is kicked
            }
            if (thrown[i] <= 0 || latched[i]) continue;
            // held while it lies at this spire's foot (or its wired partner's: a pair springs back together)
            if (tyrant.earthed() && (tyrant.spire() == i || tyrant.spire() == partner[i])) continue;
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
                float bite = doubled ? WATER * 2.0F : WATER;
                if (p instanceof ServerPlayer sp && Grounding.grounded(sp)) bite *= 0.5F; // a Grounding band halves it
                tyrant.strike(p, Blow.WATER, bite, p.position(), 0.0);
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
        drain(level);
        wires.clear();
        burnt.clear();
        for (int i = 0; i < SPIRES; i++) {
            partner[i] = -1;
            thrower[i] = null;
            burning[i] = 0;
        }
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
        ListTag dug = new ListTag();
        for (Map.Entry<BlockPos, BlockState> e : floor.entrySet()) {
            CompoundTag cell = new CompoundTag();
            cell.putLong("Pos", e.getKey().asLong());
            cell.put("Was", NbtUtils.writeBlockState(e.getValue()));
            dug.add(cell);
        }
        tag.put("WheelFloor", dug);
    }

    void load(CompoundTag tag) {
        laid.load(tag, "Wheel");
        raised = tag.getBoolean("WheelRaised");
        floor.clear();
        ListTag dug = tag.getList("WheelFloor", Tag.TAG_COMPOUND);
        for (int i = 0; i < dug.size(); i++) {
            CompoundTag cell = dug.getCompound(i);
            floor.put(BlockPos.of(cell.getLong("Pos")),
                    NbtUtils.readBlockState(tyrant.level().holderLookup(Registries.BLOCK), cell.getCompound("Was")));
        }
        relinkOnTick = raised;
    }

    /** For tests: stand {@code i} thrown (and latched, with {@code latch}). */
    void throwForTest(int i, boolean latch) {
        thrown[i] = SPRING;
        latched[i] = latch;
    }
}
