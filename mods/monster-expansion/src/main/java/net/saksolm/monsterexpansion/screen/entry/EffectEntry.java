package net.saksolm.monsterexpansion.screen.entry;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class EffectEntry {
   public final ResourceLocation effectTexture;
   public final Component name;
   public final Component description;
   public final int iconWidth;
   public final int iconHeight;
   public final int severity;
   public final List<RemedyEntry> remedies;
   public final List<MonsterEntry> monsters;

   public EffectEntry(
      ResourceLocation effectTexture,
      Component name,
      Component description,
      int iconWidth,
      int iconHeight,
      int severity,
      List<RemedyEntry> remedies,
      List<MonsterEntry> monsters
   ) {
      this.effectTexture = effectTexture;
      this.name = name;
      this.description = description;
      this.iconWidth = iconWidth;
      this.iconHeight = iconHeight;
      this.severity = severity;
      this.remedies = remedies;
      this.monsters = monsters;
   }

   public EffectEntry(
      ResourceLocation effectTexture, Component name, Component description, int iconWidth, int iconHeight, int severity, List<RemedyEntry> remedies
   ) {
      this(effectTexture, name, description, iconWidth, iconHeight, severity, remedies, List.of());
   }

   public EffectEntry(ResourceLocation effectTexture, Component name, int iconWidth, int iconHeight, int severity, List<RemedyEntry> remedies) {
      this(effectTexture, name, Component.literal("temp"), iconWidth, iconHeight, severity, remedies, List.of());
   }

   public EffectEntry(ResourceLocation effectTexture, Component name) {
      this(effectTexture, name, Component.literal("temp"), 18, 18, 1, List.of(), List.of());
   }
}
