package net.saksolm.monsterexpansion.screen.entry;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public record MonsterologyEntry(
   ResourceLocation refId,
   MonsterRef ref,
   Component title,
   Component type,
   int threatLevel,
   int sortOrder,
   ResourceLocation biomeTag,
   boolean hasElementalEffectiveness,
   boolean hasHitzones,
   ResourceLocation silhouetteTexture,
   ResourceLocation hitzoneTexture,
   int iceEffectiveness,
   int fireEffectiveness,
   Component lore,
   Component fightingTips,
   List<MonsterologyEntry.DropData> drops
) {
   public static record DropData(ItemStack item, int rarity, String range, String chance, boolean tailDrop) {
   }
}
