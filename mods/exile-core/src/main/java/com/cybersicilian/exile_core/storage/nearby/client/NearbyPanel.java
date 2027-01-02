package com.cybersicilian.exile_core.storage.nearby.client;

import com.cybersicilian.exile_core.inventory.CarriedSlots;
import com.cybersicilian.exile_core.ledger.client.InventoryFilters;
import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.storage.nearby.NearbyStorage;
import com.cybersicilian.exile_core.storage.nearby.NearbySnapshot;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import com.cybersicilian.exile_core.ui.client.InventoryTab;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Nearby storage beside your inventory (any inventory view, {@link InventoryViews}): a dark panel right of it listing what the
 * stockpiles and containers within reach hold. Type to search (the containers and stockpile cells holding a match
 * light up in the world, and stay lit a few seconds after you close the inventory, so you can walk to them); click
 * an item to take a stack; the button stacks your loose items (not the hotbar) into the storage that already
 * holds them.
 */
public final class NearbyPanel {
    private static final int CELL = NearbyLayout.CELL, GOLD = DuskArt.opaque(Dusk.GILT_HI);
    private static final InventoryFilters filters = new InventoryFilters();
    private static boolean marked;
    private static int edition, pressed = -1;
    private static List<Catalogue.Entry> stock = List.of();
    private static Catalogue.Sift scan;
    static final int EDGE = DuskArt.opaque(Dusk.SLOT_EDGE), SHADE = DuskArt.opaque(Dusk.SLOT), INK = DuskArt.opaque(Dusk.TEXT), FADED = DuskArt.opaque(Dusk.MUTED);
    /** The dusk look's small pieces (tools/gui/dusk_textures.py). */
    static final ResourceLocation SHEET = sprite("sheet"), SLOT = sprite("slot"), SLOT_HOVER = sprite("slot_hover"),
            BUTTON = sprite("button"), BUTTON_HOVER = sprite("button_hover");

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "dusk/" + name);
    }
    static final long LINGER_MS = 8000;

    static Map<ResourceLocation, Long> contents = Map.of();
    static List<Catalogue.Entry> shown = List.of();
    static List<BlockPos> found = List.of();
    static long foundUntil;
    static EditBox search;
    /** The reach the server last reported; the stump's Act 0 reach until then. */
    static int reach = 4;
    static int scroll;
    private static NearbySnapshot snapshot = NearbySnapshot.EMPTY;
    private static NearbyRequests requests = new NearbyRequests();

    private NearbyPanel() {}

    private static long nextSupplyLook;

    /** One refresh cadence shared by open recipes, plans and world previews. */
    public static Map<ResourceLocation, Long> supplies() {
        long now = Util.getMillis();
        if (now >= nextSupplyLook && Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new NearbyStorage.Look(true));
            nextSupplyLook = now + 2000;
        }
        return contents;
    }

    /** What the stockpiles and containers within reach held when last asked. */
    public static Map<ResourceLocation, Long> contents() { return contents; }

    /** Send just after Open, without waiting for the server to return the menu. No inventory edits. */
    public static void prefetch() {
        PacketDistributor.sendToServer(new NearbyStorage.Look());
        requests.prefetched(Util.getMillis());
        nextSupplyLook = Util.getMillis() + 2000;
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            snapshot = NearbySnapshot.EMPTY;
            requests = new NearbyRequests();
            nextSupplyLook = 0;
            contents = Map.of();
            shown = stock = List.of();
            scan = null;
            marked = false;
            filters.clear();
            scroll = 0;
            pressed = -1;
            found = List.of();
            search = null;
        });
        NearbyStorage.onContents = c -> {
            var next = snapshot.apply(c);
            if (next == null) {
                PacketDistributor.sendToServer(new NearbyStorage.Look());
                return;
            }
            snapshot = next;
            contents = next.items();
            reach = c.reach();
            // Keep counts available to the Ledger even while the drawer is closed.
            if (InventoryTab.NEARBY.expanded()) rebuild();
            else scan = null;
        };
        NearbyStorage.onFound = f -> {
            if (!InventoryTab.NEARBY.expanded() || !active() || shown.isEmpty()) return;
            found = f.at();
            foundUntil = search == null ? System.currentTimeMillis() + LINGER_MS : Long.MAX_VALUE;
        };
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onInit);
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Pre e) -> {
            var s = InventoryViews.of(e.getScreen());
            if (s != null) place(layout(s), s);
        });
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onRender);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, NearbyPanel::onClick);
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonReleased.Pre e) -> {
            if (InventoryViews.of(e.getScreen()) != null && pressed == e.getButton()) {
                pressed = -1;
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, NearbyPanel::onScroll);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onKey);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onClose);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onTick);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onLevel);
    }

    private static NearbyLayout layout(AbstractContainerScreen<?> s) {
        if (!InventoryTab.NEARBY.expanded()) return null;
        return NearbyLayout.fit(s.width, s.height, InventoryViews.right(s), InventoryViews.top(s), s.getGuiTop() + s.getYSize());
    }

    public static int right(AbstractContainerScreen<?> s) {
        var b = InventoryViews.of(s) == null ? null : layout(s);
        return b == null ? InventoryViews.right(s) : Math.max(InventoryViews.right(s), b.x() + b.width());
    }

    public static boolean covers(Screen screen, double x, double y) {
        var s = InventoryViews.of(screen);
        var b = s == null ? null : layout(s);
        return b != null && b.contains(x, y);
    }

    @javax.annotation.Nullable
    public static Thing under(Screen screen, double x, double y) {
        var s = InventoryViews.of(screen);
        var b = s == null ? null : layout(s);
        if (b == null) return null;
        int cell = b.cell(x, y), index = scroll * b.columns() + cell;
        return cell < 0 || index >= shown.size() ? null : shown.get(index).thing;
    }

    private static void place(NearbyLayout b, AbstractContainerScreen<?> screen) {
        if (search == null) return;
        boolean opening = !search.visible && b != null;
        search.visible = b != null;
        if (b == null) {
            if (search.isFocused()) screen.setFocused(null);
            found = List.of();
            requests.edited(true);
            return;
        }
        if (opening) {
            if (scan == null || !scan.over(stock)) rebuild();
            if (active()) requests.edited(false);
        }
        search.setX(b.x() + 8);
        search.setY(b.y() + 21);
        search.setWidth(b.width() - 26);
        scroll = b.clamp(scroll, shown.size());
    }

    // ---- Events ----------------------------------------------------------------------------------------------

    static void onInit(ScreenEvent.Init.Post e) {
        AbstractContainerScreen<?> s = InventoryViews.of(e.getScreen());
        if (s == null) return;
        Font font = Minecraft.getInstance().font;
        search = new EditBox(font, 0, 0, 64, 10, Component.translatable("exile_core.nearby.search"));
        search.setBordered(false);
        search.setTextColor(INK);
        search.setTextColorUneditable(FADED);
        search.setMaxLength(InventoryFilters.MAX_QUERY);
        search.setHint(hint("search").copy().withColor(Dusk.MUTED));
        search.setValue(filters.typed());
        search.setResponder(q -> {
            filters.edit(q);
            changed();
        });
        search.visible = false;
        place(layout(s), s);
        e.addListener(search);
        if (requests.needsLook(Util.getMillis(), s.getMenu() instanceof CarriedSlots)) {
            PacketDistributor.sendToServer(new NearbyStorage.Look());
        }
    }

    static void onTick(ClientTickEvent.Post e) {
        if (InventoryViews.of(Minecraft.getInstance().screen) == null) return;
        if (!InventoryTab.NEARBY.expanded()) {
            // The Ledger still uses storage counts for its shopping list. Skip searches and highlights.
            if (requests.refreshDue()) PacketDistributor.sendToServer(new NearbyStorage.Look(true));
            return;
        }
        if (scan != null && !scan.over(stock)) rebuild();
        else if (marked && edition != Jotter.edition()) refilter();
        if (scan != null && !scan.done()) {
            shown = scan.found(Util.getNanos() + 1_000_000L);
            if (scan.done()) requests.edited(!active());
        }
        boolean refresh = requests.refreshDue();
        if (requests.findDue(refresh) && active() && !shown.isEmpty()) find(refresh);
        else if (refresh) PacketDistributor.sendToServer(new NearbyStorage.Look(true));
    }

    static void onClose(ScreenEvent.Closing e) {
        if (InventoryViews.of(e.getScreen()) != null) {
            if (requests.flush() && InventoryTab.NEARBY.expanded() && Minecraft.getInstance().getConnection() != null) find();
            if (!found.isEmpty()) foundUntil = System.currentTimeMillis() + LINGER_MS;
            search = null;
            pressed = -1;
        }
    }

    /** Typing in the search box must not close the inventory or swap hotbar slots. */
    static void onKey(ScreenEvent.KeyPressed.Pre e) {
        if (!InventoryTab.NEARBY.expanded() || InventoryViews.of(e.getScreen()) == null || search == null || !search.isFocused()) return;
        if (e.getKeyCode() == GLFW.GLFW_KEY_TAB) return;
        if (e.getKeyCode() == GLFW.GLFW_KEY_ESCAPE) {
            search.setFocused(false);
            e.getScreen().setFocused(null);
        } else {
            search.keyPressed(e.getKeyCode(), e.getScanCode(), e.getModifiers());
        }
        e.setCanceled(true);
    }

    static void onRender(ScreenEvent.Render.Post e) {
        AbstractContainerScreen<?> s = InventoryViews.of(e.getScreen());
        if (s == null) return;
        var b = layout(s);
        if (b == null) return;
        GuiGraphics g = e.getGuiGraphics();
        g.pose().pushPose();
        if (b.x() < InventoryViews.right(s)) g.pose().translate(0, 0, 350);
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int x = b.x(), y = b.y(), h = b.height(), w = b.width(), cols = b.columns(), rows = b.rows();
        int mx = e.getMouseX(), my = e.getMouseY();
        int filter = b.filter(mx, my);
        g.pose().pushPose();
        g.pose().translate(0, 0, 100);
        g.blitSprite(SHEET, x, y, w, h);
        Component title = Component.translatable("exile_core.nearby.title", reach);
        if (font.width(title) > w - 24) title = Component.translatable("exile_core.nearby.title_short", reach);
        g.drawString(font, font.plainSubstrByWidth(title.getString(), w - 24), x + 6, y + 6, INK, false);
        g.drawString(font, marked ? "★" : "☆", x + w - 16, y + 6, marked || b.star(mx, my) ? GOLD : INK, false);
        g.fill(x + 5, y + 18, x + w - 5, y + 32, SHADE);
        g.fill(x + 5, y + 31, x + w - 5, y + 32, search != null && search.isFocused() ? GOLD : EDGE);
        if (active()) g.drawString(font, "×", x + w - 14, y + 21, b.clear(mx, my) ? GOLD : INK, false);
        for (int i = 0; i < InventoryFilters.COUNT; i++) {
            filters.draw(g, i, b.filterX(i), b.filterY(), b.filterSize(), filter == i);
        }
        g.pose().popPose();
        if (search != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 101);
            search.render(g, e.getMouseX(), e.getMouseY(), e.getPartialTick());
            g.pose().popPose();
        }

        int gx = b.gridX(), gy = b.gridY();
        ItemStack hovered = ItemStack.EMPTY;
        g.pose().pushPose();
        g.pose().translate(0, 0, 100);
        if (shown.isEmpty()) {
            Component none = Component.translatable(scan != null && !scan.done() ? "exile_core.recipes.sidebar.loading"
                    : contents.isEmpty() ? "exile_core.nearby.empty" : "exile_core.nearby.no_match");
            int ly = gy + 1;
            for (var line : font.split(none, w - 12)) {
                if (ly + font.lineHeight > b.buttonY()) break;
                g.drawString(font, line, x + 6, ly, FADED, false);
                ly += font.lineHeight;
            }
        }
        for (int i = 0; i < cols * rows; i++) {
            int idx = scroll * cols + i;
            if (idx >= shown.size()) break;
            int cx = gx + (i % cols) * CELL, cy = gy + (i / cols) * CELL;
            ItemStack st = shown.get(idx).thing.stack();
            boolean over = b.cell(mx, my) == i;
            g.blitSprite(over ? SLOT_HOVER : SLOT, cx, cy, CELL, CELL);
            g.renderItem(st, cx + 1, cy + 1);
            String n = compact(contents.getOrDefault(BuiltInRegistries.ITEM.getKey(st.getItem()), 0L));
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawString(font, n, cx + CELL - 1 - font.width(n), cy + CELL - 9, 0xFFFFFFFF, true);
            g.pose().popPose();
            if (over) hovered = st;
        }
        int rowsTotal = b.totalRows(shown.size());
        if (rowsTotal > rows) {
            int trackY = gy, trackH = rows * CELL - 1;
            int knobH = Math.max(6, trackH * rows / rowsTotal);
            int knobY = trackY + (trackH - knobH) * scroll / Math.max(1, rowsTotal - rows);
            g.fill(x + w - 4, trackY, x + w - 2, trackY + trackH, EDGE);
            g.fill(x + w - 4, knobY, x + w - 2, knobY + knobH, DuskArt.opaque(Dusk.GILT_DIM));
        }

        // Stack to nearby.
        int bx = x + 6, by = b.buttonY(), bw = w - 12;
        boolean overButton = b.button(mx, my);
        g.blitSprite(overButton ? BUTTON_HOVER : BUTTON, bx, by, bw, 13);
        Component label = Component.translatable("exile_core.nearby.stack");
        if (font.width(label) > bw - 2) label = Component.translatable("exile_core.nearby.stack_short");
        g.drawString(font, label, bx + (bw - font.width(label)) / 2, by + 3, INK, false);
        g.pose().popPose();

        if (!hovered.isEmpty()) {
            List<Component> tip = new ArrayList<>(Screen.getTooltipFromItem(mc, hovered));
            tip.add(Component.translatable("exile_core.nearby.take_tip").withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(font, tip, e.getMouseX(), e.getMouseY());
        } else if (overButton) {
            g.renderTooltip(font, Component.translatable("exile_core.nearby.stack_tip"), mx, my);
        } else if (filter >= 0) {
            g.renderTooltip(font, filters.hint(filter), mx, my);
        } else if (b.star(mx, my)) {
            g.renderTooltip(font, hint(marked ? "all" : "marked"), mx, my);
        } else if (b.clear(mx, my) && active()) {
            g.renderTooltip(font, hint("clear"), mx, my);
        } else if (b.search(mx, my)) {
            g.renderComponentTooltip(font, List.of(Component.translatable("exile_core.nearby.search"),
                    hint("scope"), hint("syntax"), hint("example")), mx, my);
        }
        g.pose().popPose();
    }

    private static Component hint(String key) { return Component.translatable("exile_core.recipes.sidebar." + key); }

    static void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        var s = InventoryViews.of(e.getScreen());
        if (s == null) return;
        pressed = -1;
        var b = layout(s);
        double mx = e.getMouseX(), my = e.getMouseY();
        if (b == null || !b.contains(mx, my)) return;
        e.setCanceled(true);
        pressed = e.getButton();
        if (!s.getMenu().getCarried().isEmpty()) return;
        scroll = b.clamp(scroll, shown.size());
        int filter = b.filter(mx, my);
        if (b.search(mx, my) && search != null) {
            s.setFocused(search);
            if (b.clear(mx, my) || pressed == 1) {
                marked = false;
                filters.clear();
                if (search.getValue().isEmpty()) changed();
                else search.setValue("");
            } else search.mouseClicked(mx, my, pressed);
        } else if (filter >= 0) {
            Minecraft.getInstance().getNarrator().sayNow(filters.toggle(filter));
            changed();
        } else if (b.star(mx, my)) {
            marked = !marked;
            changed();
        } else {
            if (search != null && search.isFocused()) s.setFocused(null);
            if (b.button(mx, my)) {
                PacketDistributor.sendToServer(new NearbyStorage.Deposit());
                return;
            }
            int cell = b.cell(mx, my), idx = scroll * b.columns() + cell;
            if (cell >= 0 && idx < shown.size()) {
                var item = shown.get(idx).thing;
                int count = Screen.hasShiftDown() ? 1 : item.stack().getMaxStackSize();
                PacketDistributor.sendToServer(new NearbyStorage.Take(item.id(), count));
            }
        }
    }

    static void onScroll(ScreenEvent.MouseScrolled.Pre e) {
        var s = InventoryViews.of(e.getScreen());
        if (s == null) return;
        var b = layout(s);
        if (b == null || !b.contains(e.getMouseX(), e.getMouseY())) return;
        scroll = b.clamp(scroll - (int) Math.signum(e.getScrollDeltaY()), shown.size());
        e.setCanceled(true);
    }

    private static boolean active() { return marked || filters.active(); }

    private static void changed() {
        scroll = 0;
        found = List.of();
        refilter();
    }

    /** Drop cached search words on reload, including localized names and tooltips. */
    private static void rebuild() {
        stock = contents.entrySet().stream()
                .sorted(Map.Entry.<ResourceLocation, Long>comparingByValue().reversed())
                .map(entry -> new ItemStack(BuiltInRegistries.ITEM.get(entry.getKey())))
                .filter(stack -> !stack.isEmpty()).map(ItemThing::of).map(Catalogue::words).toList();
        refilter();
    }

    private static void refilter() {
        edition = marked ? Jotter.edition() : 0;
        scan = filters.scan(stock, marked);
        shown = scan.found(Util.getNanos() + 1_000_000L);
        if (shown.isEmpty() || !active()) found = List.of();
        requests.edited(!active());
    }

    static void find() { find(false); }

    private static void find(boolean refresh) {
        if (!active() || shown.isEmpty()) {
            found = List.of();
            return;
        }
        var ids = shown.stream().limit(256).map(entry -> entry.thing.id()).toList();
        PacketDistributor.sendToServer(new NearbyStorage.Find(ids, refresh));
    }

    static String compact(long n) {
        if (n < 1000) return Long.toString(n);
        if (n < 10_000) return String.format(Locale.ROOT, "%.1fk", n / 1000.0);
        if (n < 1_000_000) return (n / 1000) + "k";
        return (n / 1_000_000) + "M";
    }

    // ---- Highlights in the world ------------------------------------------------------------------------------

    static void onLevel(RenderLevelStageEvent e) {
        if (!InventoryTab.NEARBY.expanded() || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || found.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        boolean open = InventoryViews.of(mc.screen) != null;
        if (!open && System.currentTimeMillis() > foundUntil) {
            found = List.of();
            return;
        }
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float pulse = 0.65f + 0.35f * Mth.sin((System.currentTimeMillis() % 1200) / 1200f * Mth.TWO_PI);
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        for (BlockPos p : found) {
            LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), new AABB(p).inflate(0.004),
                    0.75f, 0.89f, 1.0f, pulse);
        }
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }
}
