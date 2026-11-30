package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile.rules.hints.HintBook;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;

/**
 * The pack's match grammar, shared by hints and progression criteria: an id, a glob with {@code *}, a {@code #tag},
 * or alternatives joined with {@code |}.
 */
public final class Match {
    private Match() {}

    /** Whether any alternative of {@code pattern} passes {@code test}; an empty pattern matches everything. */
    public static boolean any(String pattern, Predicate<String> test) {
        if (pattern == null || pattern.isEmpty()) return true;
        for (String alt : pattern.split("\\|")) {
            String a = alt.trim();
            if (!a.isEmpty() && test.test(a)) return true;
        }
        return false;
    }

    /** One alternative against an item stack: its id or glob, or an item tag. */
    public static Predicate<String> item(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return m -> m.startsWith("#") ? tag(m, t -> stack.is(TagKey.create(Registries.ITEM, t))) : HintBook.glob(m, id);
    }

    /** One alternative against an entity: its type's id or glob, or an entity type tag. */
    public static Predicate<String> entity(Entity e) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
        return m -> m.startsWith("#") ? tag(m, t -> e.getType().is(TagKey.create(Registries.ENTITY_TYPE, t))) : HintBook.glob(m, id);
    }

    /** One alternative against a biome: its id or glob, or a biome tag. */
    public static Predicate<String> biome(Holder<Biome> biome) {
        String id = biome.unwrapKey().map(k -> k.location().toString()).orElse("");
        return m -> m.startsWith("#") ? tag(m, t -> biome.is(TagKey.create(Registries.BIOME, t))) : HintBook.glob(m, id);
    }

    /** One alternative against a dimension key: its id or glob. */
    public static Predicate<String> dimension(ResourceKey<?> dim) {
        String id = dim.location().toString();
        return m -> HintBook.glob(m, id);
    }

    private static boolean tag(String m, Predicate<ResourceLocation> test) {
        ResourceLocation t = ResourceLocation.tryParse(m.substring(1));
        return t != null && test.test(t);
    }
}
