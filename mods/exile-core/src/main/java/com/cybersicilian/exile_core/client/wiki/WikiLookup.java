package com.cybersicilian.exile_core.client.wiki;

import com.mojang.blaze3d.platform.InputConstants;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * Look it up (#456): with an item under the cursor in an inventory screen, one key opens that item's page on the pack
 * wiki, through Minecraft's own link-confirm screen. The wiki routes {@code #id/<namespace>:<path>} to the page that
 * holds the id (a variant, a material form or an item without its own page lands on its shared page). With no item
 * under the cursor the key does nothing and the press goes on to the screen.
 *
 * <p>The binding is a screen key: its own context is GUI, and the pack's key rules
 * ({@code assets/exile_core/exile_keys/pack.json}) give it the {@code screen} condition. I ("information") because
 * W is Ponder's and G the guide's in screens, and EMI and JEI keep R, U and A.
 */
public final class WikiLookup {
    /** The published wiki (tools/wiki/README.md, "Publish"). */
    public static final String WIKI = "https://cybersicilian.github.io/friendsgiving-mc-27/";
    static final KeyMapping KEY = new KeyMapping("key.exile_core.wiki", KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, "key.categories.exile_core");

    private WikiLookup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener(WikiLookup::onKey);
    }

    /** The wiki address for an item id: {@code minecraft:stone} → {@code …#id/minecraft%3Astone}. */
    public static String url(String id) {
        return WIKI + "#id/" + URLEncoder.encode(id, StandardCharsets.UTF_8);
    }

    static void onKey(ScreenEvent.KeyPressed.Pre e) {
        if (!(e.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        if (screen.getFocused() instanceof EditBox box && box.isFocused()) return; // typing in a search field
        if (!KEY.isActiveAndMatches(InputConstants.getKey(e.getKeyCode(), e.getScanCode()))) return;
        Slot slot = screen.getSlotUnderMouse();
        ItemStack stack = slot == null ? ItemStack.EMPTY : slot.getItem();
        if (stack.isEmpty()) return;
        ConfirmLinkScreen.confirmLinkNow(screen, url(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()));
        e.setCanceled(true);
    }
}
