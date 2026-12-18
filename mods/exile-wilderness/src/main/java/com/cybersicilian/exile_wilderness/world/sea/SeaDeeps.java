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
public record SeaDeeps(boolean on, Sounding sounding) {
    public static final ResourceLocation FILE = ExileWilderness.id("sea/deeps.json");
    public static final SeaDeeps DEFAULT = new SeaDeeps(true, Sounding.DEFAULT);

    public static final Codec<SeaDeeps> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(SeaDeeps::on),
            Deepened.SOUNDING_CODEC.optionalFieldOf("sounding", Sounding.DEFAULT).forGetter(SeaDeeps::sounding)
    ).apply(i, SeaDeeps::new));

    private static volatile @Nullable DensityFunction natural;
    private static volatile @Nullable DensityFunction sunk;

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
    public DensityFunction deepen(DensityFunction ground) {
        if (!on) {
            return ground;
        }
        Deepened deep = new Deepened(ground, sounding);
        boolean first = sunk == null; // the wiring maps every reference to the offset: say it once
        natural = ground;
        sunk = deep;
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

    public static void onServerStopped() {
        natural = null;
        sunk = null;
    }
}
