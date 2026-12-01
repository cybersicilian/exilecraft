package net.saksolm.monsterexpansion.screen.entry;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class RemedyEntry {
   public final Component text;
   public final ResourceLocation itemTexture;

   public RemedyEntry(Component text, ResourceLocation itemTexture) {
      this.text = text;
      this.itemTexture = itemTexture;
   }

   public RemedyEntry(Component text) {
      this(text, null);
   }
}
