package com.cybersicilian.exile_command.role;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/**
 * The plain good a worked block is made from, as a town's builders pay for it: a patterned plank is cut on the spot
 * from a plank, a paved path from its stone. A town asks its neighbours for oak planks, never for one named pattern of
 * them (the notice boards, 2026-12-16), and its masons do the rest. One block for one, so nothing is gained by it.
 */
public final class PlainGoods {
    /** The mods whose blocks are cut variants, each named after the block it is cut from. */
    private static final Set<String> CUT = Set.of("chipped", "mcwpaths");
    private static final Map<Block, Item> KNOWN = new ConcurrentHashMap<>();

    private PlainGoods() {
    }

    /** The item the stores give for {@code block}: the block it is cut from, else its own item (AIR when it has none). */
    public static Item of(Block block) {
        return KNOWN.computeIfAbsent(block, b -> {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
            if (!CUT.contains(id.getNamespace())) return b.asItem();
            return base(id.getPath(), p -> vanilla(p) != Items.AIR).map(PlainGoods::vanilla).orElseGet(b::asItem);
        });
    }

    private static Item vanilla(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(path));
    }

    /** The longest run of {@code path}'s words that names a {@code known} block, the later one when two are as long. */
    static Optional<String> base(String path, Predicate<String> known) {
        String[] words = path.split("_");
        String best = null;
        for (int from = 0; from < words.length; from++) {
            StringBuilder run = new StringBuilder();
            for (int to = from; to < words.length; to++) {
                if (to > from) run.append('_');
                run.append(words[to]);
                if ((best == null || run.length() >= best.length()) && known.test(run.toString())) best = run.toString();
            }
        }
        return Optional.ofNullable(best);
    }
}
