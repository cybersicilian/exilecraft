package com.cybersicilian.exile_core.storage.nearby.client;

import com.cybersicilian.exile_core.inventory.CarriedSlots;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
    static final int W = 104, CELL = 18, COLS = 5, ROWS = 6;
    static final int EDGE = DuskArt.opaque(Dusk.SLOT_EDGE), SHADE = DuskArt.opaque(Dusk.SLOT), INK = DuskArt.opaque(Dusk.TEXT), FADED = DuskArt.opaque(Dusk.MUTED);
    /** The dusk look's small pieces (tools/gui/dusk_textures.py). */
    static final ResourceLocation SHEET = sprite("sheet"), SLOT = sprite("slot"), SLOT_HOVER = sprite("slot_hover"),
            BUTTON = sprite("button"), BUTTON_HOVER = sprite("button_hover");

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "dusk/" + name);
    }
    static final long LINGER_MS = 8000;

    static Map<ResourceLocation, Long> contents = Map.of();
    static List<ItemStack> shown = List.of();
    static List<BlockPos> found = List.of();
    static long foundUntil;
    static EditBox search;
    static String lastQuery = "";
    /** The reach the server last reported; the stump's Act 0 reach until then. */
    static int reach = 4;
    static int scroll;
    private static NearbySnapshot snapshot = NearbySnapshot.EMPTY;
    private static NearbyRequests requests = new NearbyRequests();

    private NearbyPanel() {}

    /** What the stockpiles and containers within reach held when last asked. */
    public static Map<ResourceLocation, Long> contents() { return contents; }

    /** Send just after Open, without waiting for the server to return the menu. No inventory edits. */
    public static void prefetch() {
        PacketDistributor.sendToServer(new NearbyStorage.Look());
        requests.prefetched(Util.getMillis());
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            snapshot = NearbySnapshot.EMPTY;
            requests = new NearbyRequests();
            contents = Map.of();
            shown = List.of();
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
            refilter();
            if (shown.isEmpty()) found = List.of();
        };
        NearbyStorage.onFound = f -> {
            if (lastQuery.isBlank() || shown.isEmpty()) return;
            found = f.at();
            foundUntil = search == null ? System.currentTimeMillis() + LINGER_MS : Long.MAX_VALUE;
        };
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onInit);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onRender);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onClick);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onScroll);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onKey);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onClose);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onTick);
        NeoForge.EVENT_BUS.addListener(NearbyPanel::onLevel);
    }

    static int left(AbstractContainerScreen<?> s) { return InventoryViews.right(s) + 3; }

    static int top(AbstractContainerScreen<?> s) { return InventoryViews.top(s) + 2; }

    static int height(AbstractContainerScreen<?> s) { return s.getGuiTop() + s.getYSize() - InventoryViews.top(s) - 4; }

    /** Where the inventory ends on the right: past the sheet when there is one, else past the view. */
    public static int right(AbstractContainerScreen<?> s) {
        return InventoryViews.of(s) != null && fits(s) ? left(s) + W : InventoryViews.right(s);
    }

    static boolean fits(AbstractContainerScreen<?> s) { return left(s) + W <= s.width; }

    // ---- Events ----------------------------------------------------------------------------------------------

    static void onInit(ScreenEvent.Init.Post e) {
        AbstractContainerScreen<?> s = InventoryViews.of(e.getScreen());
        if (s == null) return;
        Font font = Minecraft.getInstance().font;
        search = new EditBox(font, left(s) + 6, top(s) + 18, W - 12, 10, Component.translatable("exile_core.nearby.search"));
        search.setBordered(false);
        search.setTextColor(INK);
        search.setTextColorUneditable(FADED);
        search.setMaxLength(40);
        search.setHint(Component.translatable("exile_core.nearby.search_hint").withStyle(ChatFormatting.ITALIC));
        search.setValue(lastQuery);
        search.setResponder(q -> {
            lastQuery = q;
            scroll = 0;
            refilter();
            requests.edited(q.isBlank());
            if (q.isBlank() || shown.isEmpty()) found = List.of();
        });
        search.visible = fits(s);
        e.addListener(search);
        if (requests.needsLook(Util.getMillis(), s.getMenu() instanceof CarriedSlots)) {
            PacketDistributor.sendToServer(new NearbyStorage.Look());
        }
    }

    static void onTick(ClientTickEvent.Post e) {
        if (InventoryViews.of(Minecraft.getInstance().screen) == null) return;
        boolean refresh = requests.refreshDue();
        if (requests.findDue(refresh) && !lastQuery.isBlank() && !shown.isEmpty()) find(refresh);
        else if (refresh) PacketDistributor.sendToServer(new NearbyStorage.Look(true));
    }

    static void onClose(ScreenEvent.Closing e) {
        if (InventoryViews.of(e.getScreen()) != null) {
            if (requests.flush() && Minecraft.getInstance().getConnection() != null) find();
            if (!found.isEmpty()) foundUntil = System.currentTimeMillis() + LINGER_MS;
            search = null;
        }
    }

    /** Typing in the search box must not close the inventory or swap hotbar slots. */
    static void onKey(ScreenEvent.KeyPressed.Pre e) {
        if (InventoryViews.of(e.getScreen()) == null || search == null || !search.isFocused()) return;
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
        if (search != null) search.visible = fits(s);
        if (!fits(s)) return;
        GuiGraphics g = e.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int x = left(s), y = top(s), h = height(s);
        g.pose().pushPose();
        g.pose().translate(0, 0, 100);
        g.fill(x + 1, y + 1, x + W + 1, y + h + 1, 0x40000000);   // shadow
        g.blitSprite(SHEET, x, y, W, h);
        g.drawString(font, Component.translatable("exile_core.nearby.title", reach), x + 6, y + 7, INK, false);
        g.fill(x + 5, y + 16, x + W - 5, y + 29, SHADE);
        g.fill(x + 5, y + 28, x + W - 5, y + 29, EDGE);
        g.pose().popPose();
        if (search != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 101);
            search.render(g, e.getMouseX(), e.getMouseY(), e.getPartialTick());
            g.pose().popPose();
        }

        int gx = x + (W - COLS * CELL) / 2, gy = y + 33;
        ItemStack hovered = ItemStack.EMPTY;
        g.pose().pushPose();
        g.pose().translate(0, 0, 100);
        if (shown.isEmpty()) {
            Component none = Component.translatable(contents.isEmpty() ? "exile_core.nearby.empty" : "exile_core.nearby.no_match");
            int ly = gy + 4;
            for (var line : font.split(none, W - 12)) {
                g.drawString(font, line, x + 6, ly, FADED, false);
                ly += font.lineHeight;
            }
        }
        for (int i = 0; i < COLS * ROWS; i++) {
            int idx = scroll * COLS + i;
            if (idx >= shown.size()) break;
            int cx = gx + (i % COLS) * CELL, cy = gy + (i / COLS) * CELL;
            ItemStack st = shown.get(idx);
            boolean over = e.getMouseX() >= cx && e.getMouseX() < cx + CELL && e.getMouseY() >= cy && e.getMouseY() < cy + CELL;
            g.blitSprite(over ? SLOT_HOVER : SLOT, cx, cy, CELL, CELL);
            g.renderItem(st, cx + 1, cy + 1);
            String n = compact(contents.getOrDefault(BuiltInRegistries.ITEM.getKey(st.getItem()), 0L));
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawString(font, n, cx + CELL - 1 - font.width(n), cy + CELL - 9, 0xFFFFFFFF, true);
            g.pose().popPose();
            if (over) hovered = st;
        }
        int rowsTotal = (shown.size() + COLS - 1) / COLS;
        if (rowsTotal > ROWS) {
            int trackY = gy, trackH = ROWS * CELL - 1;
            int knobH = Math.max(6, trackH * ROWS / rowsTotal);
            int knobY = trackY + (trackH - knobH) * scroll / Math.max(1, rowsTotal - ROWS);
            g.fill(x + W - 4, trackY, x + W - 2, trackY + trackH, EDGE);
            g.fill(x + W - 4, knobY, x + W - 2, knobY + knobH, DuskArt.opaque(Dusk.GILT_DIM));
        }

        // Stack to nearby.
        int bx = x + 6, by = y + h - 18, bw = W - 12;
        boolean overButton = e.getMouseX() >= bx && e.getMouseX() < bx + bw && e.getMouseY() >= by && e.getMouseY() < by + 13;
        g.blitSprite(overButton ? BUTTON_HOVER : BUTTON, bx, by, bw, 13);
        Component label = Component.translatable("exile_core.nearby.stack");
        g.drawString(font, label, bx + (bw - font.width(label)) / 2, by + 3, INK, false);
        g.pose().popPose();

        if (!hovered.isEmpty()) {
            List<Component> tip = new ArrayList<>(Screen.getTooltipFromItem(mc, hovered));
            tip.add(Component.translatable("exile_core.nearby.take_tip").withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(font, tip, e.getMouseX(), e.getMouseY());
        } else if (overButton) {
            g.renderComponentTooltip(font, List.of(Component.translatable("exile_core.nearby.stack_tip")), e.getMouseX(), e.getMouseY());
        }
    }

    static void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        AbstractContainerScreen<?> s = InventoryViews.of(e.getScreen());
        if (s == null || !fits(s)) return;
        double mx = e.getMouseX(), my = e.getMouseY();
        int x = left(s), y = top(s), h = height(s);
        if (mx < x || mx >= x + W || my < y || my >= y + h) return;
        if (search != null && search.isMouseOver(mx, my)) return;   // let the screen focus the box
        if (search != null) search.setFocused(false);
        int bx = x + 6, by = y + h - 18;
        if (mx >= bx && mx < x + W - 6 && my >= by && my < by + 13) {
            PacketDistributor.sendToServer(new NearbyStorage.Deposit());
        } else {
            int gx = x + (W - COLS * CELL) / 2, gy = y + 33;
            int col = (int) Math.floor((mx - gx) / CELL), row = (int) Math.floor((my - gy) / CELL);
            int idx = (scroll + row) * COLS + col;
            if (col >= 0 && col < COLS && row >= 0 && row < ROWS && idx < shown.size()) {
                ItemStack st = shown.get(idx);
                int count = Screen.hasShiftDown() ? 1 : st.getMaxStackSize();
                PacketDistributor.sendToServer(new NearbyStorage.Take(BuiltInRegistries.ITEM.getKey(st.getItem()), count));
            }
        }
        e.setCanceled(true);   // a click on the sheet never reaches the slots under it
    }

    static void onScroll(ScreenEvent.MouseScrolled.Pre e) {
        AbstractContainerScreen<?> s = InventoryViews.of(e.getScreen());
        if (s == null || !fits(s)) return;
        int x = left(s), y = top(s);
        if (e.getMouseX() < x || e.getMouseX() >= x + W || e.getMouseY() < y || e.getMouseY() >= y + height(s)) return;
        int rowsTotal = (shown.size() + COLS - 1) / COLS;
        scroll = Mth.clamp(scroll - (int) Math.signum(e.getScrollDeltaY()), 0, Math.max(0, rowsTotal - ROWS));
        e.setCanceled(true);
    }

    // ---- Search ----------------------------------------------------------------------------------------------

    static void refilter() {
        String q = lastQuery.trim().toLowerCase(Locale.ROOT);
        List<ItemStack> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Long> en : contents.entrySet()) {
            Item item = BuiltInRegistries.ITEM.get(en.getKey());
            if (item == Items.AIR) continue;
            ItemStack st = new ItemStack(item);
            if (q.isEmpty() || st.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)
                    || en.getKey().getPath().contains(q.replace(' ', '_'))) out.add(st);
        }
        out.sort((a, b) -> Long.compare(contents.getOrDefault(BuiltInRegistries.ITEM.getKey(b.getItem()), 0L),
                contents.getOrDefault(BuiltInRegistries.ITEM.getKey(a.getItem()), 0L)));
        shown = out;
        int rowsTotal = (shown.size() + COLS - 1) / COLS;
        scroll = Mth.clamp(scroll, 0, Math.max(0, rowsTotal - ROWS));
    }

    static void find() { find(false); }

    private static void find(boolean refresh) {
        if (lastQuery.isBlank()) {
            found = List.of();
            return;
        }
        List<ResourceLocation> ids = new ArrayList<>();
        for (ItemStack st : shown) ids.add(BuiltInRegistries.ITEM.getKey(st.getItem()));
        if (ids.isEmpty()) found = List.of();
        else PacketDistributor.sendToServer(new NearbyStorage.Find(ids, refresh));
    }

    static String compact(long n) {
        if (n < 1000) return Long.toString(n);
        if (n < 10_000) return String.format(Locale.ROOT, "%.1fk", n / 1000.0);
        if (n < 1_000_000) return (n / 1000) + "k";
        return (n / 1_000_000) + "M";
    }

    // ---- Highlights in the world ------------------------------------------------------------------------------

    static void onLevel(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || found.isEmpty()) return;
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
