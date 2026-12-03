package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * The Welkin's terrain numbers (data/exile_wilderness/sky/welkin.json): which registered function is the terrain's
 * offset (the first present wins), which is the terrain's fade at the top of the world (turned off, since the cloud
 * deck hides the overworld's top), the uplift's shape, and how far a waterfall falls ({@link Falls}).
 */
public record SkyConfig(boolean on, List<String> offset, List<String> ceiling, Lift uplift, Falls falls) {
    public static final ResourceLocation FILE = ExileWilderness.id("sky/welkin.json");
    public static final SkyConfig DEFAULT = new SkyConfig(true,
            List.of("tectonic:terrain_spline/offset/final", "minecraft:overworld/offset"),
            List.of("tectonic:__constants/slope_upper"),
            Lift.DEFAULT, Falls.DEFAULT);
    public static final SkyConfig OFF = new SkyConfig(false, List.of(), List.of(), DEFAULT.uplift, DEFAULT.falls);

    /** {@code falls}: {@code max_drop} and {@code floor} ({@link Falls}). */
    public static final Codec<Falls> FALLS_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(4, 1024).optionalFieldOf("max_drop", Falls.DEFAULT.maxDrop()).forGetter(Falls::maxDrop),
            Codec.INT.optionalFieldOf("floor", Falls.DEFAULT.floor()).forGetter(Falls::floor)
    ).apply(i, Falls::new));

    public static final Codec<SkyConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(SkyConfig::on),
            Codec.STRING.listOf().optionalFieldOf("offset", DEFAULT.offset).forGetter(SkyConfig::offset),
            Codec.STRING.listOf().optionalFieldOf("ceiling", DEFAULT.ceiling).forGetter(SkyConfig::ceiling),
            Uplift.LIFT_CODEC.optionalFieldOf("uplift", DEFAULT.uplift).forGetter(SkyConfig::uplift),
            FALLS_CODEC.optionalFieldOf("falls", DEFAULT.falls).forGetter(SkyConfig::falls)
    ).apply(i, SkyConfig::new));

    /** The data file's numbers, or the defaults when it is missing or broken (logged). */
    public static SkyConfig load(ResourceManager resources) {
        Optional<Resource> res = resources.getResource(FILE);
        if (res.isEmpty()) {
            return DEFAULT;
        }
        try (InputStream in = res.get().open()) {
            return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
                    .resultOrPartial(e -> ExileWilderness.LOGGER.error("The Welkin: {} is broken ({}), using the defaults.",
                            FILE, e))
                    .orElse(DEFAULT);
        } catch (Exception e) {
            ExileWilderness.LOGGER.error("The Welkin: could not read {}, using the defaults.", FILE, e);
            return DEFAULT;
        }
    }
}
