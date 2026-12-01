package net.saksolm.monsterexpansion.screen.entry;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class MonsterRef {
   public final Component name;
   public final ResourceLocation smallIcon;
   public final ResourceLocation bigIcon;
   public final ResourceLocation entityId;
   public final boolean tempered;
   public final float scale;

   public MonsterRef(Component name, ResourceLocation smallIcon, ResourceLocation bigIcon, ResourceLocation entityId, boolean tempered, float scale) {
      this.name = name;
      this.smallIcon = smallIcon;
      this.bigIcon = bigIcon;
      this.entityId = entityId;
      this.tempered = tempered;
      this.scale = scale;
   }
}
