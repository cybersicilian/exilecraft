package com.cybersicilian.exile_core.world.decor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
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
 * <p>{@link #woodOf} names the one wood a block id is a piece of, by its family's ending ({@code spruce} for
 * {@code stripped_spruce_log}): the structure rewrites' {@code {wood}} placeholder reads a building's woods with it
 * (#1869), so both wood readings live here.
 *
 * <p>Every answer is a block the registry holds, so a family a wood lacks gives empty, never a guess: a metal or stone
 * block simply has no wooden piece. Answers are cached, and the class is safe to call from world-generation threads.
 */
public final class WoodPieces {
    private record Key(Block source, List<String> patterns) {
    }

    private static final Map<Key, Optional<Block>> CACHE = new ConcurrentHashMap<>();
    /** Endings of a wood's block ids, longest first, so {@code _wall_hanging_sign} wins over {@code _sign}. */
    private static final List<String> ENDINGS = List.of("_wall_hanging_sign", "_hanging_sign", "_pressure_plate",
            "_fence_gate", "_wall_sign", "_trapdoor", "_planks", "_hyphae", "_button", "_stairs", "_fence", "_slab",
            "_door", "_sign", "_stem", "_log", "_wood");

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

    /**
     * The wood a block id's path is a piece of ({@code spruce} for {@code stripped_spruce_log}), or null when it ends
     * in no wood family's ending: one name, not {@link #stems}' guesses, so a building's woods can be counted.
     */
    @Nullable
    public static String woodOf(String path) {
        String p = path.startsWith("stripped_") ? path.substring("stripped_".length()) : path;
        for (String ending : ENDINGS) {
            if (p.endsWith(ending) && p.length() > ending.length()) return p.substring(0, p.length() - ending.length());
        }
        return null;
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
