package net.saksolm.monsterexpansion.datagen;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.BiomeTagsProvider;
import net.minecraft.data.tags.TagsProvider.TagAppender;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModBiomeTagProvider extends BiomeTagsProvider {
   public static final TagKey<Biome> SKRYTHE_SPAWN_BIOMES = TagKey.create(
      Registries.BIOME, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "skrythe_spawn_biomes")
   );

   public ModBiomeTagProvider(PackOutput output, CompletableFuture<Provider> lookupProvider, ExistingFileHelper existingFileHelper) {
      super(output, lookupProvider, "monsterexpansion", existingFileHelper);
   }

   protected void addTags(Provider provider) {
      List<String> spawnEntries = List.of("#minecraft:is_overworld");
      TagAppender<Biome> builder = this.tag(SKRYTHE_SPAWN_BIOMES);

      for (String entry : spawnEntries) {
         if (entry.startsWith("#")) {
            builder.addTag(TagKey.create(Registries.BIOME, ResourceLocation.parse(entry.substring(1))));
         } else {
            builder.addOptional(ResourceLocation.parse(entry));
         }
      }
   }
}
