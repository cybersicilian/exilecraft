package net.saksolm.monsterexpansion.util;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

public class ModDamageTypes {
   public static final ResourceKey<DamageType> GUARD_BREAK = ResourceKey.create(
      Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "guard_break")
   );
}
