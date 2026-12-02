package com.cybersicilian.exile_core.bestiary.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;

/**
 * Where a creature is found, as pictures: a biome's own icon (the blocks atlas's {@code biome/} sprites the pack draws
 * for EMI Ores, {@code tools/biome-icons}), a biome tag's by the first of its biomes that has one, a dimension's ground.
 * A place with no picture is only its name.
 */
record BestiaryRange(List<Place> places) {
    private static final Map<String, ItemLike> GROUND = Map.of("minecraft:overworld", Items.GRASS_BLOCK,
            "minecraft:the_nether", Items.NETHERRACK, "minecraft:the_end", Items.END_STONE);

    record Place(Component name, @Nullable TextureAtlasSprite sprite, ItemStack item) {
        boolean pictured() { return sprite != null || !item.isEmpty(); }
    }

    static BestiaryRange of(List<String> habitat) {
        Registry<Biome> biomes = Minecraft.getInstance().level == null ? null
                : Minecraft.getInstance().level.registryAccess().registry(Registries.BIOME).orElse(null);
        List<Place> out = new ArrayList<>();
        for (String id : habitat) {
            boolean tag = id.startsWith("#");
            ResourceLocation at = ResourceLocation.tryParse(tag ? id.substring(1) : id);
            if (at == null) continue;
            ItemLike ground = GROUND.get(id);
            TextureAtlasSprite icon = biomes == null || ground != null ? null : tag ? ofTag(biomes, at) : sprite(at);
            out.add(new Place(name(at, tag), icon, ground == null ? ItemStack.EMPTY : new ItemStack(ground)));
        }
        return new BestiaryRange(List.copyOf(out));
    }

    private static @Nullable TextureAtlasSprite ofTag(Registry<Biome> biomes, ResourceLocation tag) {
        return biomes.getTag(TagKey.create(Registries.BIOME, tag)).stream().flatMap(set -> set.stream())
                .map(Holder::unwrapKey).flatMap(Optional::stream).map(k -> sprite(k.location()))
                .filter(s -> s != null).findFirst().orElse(null);
    }

    private static @Nullable TextureAtlasSprite sprite(ResourceLocation biome) {
        TextureAtlasSprite s = Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(biome.withPrefix("biome/"));
        return s.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? null : s;
    }

    /** A biome's name, else the id in words: {@code #c:is_swamp} reads "Swamp". */
    private static Component name(ResourceLocation id, boolean tag) {
        String key = "biome." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        if (!tag && Language.getInstance().has(key)) return Component.translatable(key);
        String words = id.getPath().substring(id.getPath().lastIndexOf('/') + 1).replace('_', ' ');
        if (tag && words.startsWith("is ")) words = words.substring(3);
        return Component.literal(words.isEmpty() ? id.toString() : words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1));
    }
}
