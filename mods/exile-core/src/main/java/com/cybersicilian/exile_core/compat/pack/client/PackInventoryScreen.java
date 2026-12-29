package com.cybersicilian.exile_core.compat.pack.client;

import static com.cybersicilian.exile_core.inventory.InventoryLayout.*;

import com.cybersicilian.exile_core.compat.pack.PackInventoryMenu;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.BodySlots;
import com.cybersicilian.exile_core.inventory.HandGrid;
import com.cybersicilian.exile_core.inventory.client.InventoryControls;
import com.cybersicilian.exile_core.ledger.client.LedgerButton;
import com.cybersicilian.exile_core.mixin.SlotPositionAccess;
import com.cybersicilian.exile_core.ui.client.BlockedSlot;
import com.cybersicilian.exile_core.ui.client.KitButton;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.vanity.VanityLayout;
import com.cybersicilian.exile_core.vanity.client.VanityClient;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;

/**
 * The inventory when a Sophisticated backpack is worn ({@link PackInventoryMenu}): the backpack's own screen, in the
 * order of Exile's inventory, the body first, then what you carry.
 *
 * <ul>
 *   <li>Top, the body ({@link #BAND}): armour, the player, your own 3x3 grid, its arrow and result, the Ledger's button over it, the offhand, centred
 *       over your rows (so a wide, 12-column backpack keeps it in line), and left of it the accessories, in one frame
 *       of Sophisticated's upgrade-column kind, four places to a column, each with its eye in a gutter on its left.
 *       Right of the panel, the vanity strip beside the armour rows, each look with its dye ({@link #looks}); the
 *       band's height holds four rows, Sophisticated's settings tabs start below it, so the cape's pair sits in the
 *       band's free row, under the arrow and the result.
 *   <li>Under a brass rule, the backpack as Sophisticated has it: its title line (sort, search), its storage, its
 *       settings tabs, and on the left its upgrade column.
 *   <li>Your open rows and the hotbar; the panel closes up over the rows not open ({@link #cut}), and the head line says
 *       how they open. The sort control stands where Sophisticated writes "Inventory", at the head of the
 *       rows it sorts; Sophisticated's transfer buttons stay at the line's right end.
 * </ul>
 *
 * <p>Sophisticated lays everything out from {@code topPos}, so the band is added above it: {@code topPos} is the
 * backpack's top, {@code topPos - BAND} the screen's, the panel is drawn over both, and {@link #init} centres the two
 * together. Sophisticated counts its storage rows from {@code imageHeight}, so that stays whole and {@link #getYSize} is
 * what shows. What pins to the inventory's top asks {@code InventoryViews.top}. Sophisticated works out how many storage
 * rows fit from the window's height; {@code StorageScreenBandMixin} takes the band off that height first. Grid cells and
 * accessory places you don't have yet are blocked out ({@link BlockedSlot}) and say how they open when you point at them.
 */
public final class PackInventoryScreen extends BackpackScreen {
    /** The body's band above the backpack's top: the panel's edge, four armour rows, the rule. */
    public static final int BAND = 86;
    /**
     * The accessory frame, in the manner of Sophisticated's upgrade frame (left edge -21, slots at -15, right edge 5,
     * tucked under the panel): its slots' x, its inset from the frame's edge, and the eye gutter left of each place.
     */
    private static final int FRAME_RIGHT = 5, FRAME_INSET = 6, PLACE_X = -15, GUTTER = InventoryControls.GUTTER;
    /** One column of places to the next: a place and its gutter. */
    private static final int PITCH = SLOT + GUTTER;
    private static final ResourceLocation ARROW = ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png");

    /** Sophisticated's line over your rows: from its label's y to the first row's wells. */
    private static final int LABEL_TO_WELLS = 11;
    /** The cut the screen was last laid out with. */
    private int laidCut;

    private KitButton clearGrid;

    public PackInventoryScreen(PackInventoryMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    /** Sophisticated's own controls stay; the inventory's join them ({@link InventoryControls}). */
    @Override
    protected void init() {
        laidCut = cut();
        int taller = BAND + laidCut;   // centres the band and what shows of the backpack together: Sophisticated lays out from topPos
        height += taller;
        try {
            super.init();
        } finally {
            height -= taller;
        }
        addRenderableWidget(InventoryControls.sort(leftPos + inventoryLabelX, topPos + inventoryLabelY - 2));
        addRenderableWidget(new LedgerButton(leftPos + bandX() + LEDGER_X, topPos + bandY() - CRAFT_Y + LEDGER_Y));
        PackInventoryMenu m = pack();
        clearGrid = addRenderableWidget(InventoryControls.clearGrid(leftPos + bandX() + CRAFT_X + HandGrid.SIZE * SLOT + 1 + InventoryControls.UNDER_ARROW,
                topPos + bandY() + (HandGrid.SIZE - 1) * SLOT + 3, m, m));
    }

    /** Your own main rows not open yet. */
    private int closedRows() {
        int own = getMenu().getNumberOfStorageInventorySlots(), closed = 0;
        for (int r = 0; r < OWN_ROWS; r++) if (!getMenu().getSlot(own + r * 9).isActive()) closed++;
        return closed;
    }

    /** Pixels your closed rows take off the panel. Called from the super constructor too, so never through a field. */
    public int cut() { return closedRows() * SLOT; }

    /** What shows of Sophisticated's panel. */
    @Override
    public int getYSize() { return imageHeight - cut(); }

    /** A pocket perk opened a row: the panel grows. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (laidCut != cut()) resize(minecraft, width, height);
    }

    /** Sophisticated's rows, moved up over the closed ones (the top ones; those go off the screen). */
    @Override
    protected void updatePlayerSlotsPositions() {
        super.updatePlayerSlotsPositions();
        int own = getMenu().getNumberOfStorageInventorySlots(), cut = cut();
        for (int i = own; i < own + 36; i++) {
            Slot slot = getMenu().getSlot(i);
            if (slot.isActive()) place(slot, slot.x, slot.y - cut);
            else place(slot, OFF_SCREEN, slot.y);
        }
    }

    private static final int OFF_SCREEN = -2000;

    /** Called from the super constructor too, so never through a field. */
    private PackInventoryMenu pack() { return (PackInventoryMenu) getMenu(); }

    /** The band's left edge: Exile's layout is 176 wide, centred over your rows like Sophisticated centres them. */
    private int bandX() { return inventoryLabelX - 8; }

    /** The first armour slot's y, in the band above the backpack's top. */
    private int bandY() { return 8 - BAND; }

    /** The top of the accessory frame, beside the band. */
    private int railTop() { return 2 - BAND; }

    /** Accessory places a rail column holds: as many as fit beside the band (four), more columns further left. */
    private static int perColumn() { return (BAND - 12) / SLOT; }

    /** A rail frame's height above its 6 px foot, holding {@code shown} places (as Sophisticated's upgrade frame). */
    private static int railBody(int shown) { return 4 + shown * SLOT; }

    private int railColumns() { return (pack().column().size() + perColumn() - 1) / perColumn(); }

    private int railX(int n) { return PLACE_X - (n / perColumn()) * PITCH; }

    /** The accessory frame's left edge: past the last column's gutter. */
    private int frameLeft() { return PLACE_X - (railColumns() - 1) * PITCH - GUTTER - FRAME_INSET; }

    private int railY(int n) { return railTop() + 6 + (n % perColumn()) * SLOT; }

    @Override
    protected void updateExtraSlotsPositions() {
        PackInventoryMenu m = pack();
        List<Slot> body = m.getExtraSlots();
        int x = bandX(), y = bandY();
        place(body.get(0), x + RESULT_X, y + SLOT);
        for (int i = 0; i < HandGrid.SIZE * HandGrid.SIZE; i++) {
            place(body.get(PackInventoryMenu.CELLS + i), x + CRAFT_X + (i % HandGrid.SIZE) * SLOT, y + (i / HandGrid.SIZE) * SLOT);
        }
        for (int k = 0; k < BodySlots.ARMOUR_SLOTS; k++) place(body.get(PackInventoryMenu.ARMOUR + k), x + ARMOR_X, y + k * SLOT);
        place(body.get(PackInventoryMenu.OFFHAND), x + OFFHAND_X, y + 3 * SLOT);
        for (int k = 0; k < m.accessories(); k++) {
            int n = m.placeOf(k);
            place(body.get(PackInventoryMenu.ACCESSORIES + k), railX(n), railY(n));
        }
        VanityLayout looks = looks();
        for (Slot s : m.vanity()) place(s, looks.x(s), looks.y(s));
    }

    /** The vanity: the body places, those beside them and their dyes in a strip right of the panel, the cape's pair under the arrow and result. */
    private VanityLayout looks() {
        VanityLayout strip = VanityLayout.strip(imageWidth, bandY());
        int cape = bandX() + RESULT_X - SLOT;
        return new VanityLayout(strip.placeX(), strip.dyeX(), strip.top(), cape, cape + SLOT, bandY() + 3 * SLOT, strip.sideX(),
                strip.sideDyeX());
    }

    /** The vanity strip right of the panel, in screen pixels: the four body rows, the band's height. */
    public Rect2i strip() {
        return VanityClient.stripArea(leftPos + imageWidth, topPos + bandY(), BodySlots.ARMOUR_SLOTS);
    }

    private static void place(Slot slot, int x, int y) {
        ((SlotPositionAccess) slot).exile$setX(x);
        ((SlotPositionAccess) slot).exile$setY(y);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        VanityClient.strip(g, leftPos + imageWidth, topPos + bandY(), BodySlots.ARMOUR_SLOTS);   // under the panel's edge
        super.renderBg(g, partial, mouseX, mouseY);
        int x = leftPos, y = topPos, bx = x + bandX(), band = y + bandY();
        List<AccessorySlots.Place> column = pack().column();
        if (!column.isEmpty()) frame(g, x + frameLeft(), y + railTop(), FRAME_RIGHT - frameLeft(), railBody(Math.min(perColumn(), column.size())));
        DuskArt.rule(g, x + 7, y - 2, imageWidth - 14);   // over the backpack
        GuiHelper.renderSlotsBackground(g, bx + ARMOR_X - 1, band - 1, 1, BodySlots.ARMOUR_SLOTS);
        GuiHelper.renderSlotsBackground(g, bx + OFFHAND_X - 1, band + 3 * SLOT - 1, 1, 1);
        if (pack().handResult().isActive()) {
            GuiHelper.renderSlotsBackground(g, bx + CRAFT_X - 1, band - 1, HandGrid.SIZE, HandGrid.SIZE);
            GuiHelper.renderSlotsBackground(g, bx + RESULT_X - 1, band + SLOT - 1, 1, 1);
            int arrowX = bx + CRAFT_X + HandGrid.SIZE * SLOT + 1;
            g.blit(ARROW, arrowX, band + SLOT + 2, 135, 29, 16, 13);
            InventoryControls.workArrow(g, arrowX, band + SLOT + 2, pack());
        } else InventoryControls.lockedGrid(g, font, x, y, pack());
        g.blit(VanityClient.KIT, bx + 25, band - 1, 25, 7, 51, 72);   // the alcove the player stands in
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, bx + 26, band - 1, bx + 75, band + 4 * SLOT - 1, 30,
                0.0625F, mouseX, mouseY, minecraft.player);
        blocked((px, py, why) -> BlockedSlot.draw(g, x + px, y + py));
    }

    /** The upgrade frame's left part, the column {@link #FRAME_STRETCH} that is the same all the way down, its right part. */
    private static final int FRAME_STRETCH = 11;

    /**
     * Sophisticated's upgrade frame at any width: its top (26 wide in the texture), its body to {@code body} (25 wide),
     * its 6 px foot, each row's middle stretched from one column of the texture.
     */
    private static void frame(GuiGraphics g, int x, int y, int w, int body) {
        frameRow(g, x, y, w, 4, 0, 26);
        frameRow(g, x, y + 4, w - 1, body - 4, 4, 25);
        frameRow(g, x, y + body, w - 1, 6, 198, 25);
    }

    private static void frameRow(GuiGraphics g, int x, int y, int w, int h, int v, int texW) {
        int right = texW - FRAME_STRETCH - 1;
        g.blit(GuiHelper.GUI_CONTROLS, x, y, 0, v, FRAME_STRETCH, h, 256, 256);
        g.blit(GuiHelper.GUI_CONTROLS, x + FRAME_STRETCH, y, w - FRAME_STRETCH - right, h, FRAME_STRETCH, v, 1, h, 256, 256);
        g.blit(GuiHelper.GUI_CONTROLS, x + w - right, y, FRAME_STRETCH + 1, v, right, h, 256, 256);
    }

    /**
     * Sophisticated's panel, drawn from the band's top so the body and the backpack are one piece, and closed up over
     * your closed rows: all above them, then all below them moved up.
     */
    @Override
    public void drawInventoryBg(GuiGraphics g, int x, int y, ResourceLocation texture) {
        int top = topPos - BAND, cut = cut(), seam = topPos + inventoryLabelY + LABEL_TO_WELLS, bottom = topPos + getYSize();
        imageHeight += BAND;
        try {
            g.enableScissor(leftPos, top, leftPos + imageWidth, seam);
            super.drawInventoryBg(g, leftPos, top, texture);
            g.disableScissor();
            g.enableScissor(leftPos, seam, leftPos + imageWidth, bottom);
            super.drawInventoryBg(g, leftPos, top - cut, texture);
            g.disableScissor();
        } finally {
            imageHeight -= BAND;
        }
    }

    /** The storage's wells, from where the backpack is: Sophisticated works its top out again from the window's height. */
    @Override
    protected void drawSlotBg(GuiGraphics g, int x, int y, int visibleSlotsCount) {
        super.drawSlotBg(g, leftPos, topPos, visibleSlotsCount);
    }

    /** Sophisticated's labels, less "Inventory": the sort control stands there. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        int labelY = inventoryLabelY;
        inventoryLabelY = -10_000;
        try {
            super.renderLabels(g, mouseX, mouseY);
        } finally {
            inventoryLabelY = labelY;
        }
    }

    @Override
    protected void renderSlot(GuiGraphics g, Slot slot) {
        super.renderSlot(g, slot);
        InventoryControls.workVeil(g, slot, pack());
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        List<Component> working = InventoryControls.workTooltip(hoveredSlot, menu.getCarried(), pack(),
                this::getTooltipFromContainerItem);
        if (working != null) g.renderComponentTooltip(font, working, mouseX, mouseY);
        else super.renderTooltip(g, mouseX, mouseY);
    }

    /** What's blocked now, and why: grid cells past your ring, the closed accessory places. */
    private void blocked(Place each) {
        PackInventoryMenu m = pack();
        if (m.handResult().isActive()) {
            for (Slot cell : m.handCells()) {
                if (!cell.isActive()) each.at(cell.x, cell.y, "exile_core.recipes.fill.ring");
            }
        }
        List<AccessorySlots.Place> column = m.column();
        for (int n = 0; n < column.size(); n++) {
            if (!column.get(n).open()) each.at(railX(n), railY(n), "exile_core.inventory.accessory_closed");
        }
        for (Slot s : menu.slots) {
            EquipmentSlot bare = BodySlots.bare(s);
            if (bare != null) each.at(s.x, s.y, BlockedSlot.BARE + bare.getName());
        }
    }

    @FunctionalInterface
    private interface Place {
        void at(int x, int y, String why);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        clearGrid.visible = pack().handResult().isActive();
        super.render(g, mouseX, mouseY, partial);
        blocked((x, y, why) -> {
            if (BlockedSlot.bare(why)) BlockedSlot.strike(g, leftPos + x, topPos + y);
        });
        if (menu.getCarried().isEmpty() && InventoryControls.overLockedGrid(pack(), mouseX - leftPos, mouseY - topPos)) {
            g.renderComponentTooltip(font, InventoryControls.gridHint(), mouseX, mouseY);
            return;
        }
        Component why = menu.getCarried().isEmpty() ? blockedAt(mouseX - leftPos, mouseY - topPos) : null;
        if (why != null) g.renderTooltip(font, why, mouseX, mouseY);
    }

    @Nullable
    private Component blockedAt(double px, double py) {
        String[] found = new String[1];
        blocked((bx, by, why) -> {
            if (found[0] == null && BlockedSlot.over(bx, by, px, py)) found[0] = why;
        });
        // the head line, between the sort control and Sophisticated's transfer buttons
        boolean head = px >= inventoryLabelX + SLOT && px < inventoryLabelX + 7 * SLOT
                && py >= inventoryLabelY - 2 && py < inventoryLabelY + LABEL_TO_WELLS - 1;
        if (found[0] == null && head && closedRows() > 0) found[0] = "exile_core.inventory.own_rows";
        return found[0] == null ? null : Component.translatable(found[0]);
    }

    /** The body's band above the backpack's top, in screen pixels. */
    public Rect2i band() { return new Rect2i(leftPos, topPos - BAND, imageWidth, BAND); }

    /** The accessory rail left of the band, in screen pixels; null with no accessories. */
    @Nullable
    public Rect2i rail() {
        if (railColumns() == 0) return null;
        return new Rect2i(leftPos + frameLeft(), topPos + railTop(), -frameLeft(), railBody(Math.min(perColumn(), pack().column().size())) + 6);
    }

    /** Where the inventory starts on the left: the accessory rail, or the panel with none. */
    public int left() { return railColumns() == 0 ? leftPos : leftPos + frameLeft(); }

    /** The band, the accessory rail and the vanity strip count as inside the screen. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        int mx = (int) Math.floor(mouseX), my = (int) Math.floor(mouseY);
        Rect2i rail = rail();
        boolean inside = band().contains(mx, my) || strip().contains(mx, my) || rail != null && rail.contains(mx, my);
        // vanilla measures down from top by the whole height: less the cut, the panel ends where it shows
        return !inside && super.hasClickedOutside(mouseX, mouseY, left, top - cut(), button);
    }
}
