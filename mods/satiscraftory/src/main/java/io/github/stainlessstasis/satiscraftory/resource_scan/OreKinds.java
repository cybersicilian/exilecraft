package io.github.stainlessstasis.satiscraftory.resource_scan;

import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kinds of ore, read from the common tags (#1271): a block in {@code #c:ores/<kind>} is ore of that kind, so every
 * mod's ores count without a list of our own. A kind is offered when its tag holds a block whose item is not hidden
 * from recipe viewers (a cut ore is no kind).
 */
@EventBusSubscriber(modid = Satiscraftory.MODID)
public final class OreKinds {
    private static final String PREFIX = "ores/";
    private static final Map<BlockState, Optional<String>> KIND_OF = new ConcurrentHashMap<>();

    /** A kind and the item that stands for it in menus. */
    public record Kind(String name, ItemStack icon) {}

    private OreKinds() {}

    public static TagKey<Block> tag(String kind) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", PREFIX + kind));
    }

    /** The kind of an ore block, or null; a block in several kinds takes the first by name. */
    public static @Nullable String kindOf(BlockState state) {
        if (!state.is(Tags.Blocks.ORES)) return null;
        return KIND_OF.computeIfAbsent(state, s -> s.getTags()
                .map(TagKey::location)
                .filter(id -> id.getNamespace().equals("c") && id.getPath().startsWith(PREFIX))
                .map(id -> id.getPath().substring(PREFIX.length()))
                .min(Comparator.naturalOrder())).orElse(null);
    }

    /** Every kind with a block a player can meet, by name, each with its first such block's item as the icon. */
    public static List<Kind> kinds() {
        return BuiltInRegistries.BLOCK.getTags()
                .filter(pair -> pair.getFirst().location().getNamespace().equals("c")
                        && pair.getFirst().location().getPath().startsWith(PREFIX))
                .flatMap(pair -> pair.getSecond().stream()
                        .map(Holder::value)
                        .map(Block::asItem)
                        .filter(item -> item != Items.AIR && !item.builtInRegistryHolder().is(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS))
                        .findFirst()
                        .map(item -> new Kind(pair.getFirst().location().getPath().substring(PREFIX.length()), new ItemStack(item)))
                        .stream())
                .sorted(Comparator.comparing(Kind::name))
                .toList();
    }

    public static Optional<Kind> byName(String name) {
        return kinds().stream().filter(kind -> kind.name().equals(name)).findFirst();
    }

    /** Ore blocks of a kind in one loaded chunk, read from each section's palette (no block-by-block walk). */
    public static int countInChunk(LevelChunk chunk, String kind) {
        TagKey<Block> tag = tag(kind);
        int[] total = {0};
        for (LevelChunkSection section : chunk.getSections()) {
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(tag))) continue;
            section.getStates().count((state, n) -> {
                if (state.is(tag)) total[0] += n;
            });
        }
        return total[0];
    }

    /** The item a kind's icon shows, for a kind name sent over the wire. */
    public static Item iconItem(String kind) {
        return byName(kind).map(k -> k.icon().getItem()).orElse(Items.BARRIER);
    }

    @SubscribeEvent
    static void onTagsUpdated(TagsUpdatedEvent event) {
        KIND_OF.clear();
    }
}
