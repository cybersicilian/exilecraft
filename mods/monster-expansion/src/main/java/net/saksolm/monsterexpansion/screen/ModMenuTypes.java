package net.saksolm.monsterexpansion.screen;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModMenuTypes {
   public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "monsterexpansion");
   public static final DeferredHolder<MenuType<?>, MenuType<MonsterMenu>> SKRYTHE_MENU = registerMenuType(MonsterMenu::new, "skrythe_menu");
   public static final DeferredHolder<MenuType<?>, MenuType<KobekoMenu>> KOBEKO_MENU = registerMenuType(KobekoMenu::new, "kobeko_menu");
   public static final DeferredHolder<MenuType<?>, MenuType<ArborixMenu>> ARBORIX_MENU = registerMenuType(ArborixMenu::new, "arborix_menu");

   private static <T extends AbstractContainerMenu> DeferredHolder<MenuType<?>, MenuType<T>> registerMenuType(IContainerFactory<T> factory, String name) {
      return MENUS.register(name, () -> IMenuTypeExtension.create(factory));
   }

   public static void register(IEventBus eventBus) {
      MENUS.register(eventBus);
   }
}
