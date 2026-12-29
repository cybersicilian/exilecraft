package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * The shrine's arena rules while the Engine is awake (docs/bosses/05-mossback-engine.md § Anti-cheese):
 * <ul>
 *   <li><b>Digging in.</b> No block of a shrine's arena breaks while its Engine is awake (the Foundry stone rule, scoped
 *   to the arena): only blocks a player placed in the fight, and the vines, come away.</li>
 *   <li><b>Blocks placed mid-fight</b> are noted ({@link #placed}); they never stop a burrow, whose furrow heaves up and
 *   crushes them (removed, no drop, {@link MossbackBurrow}). Only the piers' footings and the wall stop it.</li>
 *   <li><b>Explosions</b> spare the arena the same way ({@link #onDetonate}): a blast takes placed blocks and vines,
 *   nothing of the shrine.</li>
 *   <li><b>Digging in and pillaring</b>: vines sprout on whoever lingers below the floor or on a pier top
 *   ({@link MossbackLinger}).</li>
 *   <li><b>Hollow</b> seals the four arches with grown cogvine walls ({@code mossback_vine_wall}) for the whole fight,
 *   taken down when it ends, resets or is unloaded.</li>
 * </ul>
 * Arena rules hold for an Engine woken at a shrine; a spawn egg's Engine notes placed blocks but guards nothing.
 */
final class MossbackGuard {
    /** The arena's reach round the plinth: inside the wall's outer face, from its footings to well over its top. */
    static final double REACH = 21.6;
    private static final int BELOW = 5, ABOVE = 12;
    /** The arches: from the wall's inner face out, 3 wide and 4 high. */
    private static final int ARCH_FROM = 20, ARCH_TO = 21, ARCH_HALF = 1, ARCH_HIGH = 4;

    private final MossbackEngineEntity engine;
    private final MossbackLinger linger;
    private final Set<BlockPos> placed = new HashSet<>();
    private final FightBlocks.Laid walls = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).is(MossbackRegistry.MOSSBACK_VINE_WALL.get())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    });
    private boolean sealed;

    MossbackGuard(MossbackEngineEntity engine) {
        this.engine = engine;
        this.linger = new MossbackLinger(engine);
    }

    MossbackLinger linger() {
        return linger;
    }

    /** Whether a player placed the block at {@code pos} in this fight. */
    boolean placed(BlockPos pos) {
        return placed.contains(pos);
    }

    /** Notes a block a player set at {@code pos} (the place event; GameTests). */
    void notePlaced(BlockPos pos) {
        placed.add(pos.immutable());
    }

    /** The burrow crushes a placed block: gone, no drop. */
    void crush(ServerLevel level, BlockPos pos) {
        if (!placed.remove(pos)) return;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(MossbackRig.fx(MossbackRig.P_HEAVE), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                12, 0.4, 0.4, 0.4, 0.1);
    }

    /** The placed blocks standing in a lane from {@code from} to {@code to}, half {@code half} wide, at body height. */
    List<BlockPos> inLane(Vec3 from, Vec3 to, double half) {
        Vec3 run = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        double length = run.length();
        if (length < 1.0E-3) return List.of();
        Vec3 dir = run.scale(1.0 / length);
        return placed.stream().filter(p -> {
            double ox = p.getX() + 0.5 - from.x, oz = p.getZ() + 0.5 - from.z;
            double along = ox * dir.x + oz * dir.z, side = Math.abs(ox * dir.z - oz * dir.x);
            return along >= -0.5 && along <= length + 0.5 && side <= half + 0.5 && p.getY() >= Mth.floor(from.y)
                    && p.getY() <= Mth.floor(from.y) + 2;
        }).map(BlockPos::immutable).toList();
    }

    /** Each tick of the fight: Hollow's arch walls go up once it is awake and come down when it leaves Hollow. */
    void tick(ServerLevel level) {
        walls.tick(level);
        if (!engine.shrine()) return;
        linger.tick(level);
        if (engine.hollow() && !sealed) seal(level);
        else if (!engine.hollow() && sealed) open(level);
    }

    private void seal(ServerLevel level) {
        sealed = true;
        BlockPos c = BlockPos.containing(engine.centre());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Direction side = d.getClockWise();
            for (int r = ARCH_FROM; r <= ARCH_TO; r++) {
                for (int w = -ARCH_HALF; w <= ARCH_HALF; w++) {
                    for (int y = 0; y < ARCH_HIGH; y++) {
                        BlockPos pos = c.relative(d, r).relative(side, w).above(y);
                        if (!level.getBlockState(pos).isAir()) continue;
                        walls.place(level, pos, MossbackRegistry.MOSSBACK_VINE_WALL.get().defaultBlockState(), Long.MAX_VALUE);
                    }
                }
            }
        }
        MossbackRig.sound(level, engine.centre(), "vine_sprout", 3.0F, 0.6F);
    }

    /** The fight is over (won, reset, unloaded, or out of Hollow): the walls come down. */
    void open(ServerLevel level) {
        sealed = false;
        walls.undoAll(level);
    }

    /** The fight is over: the walls come down and placed blocks are ordinary blocks again. */
    void end(ServerLevel level) {
        open(level);
        placed.clear();
        linger.clear();
    }

    /** Whether {@code pos} lies in this Engine's arena. */
    boolean holds(BlockPos pos) {
        Vec3 c = engine.centre();
        double dx = pos.getX() + 0.5 - c.x, dz = pos.getZ() + 0.5 - c.z;
        return dx * dx + dz * dz <= REACH * REACH && pos.getY() >= c.y - BELOW && pos.getY() <= c.y + ABOVE;
    }

    void save(CompoundTag tag) {
        tag.put("Placed", new LongArrayTag(placed.stream().mapToLong(BlockPos::asLong).toArray()));
        walls.save(tag, "VineWalls");
    }

    void load(CompoundTag tag) {
        placed.clear();
        if (tag.contains("Placed", Tag.TAG_LONG_ARRAY)) {
            for (long l : tag.getLongArray("Placed")) placed.add(BlockPos.of(l));
        }
        walls.load(tag, "VineWalls"); // any left standing are undone at the fight's end
        sealed = false;                   // put up again (where they are gone) on its next tick in Hollow
    }

    // ---- the game's block events, for every awake Engine's arena ----

    private static List<MossbackEngineEntity> awakeAt(LevelAccessor level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return List.of();
        return ArenaIndex.nearby(server, MossbackEngineEntity.class, new AABB(pos).inflate(REACH + 2.0, 16.0, REACH + 2.0),
                e -> e.isAlive() && e.stance() != MossbackEngineEntity.Stance.DORMANT && e.guard().holds(pos));
    }

    /** A player sets a block in an awake arena: it is noted as placed. */
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        for (MossbackEngineEntity e : awakeAt(event.getLevel(), event.getPos())) e.guard().notePlaced(event.getPos());
    }

    /**
     * Strikes from a blast's list every block this shrine arena keeps: what a player placed in the fight, and the
     * vines, still blow (a placed block is no longer noted); the rest stands. True if it spared any.
     */
    boolean spare(ServerLevel level, List<BlockPos> blown) {
        if (!engine.shrine()) return false;
        return blown.removeIf(pos -> {
            if (!holds(pos)) return false;
            if (placed.remove(pos)) return false;
            return !(level.getBlockState(pos).getBlock() instanceof CogvineBlock);
        });
    }

    /** An explosion in an awake shrine arena: the arena's own blocks stand (the Foundry stone rule, as for breaking). */
    static void onDetonate(ExplosionEvent.Detonate event) {
        List<BlockPos> blown = event.getAffectedBlocks();
        if (blown.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        Vec3 at = event.getExplosion().center();
        for (MossbackEngineEntity e : ArenaIndex.nearby(level, MossbackEngineEntity.class,
                new AABB(at, at).inflate(REACH + 16.0, 24.0, REACH + 16.0),
                e -> e.isAlive() && e.stance() != MossbackEngineEntity.Stance.DORMANT)) {
            e.guard().spare(level, blown);
        }
    }

    /** A player breaks a block in an awake shrine arena: only what was placed in the fight, and vines, come away. */
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer().isCreative()) return;
        BlockPos pos = event.getPos();
        if (event.getState().getBlock() instanceof CogvineBlock) return;
        for (MossbackEngineEntity e : awakeAt(event.getLevel(), pos)) {
            if (e.guard().placed.remove(pos)) return;
            if (e.shrine()) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
