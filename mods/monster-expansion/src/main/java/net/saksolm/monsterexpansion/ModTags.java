package net.saksolm.monsterexpansion;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public class ModTags {
   public static class Blocks {
      public static final TagKey<Block> IGNATHOS_FUELS = tag("ignathos_fuels");

      private static TagKey<Block> tag(String name) {
         return BlockTags.create(ResourceLocation.fromNamespaceAndPath("monsterexpansion", name));
      }
   }

   public static class Items {
      public static final TagKey<Item> SAFE_TO_USE_WHILE_RIDING = tag("safe_to_use_while_riding");

      private static TagKey<Item> tag(String name) {
         return ItemTags.create(ResourceLocation.fromNamespaceAndPath("monsterexpansion", name));
      }
   }
}
