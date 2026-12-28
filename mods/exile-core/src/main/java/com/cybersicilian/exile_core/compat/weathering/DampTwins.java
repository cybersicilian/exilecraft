package com.cybersicilian.exile_core.compat.weathering;

import com.cybersicilian.exile.rules.DampExposure.Material;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.ordana.immersive_weathering.blocks.mossy.Mossable;
import com.ordana.immersive_weathering.blocks.rusty.Rustable;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;

/** IW owns both its native stages and the pack's generated shape pairs. Humidity supplies an extra trigger. */
final class DampTwins extends SimpleJsonResourceReloadListener {
    static final DampTwins INSTANCE = new DampTwins();
    private volatile Map<Material, Map<Block, Block>> pairs = Map.of();

    private DampTwins() { super(new Gson(), "block_growths/weave"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<Material, Map<Block, Block>> out = new EnumMap<>(Material.class);
        files.forEach((file, json) -> {
            if (!file.getNamespace().equals(WeatheringCompat.MODID)) return;
            try {
                DampPair pair = DampPair.read(file.getPath(), json);
                if (pair == null) return;
                var to = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(pair.to()));
                if (to.isEmpty()) return;
                for (String owner : pair.owners()) {
                    var from = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(owner));
                    from.ifPresent(block -> out.computeIfAbsent(pair.material(), k -> new HashMap<>()).put(block, to.get()));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.warn("Skipping unreadable damp weathering pair {}", file, ex);
            }
        });
        out.put(Material.MOSS, DampPair.uniqueReverse(out.getOrDefault(Material.MASONRY, Map.of())));
        pairs = out;
    }

    Block next(Material material, Block block) {
        Block vanilla = switch (material) {
            case MASONRY -> Mossable.MOSS_LEVEL_INCREASES.get().get(block);
            case MOSS -> Mossable.MOSS_LEVEL_DECREASES.get().get(block);
            case IRON -> Rustable.RUST_LEVEL_INCREASES.get().get(block);
            default -> null;
        };
        return vanilla != null ? vanilla : pairs.getOrDefault(material, Map.of()).get(block);
    }
}
