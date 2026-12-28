package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Optional reader APIs. Only known code below chooses classes and methods. Books contribute IDs and titles. */
final class GuideReaders {
    private GuideReaders() {}

    interface Open {
        void read() throws ReflectiveOperationException;
    }

    interface Register {
        void add(ResourceLocation id, Component title, Open open);
    }

    static void discover(Register register) {
        optional("patchouli", () -> {
            var registry = Class.forName("vazkii.patchouli.common.book.BookRegistry");
            var books = (Map<?, ?>) registry.getField("books").get(registry.getField("INSTANCE").get(null));
            for (var entry : books.entrySet()) {
                if (!(entry.getKey() instanceof ResourceLocation id) || id.getNamespace().equals("patchouli")) continue;
                Object book = entry.getValue();
                String name = (String) book.getClass().getField("name").get(book);
                register.add(id, Component.translatable(name), () -> {
                    Object api = call("vazkii.patchouli.api.PatchouliAPI", "get");
                    Class.forName("vazkii.patchouli.api.PatchouliAPI$IPatchouliAPI")
                            .getMethod("openBookGUI", ResourceLocation.class).invoke(api, id);
                });
            }
        });
        optional("modonomicon", () -> {
            Object data = call("com.klikli_dev.modonomicon.data.BookDataManager", "get");
            var books = (Map<?, ?>) data.getClass().getMethod("getBooks").invoke(data);
            for (var entry : books.entrySet()) {
                if (!(entry.getKey() instanceof ResourceLocation id) || id.getNamespace().equals("modonomicon")) continue;
                Object book = entry.getValue();
                String name = (String) book.getClass().getMethod("getName").invoke(book);
                register.add(id, Component.translatable(name), () -> {
                    Object gui = call("com.klikli_dev.modonomicon.client.gui.BookGuiManager", "get");
                    var address = Class.forName("com.klikli_dev.modonomicon.client.gui.book.BookAddress");
                    Object start = address.getMethod("defaultFor", ResourceLocation.class).invoke(null, id);
                    gui.getClass().getMethod("openBook", address).invoke(gui, start);
                });
            }
        });
        optional("guideme", () -> {
            var getId = Class.forName("guideme.Guide").getMethod("getId");
            for (Object book : (Collection<?>) call("guideme.Guides", "getAll")) {
                ResourceLocation id = (ResourceLocation) getId.invoke(book);
                if (id.getNamespace().equals("guideme")) continue;
                Component title = Component.translatableWithFallback("item." + id.toLanguageKey(),
                        id.getPath().replace('_', ' '));
                register.add(id, title, () -> Class.forName("guideme.GuidesCommon")
                        .getMethod("openGuide", Player.class, ResourceLocation.class)
                        .invoke(null, Minecraft.getInstance().player, id));
            }
        });
    }

    private static void optional(String mod, Open discover) {
        if (!ModList.get().isLoaded(mod)) return;
        try {
            discover.read();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            ExileCore.LOGGER.warn("Could not index {} guides", mod, ex);
        }
    }

    static Object call(String type, String method) throws ReflectiveOperationException {
        return Class.forName(type).getMethod(method).invoke(null);
    }

    static void screen(String type) throws ReflectiveOperationException {
        Minecraft.getInstance().setScreen(Class.forName(type).asSubclass(Screen.class).getConstructor().newInstance());
    }

    static void dictionary(ItemStack stack) throws ReflectiveOperationException {
        Minecraft.getInstance().setScreen(Class.forName("com.github.alexthe666.alexsmobs.client.gui.GUIAnimalDictionary")
                .asSubclass(Screen.class).getConstructor(ItemStack.class).newInstance(stack));
    }

    static void tinkers(String volume, Component title) throws ReflectiveOperationException {
        Object book = Class.forName("slimeknights.tconstruct.library.client.book.TinkerBook")
                .getField(volume.toUpperCase(Locale.ROOT)).get(null);
        // Use the non-inventory overload. No slot, book pickup or page-update packets.
        book.getClass().getMethod("openGui", Component.class, String.class, Consumer.class)
                .invoke(book, title, "", (Consumer<String>) ignored -> {});
    }

    static void engineering() throws ReflectiveOperationException {
        Object manual = call("blusunrize.immersiveengineering.api.ManualHelper", "getManual");
        Minecraft.getInstance().setScreen((Screen) manual.getClass().getMethod("getGui").invoke(manual));
    }

    static void moves() throws ReflectiveOperationException {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(Class.forName("punchymoves.client.tutorial.TutorialScreen").asSubclass(Screen.class)
                .getConstructor(Screen.class).newInstance(mc.screen));
    }
}
