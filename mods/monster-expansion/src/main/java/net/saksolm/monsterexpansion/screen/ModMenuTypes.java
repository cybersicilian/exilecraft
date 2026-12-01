package net.saksolm.monsterexpansion.screen;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.IContainerFactory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModMenuTypes {
   public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, "monsterexpansion");
   public static final RegistryObject<MenuType<MonsterMenu>> SKRYTHE_MENU = registerMenuType(MonsterMenu::new, "skrythe_menu");
   public static final RegistryObject<MenuType<KobekoMenu>> KOBEKO_MENU = registerMenuType(KobekoMenu::new, "kobeko_menu");
   public static final RegistryObject<MenuType<ArborixMenu>> ARBORIX_MENU = registerMenuType(ArborixMenu::new, "arborix_menu");

   private static <T extends AbstractContainerMenu> RegistryObject<MenuType<T>> registerMenuType(IContainerFactory<T> factory, String name) {
      return MENUS.register(name, () -> IForgeMenuType.create(factory));
   }

   public static void register(IEventBus eventBus) {
      MENUS.register(eventBus);
   }
}
