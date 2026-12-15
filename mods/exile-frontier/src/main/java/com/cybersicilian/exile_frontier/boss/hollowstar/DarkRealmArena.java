package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Force;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * The Hollow Star's ground (docs/bosses/20-hollow-star.md, "Summon and arena", #3200), laid round the Star where it is
 * summoned, in the plan's own coordinates (x across, z from the Landing's middle toward the Star, y over the field's
 * walking level):
 * <ul>
 *   <li><b>The Landing</b> (x and z -7..7): a slab of the Cannon's crown, deepslate and verdigris copper, its edge torn;
 *   the Homeward Ring (radius 5) is inlaid in it, with the four <b>key lamps</b> on its rim. The lamps light in the
 *   order the keys were taken when the fight starts, and fly to the bridge's tip when the Star opens.</li>
 *   <li><b>The field</b> (x -24..24, z 9..52): fourteen rubble islands topped at the walking level, in rows of three
 *   (13 across) and four (10 across), two to four blocks apart. Each has two outcrops 3 to 6 high, seven apart, with
 *   steps up their inner side and a lip on the Landing's side to stand under.</li>
 *   <li><b>Placed blocks are unmade:</b> a block a player sets in the arena cracks at once and crumbles
 *   {@link #CRUMBLE} ticks on. <b>Rubble can't be broken</b> while the Star lives (Nullium never can); the Landing's
 *   stone can.</li>
 *   <li><b>The advance:</b> rubble within 2 of where the Star's front face will be flashes through the turn's tell and
 *   is unmade as it steps. <b>The Opening</b> crushes every outcrop under its faces.</li>
 *   <li><b>The fight starts</b> when a player steps off the Landing, or {@link #START_AFTER} ticks after the first
 *   arrives. <b>Hollow's seal</b> shows as a black lattice on the wall near each player.</li>
 * </ul>
 * The ground is laid only into air, once, and again at a reseal (what the fight unmade grows back).
 */
final class DarkRealmArena {
    static final int LANDING_HALF = 7, START_AFTER = 600, CRUMBLE = 100, LAMP_GAP = 20, FLASH = 40, CRACK = 5;
    /** Every Star ticking on this server, for the block events (weakly held: a Star unloaded is forgotten). */
    private static final Set<HollowStarEntity> LIVE = Collections.newSetFromMap(new WeakHashMap<>());

    private record Island(int x0, int x1, int z0, int z1) {}

    /** An outcrop: its footprint, its height, and which way its island's middle lies (+1 or -1 along x). */
    private record Outcrop(int x0, int x1, int z0, int z1, int height, int inner) {}

    private static final List<Island> ISLANDS = islands();
    /** The key lamps on the Landing's ring (the first key's toward the Star, then round), and on the bridge's tip. */
    private static final int[][] LAMPS = {{0, 5}, {5, 0}, {0, -5}, {-5, 0}}, BRIDGE = {{-3, 29}, {3, 29}, {3, 25}, {-3, 25}};
    private static final BlockState[] LIT = {Blocks.OCHRE_FROGLIGHT.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState(),
            Blocks.SEA_LANTERN.defaultBlockState(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState()};
    private static final BlockState[] UNLIT = {Blocks.YELLOW_STAINED_GLASS.defaultBlockState(),
            Blocks.RED_STAINED_GLASS.defaultBlockState(), Blocks.BLUE_STAINED_GLASS.defaultBlockState(),
            Blocks.WHITE_STAINED_GLASS.defaultBlockState()};
    private static final BlockState LAMP_FOOT = Blocks.CHISELED_DEEPSLATE.defaultBlockState();

    private final HollowStarEntity star;
    /** Blocks players set in the fight: each crumbles at its time. */
    private final FightBlocks.Laid placed = new FightBlocks.Laid((level, pos, early) -> {
        level.destroyBlockProgress(crackId(pos), pos, -1);
        if (!level.getBlockState(pos).isAir()) level.destroyBlock(pos, false);
    });
    private final List<BlockPos> flashing = new ArrayList<>();
    private boolean off, laid, started, onBridge;
    private int arrived, lit, lampIn, flashLeft;

    DarkRealmArena(HollowStarEntity star) {
        this.star = star;
    }

    private static List<Island> islands() {
        List<Island> out = new ArrayList<>();
        int[] rows = {9, 21, 33, 44}; // each nine deep; three, three and two apart
        for (int r = 0; r < rows.length; r++) {
            int z0 = rows[r], z1 = z0 + 8;
            if (r % 2 == 0) {
                for (int x0 : new int[]{-23, -6, 11}) out.add(new Island(x0, x0 + 12, z0, z1)); // three of 13, four apart
            } else {
                for (int x0 : new int[]{-24, -11, 2, 15}) out.add(new Island(x0, x0 + 9, z0, z1)); // four of 10, three apart
            }
        }
        return List.copyOf(out);
    }

    /** An island's two outcrops: 3 wide on a 10-block island and 4 on a 13, their middles seven apart. */
    private static List<Outcrop> outcrops(Island i) {
        boolean wide = i.x1 - i.x0 >= 12;
        int w = wide ? 4 : 3, inset = wide ? 1 : 0, z0 = i.z0 + 3;
        return List.of(new Outcrop(i.x0 + inset, i.x0 + inset + w - 1, z0, z0 + 2, 3 + hash(i.x0, i.z0, 1) % 4, 1),
                new Outcrop(i.x1 - inset - w + 1, i.x1 - inset, z0, z0 + 2, 3 + hash(i.x1, i.z0, 2) % 4, -1));
    }

    private static int hash(int x, int z, int salt) {
        int h = x * 73428767 ^ z * 912931 ^ salt * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return h & 0x7fffffff;
    }

    private static BlockState rubble(int x, int y, int z) {
        int h = hash(x * 31 + y, z, 7) % 20;
        return (h < 12 ? Blocks.COBBLED_DEEPSLATE : h < 17 ? Blocks.DEEPSLATE : Blocks.TUFF).defaultBlockState();
    }

    static boolean isRubble(BlockState state) {
        return state.is(Blocks.COBBLED_DEEPSLATE) || state.is(Blocks.DEEPSLATE) || state.is(Blocks.TUFF);
    }

    private static int crackId(BlockPos pos) {
        return -1 - (pos.hashCode() & 0x3FFFFFFF);
    }

    // ---- where things are ----

    /** A block in the plan's coordinates: {@code px} across, {@code pz} from the Landing's middle toward the Star. */
    BlockPos at(int px, int y, int pz) {
        BlockPos o = BlockPos.containing(star.landing());
        Vec3 f = star.toLanding();
        int bx = (int) Math.round(-f.x), bz = (int) Math.round(-f.z);
        return new BlockPos(o.getX() + px * bz + pz * bx, o.getY() + y, o.getZ() + pz * bz - px * bx);
    }

    /** A block by the Star: {@code fwd} toward the Landing and {@code side} across from {@code centre}, at {@code y}. */
    private BlockPos by(Vec3 centre, int fwd, int side, int y) {
        Vec3 f = star.toLanding();
        return BlockPos.containing(centre.x + f.x * fwd - f.z * side, y, centre.z + f.z * fwd + f.x * side);
    }

    boolean onLanding(Vec3 at) {
        Vec3 l = star.landing();
        return Math.abs(at.x - l.x) <= LANDING_HALF + 0.5 && Math.abs(at.z - l.z) <= LANDING_HALF + 0.5;
    }

    boolean started() {
        return started;
    }

    /** For tests: no ground is laid (a GameTest's Star hangs in the air beside other tests). */
    void off() {
        off = true;
    }

    // ---- laying it ----

    private void put(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    private void lay(ServerLevel level) {
        for (int px = -LANDING_HALF; px <= LANDING_HALF; px++) {
            for (int pz = -LANDING_HALF; pz <= LANDING_HALF; pz++) {
                boolean edge = Math.max(Math.abs(px), Math.abs(pz)) == LANDING_HALF;
                if (edge && hash(px, pz, 5) % 4 == 0) continue; // torn through with the shot
                double r = Math.sqrt(px * px + pz * pz);
                Block top = Math.abs(r - HollowHoard.RING) < 0.5 ? Blocks.OXIDIZED_CUT_COPPER : edge ? Blocks.DEEPSLATE_TILES
                        : px == 0 || pz == 0 ? Blocks.WEATHERED_CUT_COPPER : Blocks.POLISHED_DEEPSLATE;
                put(level, at(px, -1, pz), top.defaultBlockState());
                put(level, at(px, -2, pz), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                if (!edge && hash(px, pz, 6) % 2 == 0) put(level, at(px, -3, pz), Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState());
            }
        }
        for (Island i : ISLANDS) island(level, i);
        setLamps(level);
    }

    private void island(ServerLevel level, Island i) {
        for (int px = i.x0; px <= i.x1; px++) {
            for (int pz = i.z0; pz <= i.z1; pz++) {
                int dx = Math.min(px - i.x0, i.x1 - px), dz = Math.min(pz - i.z0, i.z1 - pz);
                if (dx + dz == 0 || dx + dz == 1 && hash(px, pz, 3) % 2 == 0) continue; // its corners are worn round
                int depth = Math.min(2 + Math.min(dx, dz), 4 + hash(px, pz, 4) % 3);
                for (int d = 1; d <= depth; d++) put(level, at(px, -d, pz), rubble(px, -d, pz));
            }
        }
        for (Outcrop o : outcrops(i)) {
            for (int px = o.x0; px <= o.x1; px++) {
                for (int pz = o.z0; pz <= o.z1; pz++) column(level, px, pz, o.height);
                put(level, at(px, o.height - 1, o.z0 - 1), rubble(px, o.height - 1, o.z0 - 1)); // the lip, to stand under
            }
            // Steps up its inner side and round onto the Star's side, one block a step, the last against its top.
            int ix = o.inner > 0 ? o.x1 + 1 : o.x0 - 1;
            List<int[]> steps = new ArrayList<>();
            for (int pz = o.z0; pz <= o.z1 + 1; pz++) steps.add(new int[]{ix, pz});
            for (int k = 1; k <= o.x1 - o.x0 + 1; k++) steps.add(new int[]{ix - o.inner * k, o.z1 + 1});
            int from = o.height == 5 ? 1 : 0; // so the top step is never the corner one
            for (int k = 1; k < o.height; k++) {
                int[] cell = steps.get(from + k - 1);
                column(level, cell[0], cell[1], k);
            }
        }
    }

    private void column(ServerLevel level, int px, int pz, int height) {
        for (int y = 0; y < height; y++) put(level, at(px, y, pz), rubble(px, y, pz));
    }

    // ---- the key lamps ----

    private BlockPos lamp(int i) {
        int[] p = onBridge ? BRIDGE[i] : LAMPS[i];
        return at(p[0], onBridge ? 4 : 0, p[1]);
    }

    private void setLamps(ServerLevel level) {
        if (off) return;
        for (int i = 0; i < 4; i++) {
            Force f = star.forceAt(i);
            level.setBlock(lamp(i), LAMP_FOOT, Block.UPDATE_CLIENTS);
            level.setBlock(lamp(i).above(), (i < lit ? LIT : UNLIT)[f.ordinal()], Block.UPDATE_CLIENTS);
        }
    }

    private void clearLamps(ServerLevel level) {
        if (off) return;
        for (int i = 0; i < 4; i++) {
            for (BlockPos p : new BlockPos[]{lamp(i), lamp(i).above()}) {
                BlockState s = level.getBlockState(p);
                boolean ours = s == LAMP_FOOT;
                for (int k = 0; k < 4; k++) ours |= s == LIT[k] || s == UNLIT[k];
                if (ours) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** The Opening's last beat: the four lamps fly from the Landing to the bridge's tip and ring the new way home. */
    void lampsToBridge(ServerLevel level) {
        if (onBridge) return;
        List<Vec3> from = new ArrayList<>();
        for (int i = 0; i < 4; i++) from.add(Vec3.atCenterOf(lamp(i).above()));
        clearLamps(level);
        onBridge = true;
        lit = 4;
        setLamps(level);
        for (int i = 0; i < 4; i++) {
            Vec3 a = from.get(i), b = Vec3.atCenterOf(lamp(i).above());
            int n = (int) Math.ceil(a.distanceTo(b));
            for (int k = 0; k <= n; k++) {
                Vec3 p = a.lerp(b, k / (double) n).add(0.0, Math.sin(Math.PI * k / n) * 6.0, 0.0);
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            BossSound.play(level, b, HollowStarRig.S_STAR_HOME, 2.0F, 0.8F + 0.1F * i);
        }
    }

    // ---- the fight's start ----

    /** Whether the fight is on: it starts when a player steps off the Landing, or 600 ticks after the first arrives. */
    boolean begun(ServerLevel level, List<Player> fighters) {
        if (started) return true;
        if (fighters.isEmpty()) {
            arrived = 0;
            return false;
        }
        arrived++;
        if (arrived < START_AFTER && fighters.stream().allMatch(p -> onLanding(p.position()))) return false;
        start();
        return true;
    }

    /** The fight starts: the key lamps light one by one, in the order the keys were taken. */
    void start() {
        if (started) return;
        started = true;
        lit = 0;
        lampIn = LAMP_GAP;
    }

    // ---- every tick ----

    void tick(ServerLevel level, List<Player> fighters) {
        LIVE.add(star);
        if (!off && !laid) {
            lay(level);
            laid = true;
        }
        placed.tick(level);
        if (started && lit < 4 && !onBridge && --lampIn <= 0) {
            lampIn = LAMP_GAP;
            lit++;
            setLamps(level);
            if (!off) BossSound.play(level, Vec3.atCenterOf(lamp(lit - 1).above()), HollowStarRig.S_STAR_FREE, 3.0F, 0.7F + 0.15F * lit);
        }
        if (flashLeft > 0) flash(level);
        if (star.tickCount % 10 == 0 && star.sealedAt() != null) lattice(level, fighters, star.sealedAt());
    }

    // ---- placed blocks, and what can't be broken ----

    /** A player set a block in the arena: it cracks at once and crumbles 100 ticks on. */
    void notePlaced(ServerLevel level, BlockPos pos) {
        placed.lay(pos, level.getGameTime() + CRUMBLE);
        level.destroyBlockProgress(crackId(pos), pos, CRACK);
    }

    boolean placed(BlockPos pos) {
        return placed.has(pos);
    }

    /** Whether the block at {@code pos} is the arena's own and stands while the Star lives: its rubble. */
    boolean guards(BlockPos pos, BlockState state) {
        return star.isAlive() && isRubble(state) && !placed.has(pos) && star.inArena(Vec3.atCenterOf(pos));
    }

    private static List<HollowStarEntity> live(ServerLevel level) {
        return LIVE.stream().filter(s -> s.level() == level && s.isAlive() && !s.isRemoved()).toList();
    }

    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player p) || p.isCreative() || !(event.getLevel() instanceof ServerLevel level)) return;
        for (HollowStarEntity s : live(level)) {
            if (!s.inArena(Vec3.atCenterOf(event.getPos()))) continue;
            s.arena().notePlaced(level, event.getPos());
            return;
        }
    }

    /** A player breaks a block in the arena: what was placed in the fight comes away; the rubble stands. */
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer().isCreative() || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        for (HollowStarEntity s : live(level)) {
            if (s.arena().placed.forget(pos)) {
                level.destroyBlockProgress(crackId(pos), pos, -1);
                return;
            }
            if (s.arena().guards(pos, event.getState())) {
                event.setCanceled(true);
                return;
            }
        }
    }

    /** A blast in the arena spares the rubble too. */
    static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getAffectedBlocks().isEmpty()) return;
        for (HollowStarEntity s : live(level)) {
            event.getAffectedBlocks().removeIf(pos -> s.arena().guards(pos, level.getBlockState(pos)));
        }
    }

    // ---- what the Star unmakes ----

    /**
     * The Star is about to step toward the Landing, its centre to {@code centre}: the rubble it will stand in, and all
     * within 2 of where its front face will be, flashes {@link #FLASH} ticks (the turn's tell) and then is unmade.
     */
    void flashAhead(ServerLevel level, Vec3 centre) {
        flashing.clear();
        int y0 = star.fieldY();
        for (int fwd = -HollowHeart.HALF; fwd < HollowHeart.HALF + 2; fwd++) {
            for (int side = -HollowHeart.HALF; side < HollowHeart.HALF; side++) {
                for (int y = y0 - 8; y <= y0 + 8; y++) {
                    BlockPos p = by(centre, fwd, side, y);
                    if (isRubble(level.getBlockState(p)) && !placed.has(p)) flashing.add(p);
                }
            }
        }
        flashLeft = flashing.isEmpty() ? 0 : FLASH;
    }

    private void flash(ServerLevel level) {
        flashLeft--;
        if (flashLeft % 4 == 0) {
            for (BlockPos p : flashing) {
                if (level.getBlockState(p.above()).isAir()) {
                    level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SPARK), p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 1, 0.2, 0.0, 0.2, 0.0);
                }
            }
        }
        if (flashLeft > 0) return;
        for (BlockPos p : flashing) unmake(level, p, false);
        flashing.clear();
    }

    /** What still flashes is unmade now (the Star steps this tick). */
    void unmakeFlashing(ServerLevel level) {
        for (BlockPos p : flashing) unmake(level, p, false);
        flashing.clear();
        flashLeft = 0;
    }

    private void unmake(ServerLevel level, BlockPos p, boolean dust) {
        if (!isRubble(level.getBlockState(p))) return;
        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (dust) level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SHARD), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.05);
    }

    /**
     * The Opening: every outcrop under a falling face is crushed. The stretch {@code fwd0..fwd1} toward the Landing and
     * {@code side0..side1} across from the Star's centre loses its rubble from the walking level up.
     */
    void crush(ServerLevel level, int fwd0, int fwd1, int side0, int side1) {
        int y0 = star.fieldY();
        Vec3 c = star.centre();
        for (int fwd = fwd0; fwd < fwd1; fwd++) {
            for (int side = side0; side < side1; side++) {
                for (int y = y0; y <= y0 + 8; y++) unmake(level, by(c, fwd, side, y), (fwd + side + y) % 3 == 0);
            }
        }
    }

    // ---- Hollow's seal ----

    /** The seal's wall near each player, as a black lattice of Nullium. */
    private void lattice(ServerLevel level, List<Player> fighters, Vec3 centre) {
        double radius = HollowStarEntity.ARENA;
        for (Player p : fighters) {
            double dx = p.getX() - centre.x, dz = p.getZ() - centre.z;
            if (Math.sqrt(dx * dx + dz * dz) < radius - 16.0) continue;
            double toward = Math.atan2(dz, dx);
            for (int k = -8; k <= 8; k++) {
                double a = toward + k / radius;
                for (int h = 0; h < 6; h++) {
                    if (Math.floorMod(k + h, 2) != 0) continue;
                    level.sendParticles(HollowStarRig.DUST, centre.x + Math.cos(a) * radius, p.getY() - 1.0 + h * 0.8,
                            centre.z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    // ---- the reseal, and saving ----

    /** The reseal: the lamps go dark on the Landing, what was placed goes, and the ground is laid again whole. */
    void reset(ServerLevel level) {
        placed.undoAll(level);
        clearLamps(level);
        flashing.clear();
        flashLeft = 0;
        onBridge = false;
        started = false;
        lit = arrived = 0;
        laid = false;
    }

    void save(CompoundTag tag) {
        tag.putBoolean("ArenaOff", off);
        tag.putBoolean("ArenaLaid", laid);
        tag.putBoolean("Started", started);
        tag.putBoolean("LampsOnBridge", onBridge);
        tag.putInt("LampsLit", lit);
        placed.save(tag, "Placed");
    }

    void load(CompoundTag tag) {
        off = tag.getBoolean("ArenaOff");
        laid = tag.getBoolean("ArenaLaid");
        started = tag.getBoolean("Started");
        onBridge = tag.getBoolean("LampsOnBridge");
        lit = tag.getInt("LampsLit");
        placed.load(tag, "Placed");
    }
}
