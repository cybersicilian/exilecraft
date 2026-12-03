package com.cybersicilian.exile_core.world.decor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/**
 * The piece of a block's own wood in another family: {@code minecraft:spruce_trapdoor} with the patterns
 * {@code mcwstairs:{wood}_balcony} gives the spruce balcony. The wood is read from the block's id: its path minus the
 * last word, then shorter stems by dropping trailing words, longest first ({@code spruce_barn} from Macaw's barn
 * trapdoor, then {@code spruce}; {@code dark_oak} before {@code dark}). Patterns fill {@code {wood}} with the stem and
 * {@code {ns}} with the block's namespace, so a modded wood can fall back to Every Compat's copy
 * ({@code everycomp:hc/{ns}/{wood}_table}).
 *
 * <p>Every answer is a block the registry holds, so a family a wood lacks gives empty, never a guess: a metal or stone
 * block simply has no wooden piece. Answers are cached, and the class is safe to call from world-generation threads.
 */
public final class WoodPieces {
    private record Key(Block source, List<String> patterns) {
    }

    private static final Map<Key, Optional<Block>> CACHE = new ConcurrentHashMap<>();

    private WoodPieces() {
    }

    /** The first pattern, over the source's wood stems longest first, that names a registered block. */
    public static Optional<Block> find(Block source, List<String> patterns) {
        return CACHE.computeIfAbsent(new Key(source, patterns), WoodPieces::resolve);
    }

    /** The source's wood stems, longest first: {@code dark_oak_pressure_plate} gives dark_oak_pressure, dark_oak, dark. */
    public static List<String> stems(String path) {
        List<String> out = new ArrayList<>();
        int cut = path.lastIndexOf('_');
        while (cut > 0) {
            out.add(path.substring(0, cut));
            cut = path.lastIndexOf('_', cut - 1);
        }
        return out;
    }

    private static Optional<Block> resolve(Key key) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(key.source());
        for (String stem : stems(id.getPath())) {
            for (String pattern : key.patterns()) {
                ResourceLocation target = ResourceLocation.tryParse(
                        pattern.replace("{wood}", stem).replace("{ns}", id.getNamespace()));
                if (target != null && BuiltInRegistries.BLOCK.containsKey(target)) {
                    return Optional.of(BuiltInRegistries.BLOCK.get(target));
                }
            }
        }
        return Optional.empty();
    }
}
