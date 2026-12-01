package net.saksolm.monsterexpansion.block;

import java.util.function.Supplier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.saksolm.monsterexpansion.recipe.FoundryRecipe;
import net.saksolm.monsterexpansion.screen.FoundryMenu;

public class ModBlocks {
   public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "monsterexpansion");
   public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "monsterexpansion");
   public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(ForgeRegistries.MENU_TYPES, "monsterexpansion");
   public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, "monsterexpansion");
   public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(
      ForgeRegistries.RECIPE_SERIALIZERS, "monsterexpansion"
   );
   public static final RegistryObject<Block> FOUNDRY = registerBlockWithItem(
      "foundry",
      () -> new FoundryBlock(
            Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.5F, 6.0F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
         )
   );
   public static final RegistryObject<Block> ENTITY_MARKER = BLOCKS.register(
      "entity_marker", () -> new EntityMarkerBlock(Properties.of().noCollission().noOcclusion().strength(-1.0F, 3600000.0F).pushReaction(PushReaction.DESTROY))
   );
   public static final RegistryObject<Block> FOUNDRY_PLACEHOLDER = BLOCKS.register(
      "foundry_placeholder",
      () -> new FoundryPlaceholderBlock(Properties.of().mapColor(MapColor.COLOR_GRAY).strength(-1.0F).noOcclusion().pushReaction(PushReaction.DESTROY))
   );
   public static final RegistryObject<MenuType<FoundryMenu>> FOUNDRY_MENU = MENU_TYPES.register(
      "foundry_menu", () -> IForgeMenuType.create((containerId, inventory, buffer) -> new FoundryMenu(containerId, inventory, buffer))
   );
   public static final RegistryObject<RecipeType<FoundryRecipe>> FOUNDRY_RECIPE_TYPE = RECIPE_TYPES.register("foundry", () -> new RecipeType<FoundryRecipe>() {
      });
   public static final RegistryObject<RecipeSerializer<FoundryRecipe>> FOUNDRY_RECIPE_SERIALIZER = RECIPE_SERIALIZERS.register(
      "foundry", () -> FoundryRecipe.Serializer.INSTANCE
   );

   private static <T extends Block> RegistryObject<T> registerBlockWithItem(String name, Supplier<T> block) {
      RegistryObject<T> toReturn = BLOCKS.register(name, block);
      registerBlockItem(name, toReturn);
      return toReturn;
   }

   private static <T extends Block> RegistryObject<Item> registerBlockItem(String name, RegistryObject<T> block) {
      return ITEMS.register(name, () -> new BlockItem((Block)block.get(), new net.minecraft.world.item.Item.Properties()));
   }

   public static void register(IEventBus eventBus) {
      BLOCKS.register(eventBus);
      ITEMS.register(eventBus);
      MENU_TYPES.register(eventBus);
      RECIPE_TYPES.register(eventBus);
      RECIPE_SERIALIZERS.register(eventBus);
   }
}
