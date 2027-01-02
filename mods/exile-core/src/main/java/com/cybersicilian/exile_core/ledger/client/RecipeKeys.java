package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.compat.TopPacks;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.Met;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import com.mojang.blaze3d.platform.InputConstants;
import javax.annotation.Nullable;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * Looking things up from any screen: over a thing, R opens the Ledger at what makes it, U at what it makes, and A marks
 * it in the Catalogue (a written list of things goes on the Plan instead); the Ledger's own key opens the Catalogue. Escape goes back to the screen. They are screen keys
 * ({@code exile_keys/pack.json}), and typing in a text field is never taken for one.
 */
public final class RecipeKeys {
    static final KeyMapping MAKING = key("recipes", GLFW.GLFW_KEY_R), USING = key("uses", GLFW.GLFW_KEY_U), MARK = key("mark", GLFW.GLFW_KEY_A);

    private RecipeKeys() {}

    private static KeyMapping key(String id, int key) {
        return new KeyMapping("key.exile_core." + id, KeyConflictContext.GUI, InputConstants.Type.KEYSYM, key, "key.categories.exile_core");
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(MAKING);
            e.register(USING);
            e.register(MARK);
        });
        TopPacks.register(modBus, "ledger_paper", "Exile: recipes drawn on the Ledger's paper");
        InventoryCatalogue.init();
        NeoForge.EVENT_BUS.addListener(RecipeKeys::onKey);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> {
            if (e.getPlayer().connection.hasChannel(Met.Sync.TYPE)) Known.await();
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            Known.forget();
            LedgerClient.disconnected();
            CataloguePage.disconnected();
            RecipesPage.disconnected();
            SlotDimmer.disconnected();
        });
        SketchCarry.init();
        SlotDimmer.init(modBus);
    }

    private static void onKey(ScreenEvent.KeyPressed.Pre e) {
        Screen screen = e.getScreen();
        if (screen instanceof LedgerScreen || Minecraft.getInstance().player == null) return;
        if (screen.getFocused() instanceof EditBox box && box.isFocused()) return;   // typing
        InputConstants.Key key = InputConstants.getKey(e.getKeyCode(), e.getScanCode());
        if (screen instanceof AbstractContainerScreen<?> && LedgerClient.OPEN.getKey().equals(key)) {
            LedgerRecipes.catalogue();
            e.setCanceled(true);
            return;
        }
        boolean making = MAKING.isActiveAndMatches(key), using = USING.isActiveAndMatches(key), mark = MARK.isActiveAndMatches(key);
        if (!making && !using && !mark) return;
        Thing t = under(screen);
        if (t == null) return;
        if (mark && RecipeBook.list(t.stack()) instanceof List<Thing> list && !list.isEmpty()) {
            list.forEach(l -> Jotter.goal(l, l.amount()));
            LedgerRecipes.plan();
        } else if (mark) Jotter.mark(t);
        else LedgerRecipes.show(t, making ? Look.MAKING : Look.USING);
        e.setCanceled(true);
    }

    /** The thing under the mouse on any screen: the topmost panel, a slot or a mod-provided ingredient. */
    @Nullable
    private static Thing under(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        double mx = mc.mouseHandler.xpos() * screen.width / mc.getWindow().getScreenWidth();
        double my = mc.mouseHandler.ypos() * screen.height / mc.getWindow().getScreenHeight();
        if (InventoryCatalogue.covers(screen, mx, my)) return InventoryCatalogue.under(screen, mx, my);
        if (NearbyPanel.covers(screen, mx, my)) return NearbyPanel.under(screen, mx, my);
        if (screen instanceof AbstractContainerScreen<?> c) {
            Slot slot = c.getSlotUnderMouse();
            if (slot != null && slot.hasItem()) return ItemThing.of(slot.getItem()).times(1);
        }
        return RecipeBook.under(screen, mx, my);
    }
}
