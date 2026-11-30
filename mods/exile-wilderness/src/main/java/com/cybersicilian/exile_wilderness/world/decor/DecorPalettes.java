package com.cybersicilian.exile_wilderness.world.decor;

import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The decor palettes from data ({@code data/<ns>/exile/decor_palettes/<style>.json}, see {@link DecorPalette}), and
 * how a pick becomes a block state: literal properties set by name, then the facing turned to the world. Ids that
 * aren't registered (a decor mod that isn't installed) are skipped, so the role falls back.
 */
public final class DecorPalettes extends SimpleJsonResourceReloadListener {
    private static final Logger LOG = LoggerFactory.getLogger("exile_wilderness/decor");
    private static volatile Map<ResourceLocation, DecorPalette> palettes = Map.of();

    private DecorPalettes() {
        super(new com.google.gson.Gson(), "exile/decor_palettes");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new DecorPalettes());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, DecorPalette> out = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                out.put(id, DecorPalette.parse(json.getAsJsonObject()));
            } catch (RuntimeException e) {
                LOG.error("Decor palette {} is malformed: {}", id, e.getMessage());
            }
        });
        palettes = Map.copyOf(out);
        LOG.info("Loaded {} decor palettes", out.size());
    }

    static boolean registered(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.BLOCK.containsKey(rl);
    }

    /**
     * A block state for a style's role, facing {@code worldFacing} when the block has a facing (null leaves it), or
     * null when the style or role is unknown or nothing in it is installed.
     */
    public static BlockState state(ResourceLocation style, String role, Map<String, String> vars, Direction worldFacing,
            RandomSource rnd) {
        DecorPalette palette = palettes.get(style);
        if (palette == null) {
            return null;
        }
        DecorPalette.Choice c = palette.pick(role, vars, DecorPalettes::registered, rnd::nextInt);
        if (c == null) {
            return null;
        }
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(c.block()));
        BlockState s = block.defaultBlockState();
        for (Map.Entry<String, String> p : c.state().entrySet()) {
            s = with(s, p.getKey(), p.getValue());
        }
        if (worldFacing != null) {
            s = with(s, "facing", worldFacing.getSerializedName());
        }
        return s;
    }

    /** Sets a property by name when the block has it and the value is legal; otherwise leaves the state. */
    public static BlockState with(BlockState s, String name, String value) {
        Property<?> prop = s.getBlock().getStateDefinition().getProperty(name);
        return prop == null ? s : set(s, prop, value);
    }

    private static <T extends Comparable<T>> BlockState set(BlockState s, Property<T> prop, String value) {
        return prop.getValue(value).map(v -> s.setValue(prop, v)).orElse(s);
    }
}
