package net.saksolm.monsterexpansion.block;

import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModPaintings {
   public static final DeferredRegister<PaintingVariant> PAINTING_VARIANTS = DeferredRegister.create(ForgeRegistries.PAINTING_VARIANTS, "monsterexpansion");
   public static final RegistryObject<PaintingVariant> LEIVEKILTH = PAINTING_VARIANTS.register("leivekilth", () -> new PaintingVariant(64, 48));
   public static final RegistryObject<PaintingVariant> SKRYTHE = PAINTING_VARIANTS.register("skrythe", () -> new PaintingVariant(48, 48));
   public static final RegistryObject<PaintingVariant> RHYZA = PAINTING_VARIANTS.register("rhyza", () -> new PaintingVariant(64, 32));

   public static void register(IEventBus eventBus) {
      PAINTING_VARIANTS.register(eventBus);
   }
}
