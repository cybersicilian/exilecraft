package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * A Ledger page of things that can be looked up: a click on one opens what makes it, a right click what it makes, and
 * the keys of {@link RecipeKeys} do the same and mark it. With Shift a click takes a sketch of it back to the screen the
 * Ledger was opened from, where one can be put down there ({@link SketchCarry}); with Control, in creative, a click takes
 * a stack of it.
 */
abstract class ThingPage {
    static final int CELL = 18;

    /** A thing on the page: the box it is drawn in, and what its tooltip says after its own words. */
    private record Place(Thing thing, int x, int y, int w, int h, List<Component> more) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    protected final LedgerScreen book;
    private final List<Place> places = new ArrayList<>();

    ThingPage(LedgerScreen book) { this.book = book; }

    /** Draws the page. */
    final void draw(LedgerCtx c) {
        places.clear();
        write(c);
    }

    protected abstract void write(LedgerCtx c);

    /** A thing with its amount, lit under the mouse. */
    protected final void thing(LedgerCtx c, Thing t, int x, int y, List<Component> more) {
        boolean over = c.mouseX() >= x - 1 && c.mouseX() < x + 17 && c.mouseY() >= y - 1 && c.mouseY() < y + 17;
        if (over) c.g().fill(x - 1, y - 1, x + 17, y + 17, 0x40A8781A);
        t.draw(c.g(), x, y);
        t.drawAmount(c.g(), c.font(), x, y);
        place(t, x - 1, y - 1, CELL, CELL, more);
    }

    protected final void place(Thing t, int x, int y, int w, int h, List<Component> more) { places.add(new Place(t, x, y, w, h, more)); }

    /** As many of the things as fit in the box, from the one first showing; a list that is longer scrolls by rows. */
    protected final void grid(LedgerCtx c, List<? extends Thing> all, int x, int y, int w, int h, ListScroll scroll) {
        int cols = Math.max(1, w / CELL), rows = Math.max(1, h / CELL);
        int from = scroll.from((all.size() + cols - 1) / cols, rows, x, y, w, h) * cols;
        for (int i = from; i < Math.min(all.size(), from + cols * rows); i++) {
            thing(c, all.get(i), x + 1 + (i - from) % cols * CELL, y + 1 + (i - from) / cols * CELL, List.of());
        }
    }

    /** The thing under the mouse, or null. */
    @Nullable
    Thing under(double mx, double my) {
        Place p = place(mx, my);
        return p == null ? null : p.thing;
    }

    @Nullable
    private Place place(double mx, double my) { return places.stream().filter(p -> p.in(mx, my)).findFirst().orElse(null); }

    // ---- the mouse and the keys --------------------------------------------------------------------------------

    boolean clicked(double mx, double my, int button) {
        Thing t = under(mx, my);
        return t != null && thingClicked(t, button);
    }

    /** What a click on a thing does, wherever on the page it is. */
    protected final boolean thingClicked(Thing t, int button) {
        Minecraft mc = Minecraft.getInstance();
        if (button == 0 && Screen.hasControlDown() && mc.player.isCreative() && !t.stack().isEmpty()) {
            take(t.stack());
        } else if (button == 0 && Screen.hasShiftDown() && Known.visible(t) && SketchCarry.offers(book.parent(), t)) {
            SketchCarry.take(book.parent(), t);
        } else if (button == 0 || button == 1) {
            book.recipes(t, button == 0 ? Look.MAKING : Look.USING);
        } else {
            return false;
        }
        return true;
    }

    /** A stack of it into the creative inventory. */
    private static void take(ItemStack of) {
        Minecraft mc = Minecraft.getInstance();
        Inventory inv = mc.player.getInventory();
        int slot = inv.getFreeSlot();
        if (slot < 0) return;
        ItemStack stack = of.copyWithCount(of.getMaxStackSize());
        inv.setItem(slot, stack);
        mc.gameMode.handleCreativeModeItemAdd(stack, slot < 9 ? slot + 36 : slot);
    }

    boolean key(int keyCode, int scanCode, double mx, double my) {
        Thing t = under(mx, my);
        if (t == null) return false;
        if (RecipeKeys.MAKING.matches(keyCode, scanCode)) book.recipes(t, Look.MAKING);
        else if (RecipeKeys.USING.matches(keyCode, scanCode)) book.recipes(t, Look.USING);
        else if (RecipeKeys.MARK.matches(keyCode, scanCode)) Jotter.mark(t);
        else if (keyCode == GLFW.GLFW_KEY_P && Known.visible(t)) Jotter.goal(t, Jotter.goalFor(t) + 1);
        else return false;
        return true;
    }

    boolean scrolled(double mx, double my, double dy) { return false; }

    /** The tooltip under the mouse, at the screen's own size; false when there is none here. */
    boolean tip(GuiGraphics g, Font font, double mx, double my, int x, int y) {
        Place p = place(mx, my);
        if (p == null) return false;
        p.thing.tip(g, font, p.more, x, y); // no mod name: the pack never names its mods to the player
        return true;
    }

    private static long nextLook;

    /** What the character carries, and what lies in storage near them, by key. */
    static java.util.Map<String, Long> store() {
        long now = net.minecraft.Util.getMillis();
        if (now >= nextLook) {
            nextLook = now + 2000;
            com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel.prefetch();
        }
        java.util.Map<String, Long> out = new java.util.HashMap<>();
        com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel.contents().forEach((id, n) -> out.merge(id.toString(), n, Long::sum));
        for (ItemStack s : Minecraft.getInstance().player.getInventory().items) {
            if (s.isEmpty()) continue;
            if (!com.cybersicilian.exile_core.holder.HolderItem.is(s)) {
                out.merge(com.cybersicilian.exile_core.recipes.ItemThing.of(s).key(), (long) s.getCount(), Long::sum);
                continue;
            }
            // a holder counts as what it holds, line by line (a packet's seeds are seeds you have, #2686)
            for (com.cybersicilian.exile_core.holder.HolderLines.Line l : com.cybersicilian.exile_core.holder.HolderItem.lines(s).lines())
                out.merge(com.cybersicilian.exile_core.recipes.ItemThing.of(l.item()).key(), (long) l.count(), Long::sum);
        }
        return out;
    }
}
