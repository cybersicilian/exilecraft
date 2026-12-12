package com.cybersicilian.exile_wilderness.world.landform;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * One microbiome's shape and blocks (#503). Every field means the same in every shape, so a new landform is a data file:
 * {@code radius} is the footprint, {@code height} the rise (cone, boulders' count) or fall (bowl, shaft), {@code body}
 * the mass (cone, boulder, log, rim and shore, crust), {@code inner} the heart (throat, floor, specimens in cracks,
 * vents), {@code fluid} the water a hollow holds or a spring spills, {@code dressing} what grows on the rim or on top,
 * {@code finds} what a player can take from it ({@link LandformFinds}), {@code site} the kind it is recorded as, so a
 * player finding it learns its name ({@link LandformSite}; voices.json names each kind); without it, it stays unnamed;
 * {@code host} the rock a cave's ceiling must be (flowstone); {@code anchored} builds a cone or bowl round the column its
 * placement chose (the drainage plan's spring or lake, #1580), moved toward its chunk's centre only as far as its
 * footprint must to stay in the 3x3 chunks a feature may write, where without it the shape stands at its chunk's centre;
 * {@code one_in} is how many of the drainage plan's eligible sites carry one, for the stream works the drainage pass
 * builds itself ({@link StreamWorks}: a beaver dam, a cut bank), which have no placed feature.
 */
public record LandformConfig(Shape shape, IntProvider radius, IntProvider height, IntProvider rim,
                             BlockStateProvider body, BlockStateProvider inner, Optional<BlockState> fluid,
                             Optional<BlockStateProvider> dressing, float dressingChance, float innerChance,
                             boolean thaw, LandformFinds finds, Optional<String> site,
                             Optional<TagKey<Block>> host, boolean anchored, int oneIn) implements FeatureConfiguration {
    /**
     * Largest radius: a feature may write only in the 3x3 chunks round its own (23 blocks from the centre), and the
     * outline wobbles up to 18% out.
     */
    public static final int MAX_RADIUS = 19;

    public static final Codec<LandformConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
            Shape.CODEC.fieldOf("shape").forGetter(LandformConfig::shape),
            IntProvider.codec(1, MAX_RADIUS).fieldOf("radius").forGetter(LandformConfig::radius),
            IntProvider.codec(1, 48).fieldOf("height").forGetter(LandformConfig::height),
            IntProvider.codec(0, 8).optionalFieldOf("rim", ConstantInt.of(0)).forGetter(LandformConfig::rim),
            BlockStateProvider.CODEC.fieldOf("body").forGetter(LandformConfig::body),
            BlockStateProvider.CODEC.fieldOf("inner").forGetter(LandformConfig::inner),
            BlockState.CODEC.optionalFieldOf("fluid").forGetter(LandformConfig::fluid),
            BlockStateProvider.CODEC.optionalFieldOf("dressing").forGetter(LandformConfig::dressing),
            Codec.floatRange(0, 1).optionalFieldOf("dressing_chance", 0.3f).forGetter(LandformConfig::dressingChance),
            Codec.floatRange(0, 1).optionalFieldOf("inner_chance", 0.05f).forGetter(LandformConfig::innerChance),
            Codec.BOOL.optionalFieldOf("thaw", false).forGetter(LandformConfig::thaw),
            LandformFinds.CODEC.forGetter(LandformConfig::finds),
            Codec.STRING.optionalFieldOf("site").forGetter(LandformConfig::site),
            TagKey.hashedCodec(Registries.BLOCK).optionalFieldOf("host").forGetter(LandformConfig::host),
            Codec.BOOL.optionalFieldOf("anchored", false).forGetter(LandformConfig::anchored),
            Codec.intRange(1, 100000).optionalFieldOf("one_in", 1).forGetter(LandformConfig::oneIn)
    ).apply(i, LandformConfig::new));

    /** The shapes the microbiomes share (docs/biomes.md, "Microbiomes"). */
    public enum Shape implements StringRepresentable {
        /** A cone with a crater; a throat of {@code inner} below it; with a fluid, the crater holds a spring that spills. */
        CONE,
        /**
         * A round hollow, deepest in the middle, floored with {@code inner}, shored with {@code body}, filled with fluid;
         * dry and two or more deep, it keeps water under its low point.
         */
        BOWL,
        /** A round shaft with walls of {@code body}, open to whatever lies below, a little fluid at the bottom. */
        SHAFT,
        /**
         * {@code height} boulders of one {@code body} stone each, stacked on the ground; {@code inner} in their cracks,
         * and a specimen of the stone ({@code finds}) set in a crack on a boulder's top now and then.
         */
        BOULDERS,
        /**
         * A fallen trunk of one {@code body} wood {@code radius * 2} long, partly {@code inner}, dressed on its top, with
         * a critter or two ({@code finds}) beside it.
         */
        LOG,
        /** A patch of {@code body} crust over the ground with {@code inner} vents scattered through it. */
        VENTS,
        /** A mound of {@code height} stepped pools, rimmed with {@code body}, floored with {@code inner}, filled with fluid. */
        TERRACES,
        /** A stand of {@code body} columns up to {@code height} tall, a few capped with {@code inner}. */
        COLUMN,
        /**
         * A hedged field (#1661): the four sides of a square {@code radius} out from the centre, each a hedge of
         * {@code body} up to {@code height} tall that follows the ground, {@code inner} standing in it now and then, a
         * gateway left in every side; {@code dressing} along the hedge's foot inside the field.
         */
        HEDGE,
        /**
         * A natural arch (#1671): a span of {@code body} {@code radius * 2} long between two legs on the ground, its crown
         * {@code height} above the ground at its middle and an open gap beneath, a few of its blocks {@code inner}.
         */
        ARCH,
        /**
         * A fairy ring (#1671): the ground on a circle {@code radius} out turned to {@code body}, and {@code dressing}
         * (mushrooms) standing on it; {@code inner} now and then in the ring's ground.
         */
        RING,
        /**
         * Cut into the steepest cliff face near its chunk's centre that falls at least {@code height} (#1671): a hollow
         * {@code radius} deep at the face's foot, floored with {@code body}, {@code inner} now and then in its walls,
         * {@code fluid} below sea level, {@code dressing} on its floor (a sea cave, a painted shelter). Nothing without
         * such a face ({@link CliffShapes#alcove}).
         */
        ALCOVE,
        /**
         * Hung down the steepest cliff face near its chunk's centre that falls at least {@code height} (#1671), across
         * {@code radius} to either side: a sheet of {@code body} with {@code inner} heaped at its foot (a frozen
         * waterfall), or with {@code rim}, ledges of {@code body} every {@code rim} blocks up with {@code dressing} on
         * them and {@code inner} in the face between (a bird cliff). Nothing without such a face
         * ({@link CliffShapes#curtain}).
         */
        CURTAIN,
        /**
         * A beaver dam (#1671), built by the drainage pass on a straight run of a stream ({@link StreamWorks#dam}): a
         * wall of {@code body} across the water, {@code height} above it, the stream ponded behind it up to
         * {@code radius} upstream with {@code inner} mudding any bank too low to hold the pond, a lodge of {@code body}
         * in the pond, and {@code dressing} (gnawed stumps) on the banks.
         */
        DAM,
        /**
         * A cut bank (#1671), built by the drainage pass on the outside of a stream's hard bend
         * ({@link StreamWorks#cutBank}): the outer bank stood up sheer to {@code height} over the water across
         * {@code radius} either way, in level bands of {@code body}, undercut at the waterline with {@code dressing}
         * (roots) hanging in the notch and burrows in its face ({@code inner_chance}); a point bar of {@code inner} on
         * the inside of the bend.
         */
        CUT_BANK,
        /**
         * A standing dead trunk (#1671, a bee tree): {@code body} {@code height} tall with a few stubs of branch,
         * {@code inner} set into it two thirds up (a bee nest holds {@code rim} bees and some honey), {@code dressing}
         * round its foot out to {@code radius}.
         */
        SNAG,
        /**
         * In a cave whose ceiling is {@code host}: curtains and columns of {@code body}, and pools on {@code inner} with
         * cave pearls. Placed where it lands, not at its chunk's centre.
         */
        FLOWSTONE;

        public static final Codec<Shape> CODEC = StringRepresentable.fromEnum(Shape::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
