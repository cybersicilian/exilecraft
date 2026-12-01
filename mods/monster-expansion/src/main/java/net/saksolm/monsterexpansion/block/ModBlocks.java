package net.saksolm.monsterexpansion.block;

import net.minecraft.core.registries.Registries;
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
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.saksolm.monsterexpansion.recipe.FoundryRecipe;
import net.saksolm.monsterexpansion.screen.FoundryMenu;

public class ModBlocks {
   public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, "monsterexpansion");
   public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, "monsterexpansion");
   public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, "monsterexpansion");
   public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, "monsterexpansion");
   public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "monsterexpansion"
   );
   public static final DeferredHolder<Block, Block> FOUNDRY = registerBlockWithItem(
      "foundry",
      () -> new FoundryBlock(
            Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3.5F, 6.0F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
         )
   );
   public static final DeferredHolder<Block, Block> ENTITY_MARKER = BLOCKS.register(
      "entity_marker", () -> new EntityMarkerBlock(Properties.of().noCollission().noOcclusion().strength(-1.0F, 3600000.0F).pushReaction(PushReaction.DESTROY))
   );
   public static final DeferredHolder<Block, Block> FOUNDRY_PLACEHOLDER = BLOCKS.register(
      "foundry_placeholder",
      () -> new FoundryPlaceholderBlock(Properties.of().mapColor(MapColor.COLOR_GRAY).strength(-1.0F).noOcclusion().pushReaction(PushReaction.DESTROY))
   );
   public static final DeferredHolder<MenuType<?>, MenuType<FoundryMenu>> FOUNDRY_MENU = MENU_TYPES.register(
      "foundry_menu", () -> IMenuTypeExtension.create((containerId, inventory, buffer) -> new FoundryMenu(containerId, inventory, buffer))
   );
   public static final DeferredHolder<RecipeType<?>, RecipeType<FoundryRecipe>> FOUNDRY_RECIPE_TYPE = RECIPE_TYPES.register("foundry", () -> new RecipeType<FoundryRecipe>() {
      });
   public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FoundryRecipe>> FOUNDRY_RECIPE_SERIALIZER = RECIPE_SERIALIZERS.register(
      "foundry", () -> FoundryRecipe.Serializer.INSTANCE
   );

   private static <T extends Block> DeferredHolder<Block, T> registerBlockWithItem(String name, Supplier<T> block) {
      DeferredHolder<Block, T> toReturn = BLOCKS.register(name, block);
      registerBlockItem(name, toReturn);
      return toReturn;
   }

   private static <T extends Block> DeferredHolder<Item, Item> registerBlockItem(String name, DeferredHolder<Block, T> block) {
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
