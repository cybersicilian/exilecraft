package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.Lift;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * The deep sea's numbers (data/exile_wilderness/sea/deeps.json) and what the overworld's wiring made of them
 * (docs/oceans.md, "Wave 3: the deep"). SkyWiring sinks the terrain's offset in the same pass that lifts the Welkin's
 * mountains, so the overworld is still wired once; the floor before and after is kept here for the survey command.
 */
public record SeaDeeps(boolean on, Sounding sounding, boolean fathom, Abyss abyss) {
    public static final ResourceLocation FILE = ExileWilderness.id("sea/deeps.json");
    public static final SeaDeeps DEFAULT = new SeaDeeps(true, Sounding.DEFAULT, true, Abyss.DEFAULT);

    /** {@code abyss}: the Fathom's numbers ({@link Abyss}); every one optional. */
    public static final Codec<Abyss> ABYSS_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("rim", Abyss.DEFAULT.rim()).forGetter(Abyss::rim),
            Codec.DOUBLE.optionalFieldOf("span", Abyss.DEFAULT.span()).forGetter(Abyss::span),
            Codec.DOUBLE.optionalFieldOf("open", Abyss.DEFAULT.open()).forGetter(Abyss::open),
            Codec.DOUBLE.optionalFieldOf("plain", Abyss.DEFAULT.plain()).forGetter(Abyss::plain),
            Codec.DOUBLE.optionalFieldOf("relief", Abyss.DEFAULT.relief()).forGetter(Abyss::relief),
            Codec.DOUBLE.optionalFieldOf("trench", Abyss.DEFAULT.trench()).forGetter(Abyss::trench),
            Codec.DOUBLE.optionalFieldOf("bottom", Abyss.DEFAULT.bottom()).forGetter(Abyss::bottom)
    ).apply(i, Abyss::new));

    public static final Codec<SeaDeeps> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(SeaDeeps::on),
            Deepened.SOUNDING_CODEC.optionalFieldOf("sounding", Sounding.DEFAULT).forGetter(SeaDeeps::sounding),
            Codec.BOOL.optionalFieldOf("fathom", true).forGetter(SeaDeeps::fathom),
            ABYSS_CODEC.optionalFieldOf("abyss", Abyss.DEFAULT).forGetter(SeaDeeps::abyss)
    ).apply(i, SeaDeeps::new));

    private static volatile @Nullable DensityFunction natural;
    private static volatile @Nullable DensityFunction sunk;
    /** The numbers the overworld was wired with, and the abyss's noises, when the sea runs on into the Fathom. */
    private static volatile @Nullable SeaDeeps wired;
    private static volatile @Nullable Abyss.Field field;

    /** How broad the abyss's noises are, in blocks: basins, the plain's roll, the spacing of trenches. */
    private static final double BASINS = 900, ROLL = 260, TRENCHES = 1500;

    /** The abyss's three noises for a world's seed. Laid on the flat map, not the ball (docs/globe.md, #1638). */
    static Abyss.Field field(long seed) {
        var basin = noise(seed, 0x5EAB0771L);
        var roll = noise(seed, 0x5EAF100DL);
        var ridge = noise(seed, 0x7E4C4E5L);
        return new Abyss.Field() {
            @Override
            public double basin(int x, int z) {
                return basin.getValue(x / BASINS, z / BASINS, false);
            }

            @Override
            public double relief(int x, int z) {
                return roll.getValue(x / ROLL, z / ROLL, false);
            }

            @Override
            public double ridge(int x, int z) {
                return ridge.getValue(x / TRENCHES, z / TRENCHES, false);
            }
        };
    }

    private static net.minecraft.world.level.levelgen.synth.PerlinSimplexNoise noise(long seed, long salt) {
        return new net.minecraft.world.level.levelgen.synth.PerlinSimplexNoise(
                new net.minecraft.world.level.levelgen.LegacyRandomSource(seed ^ salt), java.util.List.of(-1, 0));
    }

    /** The data file's numbers, or the defaults when it is missing or broken (logged). */
    public static SeaDeeps load(ResourceManager resources) {
        Optional<Resource> res = resources.getResource(FILE);
        if (res.isEmpty()) {
            return DEFAULT;
        }
        try (InputStream in = res.get().open()) {
            return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
                    .resultOrPartial(e -> ExileWilderness.LOGGER.error("The deep sea: {} is broken ({}), using the defaults.",
                            FILE, e))
                    .orElse(DEFAULT);
        } catch (Exception e) {
            ExileWilderness.LOGGER.error("The deep sea: could not read {}, using the defaults.", FILE, e);
            return DEFAULT;
        }
    }

    /** The overworld's offset with its deeps sunk; remembers both for {@link #floor} and {@link #naturalFloor}. */
    public DensityFunction deepen(DensityFunction ground, long seed) {
        if (!on) {
            return ground;
        }
        boolean first = sunk == null; // the wiring maps every reference to the offset: say it once
        Abyss.Field f = field;
        if (fathom && f == null) {
            f = field(seed);
        }
        DensityFunction deep = fathom ? new Opened(ground, sounding, abyss, f) : new Deepened(ground, sounding);
        natural = ground;
        sunk = deep;
        wired = this;
        field = fathom ? f : null;
        if (first && fathom) ExileWilderness.LOGGER.info("The Fathom: the deep sea under {} opens in basins; plains near "
                + "y {}, trenches to y {}.", abyss.rim(), abyss.plain(), Math.max(abyss.bottom(), abyss.plain() - abyss.relief() - abyss.trench()));
        if (first) ExileWilderness.LOGGER.info("The deep sea: floor under {} sunk by up to {} (span {}, power {}), never under {}.",
                sounding.from(), sounding.drop(), sounding.span(), sounding.power(), sounding.floor());
        return deep;
    }

    /** The sea floor's height at (x, z) as sunk, before its roughness, or NaN before the wiring. */
    public static double floor(int x, int z) {
        DensityFunction f = sunk;
        return f == null ? Double.NaN : Lift.height(f.compute(new DensityFunction.SinglePointContext(x, 0, z)));
    }

    /** The sea floor's height at (x, z) before the sounding, or NaN before the wiring. */
    public static double naturalFloor(int x, int z) {
        DensityFunction f = natural;
        return f == null ? Double.NaN : Lift.height(f.compute(new DensityFunction.SinglePointContext(x, 0, z)));
    }

    /** How open the column at (x, z) is to the Fathom: 0 where the overworld keeps its floor (and before the wiring). */
    public static double share(int x, int z) {
        SeaDeeps cfg = wired;
        Abyss.Field f = field;
        if (cfg == null || f == null) {
            return 0;
        }
        double h = naturalFloor(x, z);
        return cfg.abyss.deepSea(h) <= 0 ? 0 : cfg.abyss.share(h, f.basin(x, z));
    }

    /** The Fathom's floor at (x, z): the overworld's sunk floor where the column is closed. NaN before the wiring. */
    public static double fathomFloor(int x, int z) {
        SeaDeeps cfg = wired;
        Abyss.Field f = field;
        double h = naturalFloor(x, z);
        if (cfg == null || Double.isNaN(h)) {
            return Double.NaN;
        }
        double sunkFloor = cfg.sounding.sink(h);
        if (f == null || cfg.abyss.deepSea(h) <= 0) {
            return sunkFloor;
        }
        return cfg.abyss.floor(sunkFloor, cfg.abyss.share(h, f.basin(x, z)), f.relief(x, z), f.ridge(x, z));
    }

    /** Whether the sea runs on into the Fathom in this world. */
    public static boolean fathomOpen() {
        return field != null;
    }

    /** A mark that changes when the abyss is laid for another world, for whoever keeps what it read of the floor. */
    public static long wiring() {
        Abyss.Field f = field;
        return f == null ? 0 : System.identityHashCode(f);
    }

    public static void onServerStopped() {
        natural = null;
        sunk = null;
        wired = null;
        field = null;
    }
}
