package com.cybersicilian.exile_wilderness.world.landform;

import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * A microbiome's landform (#503): a cone, bowl, shaft, boulder stack, fallen log or vent field, or one of bare rock
 * ({@link RockShapes}), drawn from {@link LandformConfig}. The shape is centred on its chunk so it stays inside the 3x3 chunks a feature may write
 * (an {@code anchored} cone or bowl on the column its placement chose, drawn in only as far as that limit needs), and
 * its outline wobbles with the angle so no two are perfect circles.
 */
public class LandformFeature extends Feature<LandformConfig> {
    /** Farthest a write may reach from the chunk centre (the 3x3 chunk limit, one block spare). */
    private static final int REACH = 23;

    public LandformFeature() {
        super(LandformConfig.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<LandformConfig> ctx) {
        BlockPos o = ctx.origin();
        if (ctx.config().shape() == LandformConfig.Shape.FLOWSTONE) {
            boolean took = RockShapes.flowstone(ctx.level(), ctx.random(), ctx.config(), o);
            if (took) {
                ctx.config().site().ifPresent(kind -> LandformSite.record(ctx.level(), kind, o.getX(), o.getY(), o.getZ(),
                        ctx.config().radius().getMaxValue()));
            }
            return took;
        }
        Site s = new Site(ctx.level(), ctx.random(), ctx.config(), o);
        if (onSurfaceStructure(s)) {
            return false;
        }
        if (standsOnLand(s.c) && (Drainage.nearWater(s.level.getLevel(), s.x, s.z, foot(s))
                || s.c.shape() == LandformConfig.Shape.BOULDERS && !footed(s))) {
            return false;
        }
        switch (s.c.shape()) {
            case CONE -> cone(s);
            case BOWL -> bowl(s, false);
            case SHAFT -> bowl(s, true);
            case BOULDERS -> boulders(s);
            case LOG -> log(s);
            case VENTS -> vents(s);
            case TERRACES -> RockShapes.terraces(s);
            case COLUMN -> RockShapes.columns(s);
            case HEDGE -> hedge(s);
            case ARCH -> RockShapes.arch(s);
            case RING -> ring(s);
            case ALCOVE -> {
                if (!CliffShapes.alcove(s)) {
                    return false;
                }
            }
            case CURTAIN -> {
                if (!CliffShapes.curtain(s)) {
                    return false;
                }
            }
            case SNAG -> TreeShapes.snag(s);
            case DAM, CUT_BANK -> {
                return false; // built by the drainage pass on the plan's streams (StreamWorks), never placed
            }
            case FLOWSTONE -> throw new IllegalStateException("placed in its cave, not at the chunk's centre");
        }
        if (s.c.thaw()) {
            thaw(s);
        }
        s.c.site().ifPresent(kind -> LandformSite.record(s.level, kind, s.x, s.y0, s.z, s.r));
        return true;
    }

    /**
     * A landform built up out of dry ground, which must keep clear of the drainage plan's water and the valley sides it
     * cuts: the carve runs after every feature, so one built there was cut from under and left floating over the river
     * (Ian, 2026-12-12). Hollows and shafts are left out (crater lakes and kettle ponds stand on the plan's own lakes),
     * so are cones that hold a spring (spring heads stand at the plan's springs), and the shapes built into cliffs,
     * caves or the streams themselves.
     */
    private static boolean standsOnLand(LandformConfig c) {
        return switch (c.shape()) {
            case BOWL, SHAFT, FLOWSTONE, ALCOVE, CURTAIN, DAM, CUT_BANK -> false;
            case CONE -> c.fluid().isEmpty();
            default -> true;
        };
    }

    /**
     * Whether a surface structure (a market, village, capital or gate) stands where the landform would write: a loess
     * pillar was raised through a Wayworks market street on seed 27 (#3446), since features run after structures and
     * never looked. Read from the structure references the chunks under its footprint already hold (a start's whole
     * bounds), never from the server level, which a worldgen thread must not block on.
     */
    private static boolean onSurfaceStructure(Site s) {
        int reach = Math.min(REACH, foot(s));
        for (int cx = (s.x - reach) >> 4; cx <= (s.x + reach) >> 4; cx++) {
            for (int cz = (s.z - reach) >> 4; cz <= (s.z + reach) >> 4; cz++) {
                for (Structure structure : s.level.getChunk(cx, cz).getAllReferences().keySet()) {
                    if (structure.step() == GenerationStep.Decoration.SURFACE_STRUCTURES) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** How far from its centre a landform may write: a boulder stack's footprint drifts up to four blocks as it rises. */
    private static int foot(Site s) {
        return s.c.shape() == LandformConfig.Shape.BOULDERS
                ? Math.max(s.span, (int) Math.ceil(Math.max(2, s.r) * 1.15) + 5) : s.span;
    }

    /**
     * Whether the bottom boulder of a stack sits on the ground: under no more than a sixth of its footprint does the
     * ground fall away two or more blocks below its underside. On a ledge or a cliff's lip the stack hung half in the
     * air.
     */
    private static boolean footed(Site s) {
        int br = Math.max(2, s.r);
        double rx = br * 1.15;
        double ry = br * 0.85;
        double cy = s.ground(s.x, s.z) + s.r * 0.3;
        int cells = 0;
        int open = 0;
        for (int dx = -(int) rx; dx <= rx; dx++) {
            for (int dz = -(int) rx; dz <= rx; dz++) {
                double v = (dx * dx + dz * dz) / (rx * rx);
                if (v > 1) {
                    continue;
                }
                cells++;
                double underside = cy - ry * Math.sqrt(1 - v);
                if (s.ground(s.x + dx, s.z + dz) < underside - 2) {
                    open++;
                }
            }
        }
        return open * 6 <= cells;
    }

    /** Where one landform stands: its centre, ground height there, radius and the wobble of its outline. */
    static final class Site {
        final WorldGenLevel level;
        final RandomSource random;
        final LandformConfig c;
        final int x;
        final int z;
        final int y0;
        final int r;
        /** How far loops look from the centre: the wobbly outline and a little round it, within the write limit. */
        final int span;
        private final double phaseA;
        private final double phaseB;

        /**
         * At its chunk's centre, or anchored at the origin its placement chose (cone and bowl only), drawn in toward the
         * centre just far enough that its span (and the one block past it some shapes touch) stays within REACH.
         */
        Site(WorldGenLevel level, RandomSource random, LandformConfig c, BlockPos origin) {
            this.level = level;
            this.random = random;
            this.c = c;
            this.r = Math.min(c.radius().sample(random), LandformConfig.MAX_RADIUS);
            this.span = Math.min(REACH, (int) Math.ceil(r * 1.5) + 1);
            int cx = (origin.getX() & ~15) + 8;
            int cz = (origin.getZ() & ~15) + 8;
            boolean anchors = c.anchored() && (c.shape() == LandformConfig.Shape.CONE || c.shape() == LandformConfig.Shape.BOWL);
            int slack = anchors ? Math.max(0, REACH - span - 1) : 0;
            this.x = cx + Mth.clamp(origin.getX() - cx, -slack, slack);
            this.z = cz + Mth.clamp(origin.getZ() - cz, -slack, slack);
            this.phaseA = random.nextDouble() * Math.PI * 2;
            this.phaseB = random.nextDouble() * Math.PI * 2;
            this.y0 = ground(x, z);
        }

        /** Top solid block of the column (ocean floor heightmap, so water and plants don't count). */
        int ground(int px, int pz) {
            return level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, px, pz) - 1;
        }

        /** Distance from the centre over the outline's radius at that angle: under 1 is inside. */
        double d(int dx, int dz) {
            double a = Math.atan2(dz, dx);
            double edge = r * (1 + 0.12 * Math.sin(3 * a + phaseA) + 0.06 * Math.sin(5 * a + phaseB));
            return Math.sqrt(dx * dx + dz * dz) / Math.max(1, edge);
        }

        void set(BlockPos pos, BlockState state) {
            level.setBlock(pos, state, 2);
        }

        BlockState pick(BlockStateProvider provider, BlockPos pos) {
            return provider.getState(random, pos);
        }

        /** Top solid block at or below {@code from}, through air, plants and fluids. */
        int surface(int px, int pz, int from) {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(px, from, pz);
            for (int i = 0; i < 48 && !level.getBlockState(p).blocksMotion(); i++) {
                p.move(Direction.DOWN);
            }
            return p.getY();
        }

        /** Dressing on the solid top of a column, if it fits and survives there. */
        void dress(int px, int pz, int from) {
            if (c.dressing().isEmpty() || random.nextFloat() >= c.dressingChance()) {
                return;
            }
            BlockPos above = new BlockPos(px, surface(px, pz, from) + 1, pz);
            BlockState state = pick(c.dressing().get(), above);
            if (level.isEmptyBlock(above) && state.canSurvive(level, above)) {
                set(above, state);
            }
        }
    }

    /** A cone: body from the ground up its slope, a crater at the top, a throat of inner beneath it. */
    private static void cone(Site s) {
        int h = s.c.height().sample(s.random);
        int crater = Math.max(2, h / 5);
        int rimY = s.y0 + (int) Math.round(h * Math.pow(0.7, 1.15)) - 1;
        for (int dx = -s.span; dx <= s.span; dx++) {
            for (int dz = -s.span; dz <= s.span; dz++) {
                double d = s.d(dx, dz);
                if (d > 1) {
                    continue;
                }
                int px = s.x + dx;
                int pz = s.z + dz;
                double rise = h * Math.pow(1 - d, 1.15) - (d < 0.3 ? crater * (1 - d / 0.3) : 0);
                int top = s.y0 + (int) Math.round(rise);
                for (int y = s.ground(px, pz) + 1; y <= top; y++) {
                    BlockPos pos = new BlockPos(px, y, pz);
                    s.set(pos, s.pick(s.c.body(), pos));
                }
                if (dx * dx + dz * dz <= 2) {
                    for (int y = s.y0 - 8; y <= top; y++) {
                        BlockPos pos = new BlockPos(px, y, pz);
                        s.set(pos, s.pick(s.c.inner(), pos));
                    }
                }
                if (d < 0.3 && s.c.fluid().isPresent()) {
                    for (int y = top + 1; y <= rimY; y++) {
                        s.set(new BlockPos(px, y, pz), s.c.fluid().get());
                    }
                } else if (d >= 0.3) {
                    s.dress(px, pz, top + 1);
                }
            }
        }
        s.c.fluid().ifPresent(fluid -> spill(s, fluid, rimY));
    }

    /** A notch from the crater out through the rim, so the crater's spring runs down one side. */
    private static void spill(Site s, BlockState fluid, int rimY) {
        double a = s.random.nextDouble() * Math.PI * 2;
        for (double t = 0.25 * s.r; t <= s.r + 1; t += 0.5) {
            int px = s.x + (int) Math.round(Math.cos(a) * t);
            int pz = s.z + (int) Math.round(Math.sin(a) * t);
            for (int y = rimY; y <= rimY + 12; y++) {
                s.set(new BlockPos(px, y, pz), Blocks.AIR.defaultBlockState());
            }
        }
        BlockPos source = new BlockPos(s.x + (int) Math.round(Math.cos(a) * 0.25 * s.r), rimY,
                s.z + (int) Math.round(Math.sin(a) * 0.25 * s.r));
        s.set(source, fluid);
        s.level.scheduleTick(source, fluid.getFluidState().getType(), 1);
    }

    /** A hollow (deepest in the middle) or a shaft (straight down), floored with inner, shored with body. */
    private static void bowl(Site s, boolean shaft) {
        int depth = s.c.height().sample(s.random);
        int rim = s.c.rim().sample(s.random);
        int rimLow = s.y0;
        for (int dx = -s.span; dx <= s.span; dx++) {
            for (int dz = -s.span; dz <= s.span; dz++) {
                double d = s.d(dx, dz);
                if (d >= 0.85 && d <= 1) {
                    rimLow = Math.min(rimLow, s.ground(s.x + dx, s.z + dz));
                }
            }
        }
        int water = shaft ? s.y0 - depth + 2 : rimLow - 1;
        for (int dx = -s.span; dx <= s.span; dx++) {
            for (int dz = -s.span; dz <= s.span; dz++) {
                double d = s.d(dx, dz);
                if (d > 1) {
                    continue;
                }
                int px = s.x + dx;
                int pz = s.z + dz;
                int g = s.ground(px, pz);
                boolean shore = d >= 0.85;
                int down = shaft ? (shore ? 0 : depth) : (int) Math.round(depth * (1 - d * d));
                int floor = Math.min(g, s.y0) - down;
                for (int y = floor + 1; y <= Math.max(g, s.y0) + 1; y++) {
                    boolean wet = s.c.fluid().isPresent() && y <= water;
                    s.set(new BlockPos(px, y, pz), wet ? s.c.fluid().get() : Blocks.AIR.defaultBlockState());
                }
                BlockPos bottom = new BlockPos(px, floor, pz);
                s.set(bottom, s.pick(shore ? s.c.body() : s.c.inner(), bottom));
                if (shaft && shore) {
                    for (int y = s.y0 - depth; y < floor; y++) {
                        BlockPos pos = new BlockPos(px, y, pz);
                        s.set(pos, s.pick(s.c.body(), pos));
                    }
                }
                if (d >= 0.8) {
                    for (int y = floor + 1; y <= floor + rim; y++) {
                        BlockPos pos = new BlockPos(px, y, pz);
                        s.set(pos, s.pick(s.c.body(), pos));
                    }
                }
            }
        }
        if (!shaft && s.c.fluid().isEmpty() && depth >= 2) {
            seep(s);
        }
        for (int dx = -s.span; dx <= s.span; dx++) {
            for (int dz = -s.span; dz <= s.span; dz++) {
                double d = s.d(dx, dz);
                if (d >= 0.75 && d <= 1.25) {
                    s.dress(s.x + dx, s.z + dz, s.y0 + rim + 3);
                }
            }
        }
    }

    /** A dry hollow two or more deep keeps water under its low point, capped by its floor: dig there and it rises. */
    private static void seep(Site s) {
        int floor = Math.min(s.ground(s.x, s.z), s.y0);
        for (int y = floor - 2; y < floor; y++) {
            s.set(new BlockPos(s.x, y, s.z), Blocks.WATER.defaultBlockState());
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int y = floor - 2; y < floor; y++) {
                BlockPos wall = new BlockPos(s.x, y, s.z).relative(side);
                if (!s.level.getBlockState(wall).blocksMotion()) {
                    s.set(wall, s.pick(s.c.inner(), wall));
                }
            }
        }
        s.set(new BlockPos(s.x, floor - 3, s.z), s.pick(s.c.inner(), new BlockPos(s.x, floor - 3, s.z)));
    }

    /**
     * Boulders of one stone each, stacked and shifting a little as they rise; inner in a few of their cracks, and now and
     * then a specimen of the stone sitting in a notch on top, on the stone below it (#788).
     */
    private static void boulders(Site s) {
        int count = s.c.height().sample(s.random);
        int bx = s.x;
        int bz = s.z;
        double base = s.ground(bx, bz) + s.r * 0.3;
        for (int b = 0; b < count; b++) {
            int br = Math.max(2, s.r - b);
            double rx = br * 1.15;
            double ry = br * 0.85;
            double cy = base + (b == 0 ? 0 : ry);
            BlockState stone = s.pick(s.c.body(), new BlockPos(bx, (int) cy, bz));
            for (int dx = -(int) rx; dx <= rx; dx++) {
                for (int dz = -(int) rx; dz <= rx; dz++) {
                    if (Math.abs(bx + dx - s.x) > REACH || Math.abs(bz + dz - s.z) > REACH) {
                        continue;
                    }
                    for (int dy = -(int) ry; dy <= ry; dy++) {
                        double v = (dx * dx + dz * dz) / (rx * rx) + dy * dy / (ry * ry);
                        if (v > 1) {
                            continue;
                        }
                        BlockPos pos = new BlockPos(bx + dx, (int) Math.round(cy) + dy, bz + dz);
                        boolean crack = v > 0.6 && s.random.nextFloat() < s.c.innerChance();
                        boolean top = (dx * dx + dz * dz) / (rx * rx) + (dy + 1) * (dy + 1) / (ry * ry) > 1 && dy > 0;
                        BlockState here = crack ? s.pick(s.c.inner(), pos) : stone;
                        s.set(pos, top ? s.c.finds().specimen(stone, s.random).orElse(here) : here);
                    }
                }
            }
            base = cy + ry;
            bx = Mth.clamp(bx + s.random.nextInt(3) - 1, s.x - 4, s.x + 4);
            bz = Mth.clamp(bz + s.random.nextInt(3) - 1, s.z - 4, s.z + 4);
        }
    }

    /** A fallen trunk of one wood lying along x or z, partly rotted to inner, dressed along its top, critters beside it. */
    private static void log(Site s) {
        boolean alongX = s.random.nextBoolean();
        int thick = Math.min(2, s.c.height().sample(s.random));
        int y = s.y0 + 1;
        Direction.Axis axis = alongX ? Direction.Axis.X : Direction.Axis.Z;
        BlockState trunk = s.pick(s.c.body(), new BlockPos(s.x, y, s.z));
        for (int t = -s.r; t <= s.r; t++) {
            for (int u = 0; u < thick; u++) {
                for (int v = 0; v < thick; v++) {
                    BlockPos pos = alongX ? new BlockPos(s.x + t, y + v, s.z + u) : new BlockPos(s.x + u, y + v, s.z + t);
                    BlockState here = s.level.getBlockState(pos);
                    if (!here.isAir() && !here.canBeReplaced()) {
                        continue;
                    }
                    BlockState state = s.random.nextFloat() < s.c.innerChance() ? s.pick(s.c.inner(), pos) : trunk;
                    if (state.hasProperty(BlockStateProperties.AXIS)) {
                        state = state.setValue(BlockStateProperties.AXIS, axis);
                    }
                    s.set(pos, state);
                }
            }
            for (int u = 0; u < thick; u++) {
                s.dress(alongX ? s.x + t : s.x + u, alongX ? s.z + u : s.z + t, y + thick);
            }
        }
        // A critter or two in the litter beside the trunk (#791): on the ground, one block off its side.
        for (int tries = 0, placed = 0; tries < 4 && placed < 2; tries++) {
            int t = s.random.nextInt(2 * s.r + 1) - s.r;
            int u = s.random.nextBoolean() ? -1 : thick;
            int px = alongX ? s.x + t : s.x + u;
            int pz = alongX ? s.z + u : s.z + t;
            if (s.c.finds().critter(s.level, s.random, new BlockPos(px, s.ground(px, pz), pz))) {
                placed++;
            }
        }
    }

    /**
     * A hedged field: four sides of a square, each a hedge on the ground (never over water) with a three-block gateway.
     * Fence-like hedges are joined to their neighbours once all are set, since worldgen writes no shape updates.
     */
    private static void hedge(Site s) {
        int tall = Math.max(1, s.c.height().sample(s.random));
        List<BlockPos> set = new ArrayList<>();
        for (int side = 0; side < 4; side++) {
            boolean alongX = side < 2;
            int edge = side % 2 == 0 ? -s.r : s.r;
            int inward = edge < 0 ? 1 : -1;
            int gate = s.r > 2 ? s.random.nextInt(2 * s.r - 3) - s.r + 2 : s.r + 3;
            for (int t = -s.r; t <= s.r; t++) {
                if (Math.abs(t - gate) <= 1) {
                    continue;
                }
                int px = s.x + (alongX ? t : edge);
                int pz = s.z + (alongX ? edge : t);
                int y = s.ground(px, pz) + 1;
                for (int u = 0; u < tall; u++) {
                    BlockPos pos = new BlockPos(px, y + u, pz);
                    BlockState here = s.level.getBlockState(pos);
                    if (!here.getFluidState().isEmpty() || !here.isAir() && !here.canBeReplaced()) {
                        break;
                    }
                    s.set(pos, s.random.nextFloat() < s.c.innerChance() ? s.pick(s.c.inner(), pos) : s.pick(s.c.body(), pos));
                    set.add(pos);
                }
                s.dress(alongX ? px : px + inward, alongX ? pz + inward : pz, y + 1);
            }
        }
        for (BlockPos pos : set) {
            s.set(pos, Block.updateFromNeighbourShapes(s.level.getBlockState(pos), s.level, pos));
        }
    }

    /**
     * A fairy ring: the ground on the outline's last fifth turned to body (inner now and then), dressing standing on it.
     * Only dry ground is touched, so a ring that crosses water just breaks off there.
     */
    private static void ring(Site s) {
        for (int dx = -s.span; dx <= s.span; dx++) {
            for (int dz = -s.span; dz <= s.span; dz++) {
                double d = s.d(dx, dz);
                if (d < 0.8 || d > 1) {
                    continue;
                }
                int px = s.x + dx;
                int pz = s.z + dz;
                BlockPos top = new BlockPos(px, s.ground(px, pz), pz);
                if (!s.level.getFluidState(top.above()).isEmpty()) {
                    continue;
                }
                s.set(top, s.random.nextFloat() < s.c.innerChance() ? s.pick(s.c.inner(), top) : s.pick(s.c.body(), top));
                s.dress(px, pz, top.getY() + 1);
            }
        }
    }

    /** A crust of body over the ground, thinning at the edge, with inner vents through it. */
    private static void vents(Site s) {
        for (int dx = -s.span; dx <= s.span; dx++) {
            for (int dz = -s.span; dz <= s.span; dz++) {
                double d = s.d(dx, dz);
                if (d > 1 || s.random.nextDouble() > 0.9 - d * 0.5) {
                    continue;
                }
                BlockPos top = new BlockPos(s.x + dx, s.ground(s.x + dx, s.z + dz), s.z + dz);
                boolean vent = s.random.nextFloat() < s.c.innerChance();
                s.set(top, s.pick(vent ? s.c.inner() : s.c.body(), top));
                if (vent) {
                    s.set(top.above(), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /** Snow melts round a warm landform and the grass beneath shows green. */
    private static void thaw(Site s) {
        int reach = Math.min(REACH, (int) (s.r * 1.6));
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (s.d(dx, dz) > 1.6) {
                    continue;
                }
                int px = s.x + dx;
                int pz = s.z + dz;
                BlockPos top = new BlockPos(px, s.level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, px, pz) - 1, pz);
                if (s.level.getBlockState(top).is(Blocks.SNOW)) {
                    s.set(top, Blocks.AIR.defaultBlockState());
                    top = top.below();
                }
                BlockState under = s.level.getBlockState(top);
                if (under.hasProperty(BlockStateProperties.SNOWY)) {
                    s.set(top, under.setValue(BlockStateProperties.SNOWY, false));
                }
            }
        }
    }
}
