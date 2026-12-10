package com.cybersicilian.exile_legends.raids.defence;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile.rules.defence.Assault;
import com.cybersicilian.exile.rules.defence.EdgeWalk;
import com.cybersicilian.exile.rules.defence.Front;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.invasion.InvasionPlan;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Reads a town's edge the way raiders meet it (docs/invasions-and-defense.md, the weak points): on each of eight
 * bearings from a side, exile-rules' {@link EdgeWalk} walks in from the muster ring and reads the first barrier it meets
 * as a {@link Front}. A block is solid by its collision (plants and fluids aren't; logs and leaves are walked round, since
 * a tree is no wall), too hard for a breacher by {@link InvasionPlan#breakable}, too deep for a sapper at
 * {@link InvasionPlan#SAP_RESISTANCE} or as water or lava. A block in {@code #exile_legends:overhangs} (Exile Core's
 * barbed coping) whose lip leans out along the bearing is a lip in itself. A stretch whose foot an Exile Core listening
 * drum hears ({@code ListeningDrums.watched}) reads as heard, answered against sappers (#1946). Traps are the
 * {@code #exile_legends:traps} blocks (barbed wire) at a walker's feet on its way in, across a lane three blocks wide,
 * and the {@code #exile_legends:traps} entities (claymores) on that lane, each counted once (#1912). Guns are the
 * {@code #exile_legends:defence_turrets} block entities in reach. Loaded chunks only: nothing is generated, kept or
 * scanned block by block.
 */
public final class WallSurvey {
    /** Where the walk starts: the muster ring, where waves gather. */
    public static final int OUTER = 48;
    /** Where it stops: the town's middle, its hall. */
    public static final int INNER = 6;
    /** A turret covers a stretch within this many blocks of it: the arrow turret's reach. */
    public static final double REACH = Turrets.ARROW.range();
    /** The turrets a survey counts as guns: the pack's, MineTorio's and Guardian Beam Defense's. */
    public static final TagKey<Block> TURRETS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_legends", "defence_turrets"));
    /** Blocks a walker on the way in walks through and is cut or caught by: the killing ground (#1912). */
    public static final TagKey<Block> TRAPS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_legends", "traps"));
    /** Mines laid on the way in (Superb Warfare's claymore), counted with the trap blocks (#1912). */
    public static final TagKey<EntityType<?>> TRAP_ENTITIES = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("exile_legends", "traps"));
    /** Blocks whose own lip hangs out the way they face, so a climber can't get past them (#1907). */
    public static final TagKey<Block> OVERHANGS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_legends", "overhangs"));

    private WallSurvey() {
    }

    /** The town's eight stretches, side 0 at {@code first} (the herald's side) and each next an eighth round. */
    public static List<Front> read(ServerLevel level, BlockPos center, double first) {
        List<BlockPos> guns = armed(level, turrets(level, center));
        List<Front> out = new ArrayList<>(Approach.SIDES);
        for (int s = 0; s < Approach.SIDES; s++) out.add(front(level, center, Approach.angle(first, s), OUTER, INNER, guns));
        return List.copyOf(out);
    }

    /** One stretch: the walk in along {@code angle} (radians, 0 east) from {@code outer} blocks out to {@code inner}. */
    public static Front front(ServerLevel level, BlockPos center, double angle, int outer, int inner, List<BlockPos> guns) {
        return EdgeWalk.walk(new Ray(level, center, angle, guns), outer, inner);
    }

    /**
     * The fan of bearings across the side at {@code side} ({@link Assault#FAN}), each read with where its barrier
     * stands: what each role picks its stretch from (#1906).
     */
    public static List<EdgeWalk.Reach> fan(ServerLevel level, BlockPos center, double side, List<BlockPos> guns) {
        List<EdgeWalk.Reach> out = new ArrayList<>(Assault.FAN);
        for (int i = 0; i < Assault.FAN; i++) {
            out.add(EdgeWalk.meet(new Ray(level, center, Assault.bearing(side, i), guns), OUTER, INNER));
        }
        return List.copyOf(out);
    }

    /** One bearing read with where its barrier stands: the Command Post draws the stretch there (#1908). */
    public static EdgeWalk.Reach reach(ServerLevel level, BlockPos center, double angle, List<BlockPos> guns) {
        return EdgeWalk.meet(new Ray(level, center, angle, guns), OUTER, INNER);
    }

    /** The ground spot {@code r} blocks out from {@code center} along {@code angle}. */
    public static BlockPos out(ServerLevel level, BlockPos center, double angle, int r) {
        Ray ray = new Ray(level, center, angle, List.of());
        return ray.at(r, ray.ground(r));
    }

    /**
     * The turrets that count as guns (#1924): an Exile Core turret with nothing to fire in the containers touching it
     * doesn't. Other mods' turrets (MineTorio's, Guardian Beam's) can't be counted that way and always do.
     */
    public static List<BlockPos> armed(ServerLevel level, List<BlockPos> turrets) {
        return turrets.stream().filter(p -> com.cybersicilian.exile_core.defense.TurretBlock.rounds(level, p) != 0).toList();
    }

    /** The turrets among the block entities of the loaded chunks round a town. */
    public static List<BlockPos> turrets(ServerLevel level, BlockPos center) {
        List<BlockPos> out = new ArrayList<>();
        int cx = center.getX() >> 4, cz = center.getZ() >> 4, r = RaidManager.AIR_RADIUS;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockPos p : chunk.getBlockEntities().keySet()) {
                    if (chunk.getBlockState(p).is(TURRETS)) out.add(p.immutable());
                }
            }
        }
        return out;
    }

    /** One bearing's blocks as the walk asks for them: column {@code r} is {@code r} blocks out along {@code angle}. */
    private record Ray(ServerLevel level, BlockPos center, double angle, List<BlockPos> guns, Set<UUID> mines)
            implements EdgeWalk.Bearing {
        Ray(ServerLevel level, BlockPos center, double angle, List<BlockPos> guns) {
            this(level, center, angle, guns, new HashSet<>());
        }

        BlockPos at(int r, int y) {
            return new BlockPos(center.getX() + Mth.floor(Math.cos(angle) * r + 0.5), y,
                    center.getZ() + Mth.floor(Math.sin(angle) * r + 0.5));
        }

        @Override
        public boolean loaded(int r) {
            return level.isLoaded(at(r, center.getY()));
        }

        @Override
        public int ground(int r) {
            BlockPos p = at(r, center.getY());
            return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        }

        @Override
        public boolean solid(int r, int y) {
            BlockPos p = at(r, y);
            BlockState s = level.getBlockState(p);
            return !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !s.getCollisionShape(level, p).isEmpty();
        }

        @Override
        public double rise(int r, int y) {
            BlockPos p = at(r, y);
            VoxelShape shape = level.getBlockState(p).getCollisionShape(level, p);
            return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
        }

        @Override
        public boolean overhangs(int r, int y) {
            BlockState s = level.getBlockState(at(r, y));
            if (!s.is(OVERHANGS)) return false;
            if (!s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return true;
            Direction lip = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return lip.getStepX() * Math.cos(angle) + lip.getStepZ() * Math.sin(angle) > 0;
        }

        @Override
        public boolean fluid(int r, int y) {
            return !level.getFluidState(at(r, y)).isEmpty();
        }

        @Override
        public boolean hard(int r, int y) {
            BlockPos p = at(r, y);
            BlockState s = level.getBlockState(p);
            return !InvasionPlan.breakable(s.getDestroySpeed(level, p), s.getBlock().getExplosionResistance());
        }

        @Override
        public boolean deep(int r, int y) {
            BlockPos p = at(r, y);
            BlockState s = level.getBlockState(p);
            return !s.getFluidState().isEmpty() || s.getDestroySpeed(level, p) < 0
                    || s.getBlock().getExplosionResistance() >= InvasionPlan.SAP_RESISTANCE;
        }

        /** Trap blocks across the lane (the column and one either side of it) and mines on it not yet counted. */
        @Override
        public int traps(int r, int y) {
            BlockPos p = at(r, y);
            int sx = (int) Math.round(-Math.sin(angle)), sz = (int) Math.round(Math.cos(angle));
            int n = 0;
            for (int k = -1; k <= 1; k++) {
                BlockPos q = p.offset(sx * k, 0, sz * k);
                if (level.isLoaded(q) && level.getBlockState(q).is(TRAPS)) n++;
            }
            for (Entity e : level.getEntities((Entity) null, new AABB(p).inflate(1, 0, 1), t -> t.getType().is(TRAP_ENTITIES))) {
                if (mines.add(e.getUUID())) n++;
            }
            return n;
        }

        @Override
        public boolean heard(int r, int y) {
            return com.cybersicilian.exile_core.defense.ListeningDrums.watched(level, at(r, y));
        }

        @Override
        public int guns(int r, int y) {
            BlockPos p = at(r, y);
            int n = 0;
            for (BlockPos g : guns) if (g.distSqr(p) <= REACH * REACH) n++;
            return n;
        }
    }
}
