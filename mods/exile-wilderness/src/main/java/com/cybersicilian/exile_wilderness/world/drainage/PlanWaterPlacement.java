package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import com.cybersicilian.exile_wilderness.world.WildFeatures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * Places a feature where the drainage plan has water for it, not by chance (#1580, #1582; Ian's rule that every body of
 * water joins the Boundary Seas): {@code {"type": "exile_wilderness:plan_water", "site": "spring"}} gives each of the
 * chunk's headwaters' springs, a few blocks up the slope from where the stream rises, and {@code "site": "lake"} the
 * middle of each small named lake ({@code "max_cells"} plan cells at most) whose middle lies in the chunk. The positions
 * stand at the chunk's floor; a heightmap modifier after this one sets them on the ground. With no plan (another
 * dimension, drainage off) nothing is placed: these pools belong to the plan's water.
 */
public final class PlanWaterPlacement extends PlacementModifier {
    /** Where the plan wants the feature. */
    public enum Site implements StringRepresentable {
        /** A headwater's spring: up the slope from the node its stream rises at. */
        SPRING,
        /** A small named lake's middle. */
        LAKE;

        public static final Codec<Site> CODEC = StringRepresentable.fromEnum(Site::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** How far up the slope from a headwater's node its spring stands: a spring head's cone then reaches the stream. */
    public static final double SPRING_BACK = 5;

    public static final MapCodec<PlanWaterPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Site.CODEC.fieldOf("site").forGetter(p -> p.site),
            Codec.intRange(1, 600).optionalFieldOf("max_cells", 4).forGetter(p -> p.maxCells)
    ).apply(i, PlanWaterPlacement::new));

    private final Site site;
    private final int maxCells;

    public PlanWaterPlacement(Site site, int maxCells) {
        this.site = site;
        this.maxCells = maxCells;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
        ServerLevel server = context.getLevel().getLevel();
        if (server.dimension() != Level.OVERWORLD) {
            return Stream.empty();
        }
        Drainage.Planned planned = Drainage.plan(server);
        if (planned == null) {
            return Stream.empty();
        }
        Watercourses courses = planned.courses();
        int x0 = pos.getX() & ~15;
        int z0 = pos.getZ() & ~15;
        List<int[]> at = site == Site.SPRING ? courses.springs(x0, z0, 16, 16, SPRING_BACK)
                : courses.smallLakes(x0, z0, 16, 16, maxCells);
        return at.stream().map(p -> new BlockPos(p[0], pos.getY(), p[1]));
    }

    @Override
    public PlacementModifierType<?> type() {
        return WildFeatures.PLAN_WATER.get();
    }
}
