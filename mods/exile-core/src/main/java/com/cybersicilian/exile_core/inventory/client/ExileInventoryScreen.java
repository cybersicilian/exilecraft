package com.cybersicilian.exile_core.inventory.client;

import static com.cybersicilian.exile_core.inventory.InventoryLayout.*;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.inventory.InventoryRows;
import com.cybersicilian.exile_core.inventory.PackRows;
import com.cybersicilian.exile_core.ledger.client.LedgerButton;
import com.cybersicilian.exile_core.inventory.BodySlots;
import com.cybersicilian.exile_core.mixin.SlotPositionAccess;
import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.ui.client.BlockedSlot;
import com.cybersicilian.exile_core.ui.client.KitButton;
import com.cybersicilian.exile_core.vanity.VanityLayout;
import com.cybersicilian.exile_core.vanity.client.VanityClient;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The inventory ({@link ExileInventoryMenu}): armour, the player and your own 3x3 grid on top, then every slot you can
 * carry, the worn pack's rows above your own; the accessory column on the left. The panel is as tall as the rows you have
 * ({@link InventoryRows}) and grows with pockets and packs; pointing at the head line says how more open. Grid cells and
 * accessory places you don't have yet, and the rest of a pack's part-filled row, stay in place, blocked out ({@link
 * BlockedSlot}), and say how they open when you point at them. The inventory's controls ({@link InventoryControls}):
 * sort at the head of your rows, return the grid under the arrow, and the work on the result (the arrow fills, the result waits faded); each accessory's eye stands in the column's gutter.
 * The Ledger's button ({@link LedgerButton}) stands over the result. Right of the panel, the vanity strip ({@link VanityClient#strip}): each look beside its armour row with its dye, the cape's pair below.
 */
public final class ExileInventoryScreen extends AbstractContainerScreen<ExileInventoryMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/gui/container/inventory.png");
    /** The column's pieces in the texture, right of the panel: its top, one slot's band, its bottom. */
    /** The column's pieces are 32 wide plus the eye gutter; a place sits that far in from the piece's left. */
    private static final int COLUMN_U = 176, COLUMN_W = 32 + InventoryControls.GUTTER, CAP = COLUMN_CAP,
            COLUMN_INSET = 8 + InventoryControls.GUTTER;
    /** The arrow between your grid and its result, in the texture (dusk_textures.py draws it there). */
    private static final int ARROW_X = 134, ARROW_Y = 28;

    /** The texture's pieces, a slot's well one pixel over its item: the body, pack rows, head line, own rows, hotbar and foot. */
    private static final int PACK_V = PACK_Y - 1, HEAD_V = PACK_V + PACK_ROWS * SLOT, OWN_V = OWN_Y - 1, FOOT_V = OWN_V + OWN_ROWS * SLOT;
    private InventoryRows rows = InventoryRows.FULL;

    private KitButton clearGrid;

    public ExileInventoryScreen(ExileInventoryMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    private int columns() { return rows.columns(menu.column().size()); }

    /** The x of the accessory column furthest left. */
    private int lastColumnX() { return rows.columnX(menu.column().size() - 1); }

    private InventoryRows rowsNow() { return InventoryRows.of(menu.packSize(), InventoryLock.shownRows(minecraft.player)); }

    /** Closes the panel up over the rows that are not open, then lays the rest out from its height. */
    @Override
    protected void init() {
        rows = rowsNow();
        imageHeight = rows.height();
        placeSlots();
        super.init();
        int extra = columns() == 0 ? 0 : COLUMN_INSET - lastColumnX();
        leftPos = (width - imageWidth - extra - VanityLayout.STRIP_WIDTH) / 2 + extra;   // the column, panel and strip, centred together
        addRenderableWidget(InventoryControls.sort(leftPos + LEFT, topPos + rows.headY()));
        addRenderableWidget(new LedgerButton(leftPos + LEDGER_X, topPos + LEDGER_Y));
        clearGrid = addRenderableWidget(InventoryControls.clearGrid(leftPos + ARROW_X + InventoryControls.UNDER_ARROW,
                topPos + CRAFT_Y + (CRAFT_SIZE - 1) * SLOT + 3, menu, menu));
    }

    private void placeSlots() {
        for (int i = 9; i < 36; i++) y(ExileInventoryMenu.OWN + i - 9, rows.ownY(i));
        for (int c = 0; c < 9; c++) y(ExileInventoryMenu.HOTBAR + c, rows.hotbarY());
        for (int i = 0; i < PackRows.MAX; i++) y(ExileInventoryMenu.PACK + i, rows.packY(i));
        for (int k = 0; k < menu.accessories(); k++) {
            int n = menu.placeOf(k);
            ((SlotPositionAccess) menu.getSlot(ExileInventoryMenu.ACCESSORIES + k)).exile$setX(rows.columnX(n));
            y(ExileInventoryMenu.ACCESSORIES + k, rows.columnY(n));
        }
    }

    private void y(int slot, int y) { ((SlotPositionAccess) menu.getSlot(slot)).exile$setY(y); }

    /** A pack put on or off, or a pocket perk: the panel grows or closes up. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (!rows.equals(rowsNow())) rebuildWidgets();
    }

    /** No labels: the grid, the rows and the column say what they are. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    /** What's blocked now, and why: each blocked place's slot position and its hover text's key. */
    private record Blocked(int x, int y, String why) {}
    private final List<Blocked> layout = new ArrayList<>();
    private InventoryRows layoutRows;
    private int layoutPack, layoutRing;

    private void blocked(Place each) {
        if (layoutRows != rows || layoutPack != menu.packSize() || layoutRing != menu.handRing()) {
            layout.clear();
            layoutRows = rows;
            layoutPack = menu.packSize();
            layoutRing = menu.handRing();
            arrange((x, y, why) -> layout.add(new Blocked(x, y, why)));
        }
        for (Blocked b : layout) each.at(b.x, b.y, b.why);
        // A body change can happen without a layout change. Only armour slots can be bare.
        for (int i = ExileInventoryMenu.ARMOR; i < ExileInventoryMenu.OFFHAND; i++) {
            Slot s = menu.getSlot(i);
            EquipmentSlot bare = BodySlots.bare(s);
            if (bare != null) each.at(s.x, s.y, BlockedSlot.BARE + bare.getName());
        }
    }

    private void arrange(Place each) {
        for (int i = menu.packSize(); i < rows.pack() * 9; i++) each.at(packX(i), rows.packY(i), "exile_core.inventory.pack_more");
        if (menu.handResult().isActive()) {
            for (Slot cell : menu.handCells()) {
                if (!cell.isActive()) each.at(cell.x, cell.y, "exile_core.recipes.fill.ring");
            }
        }
        List<AccessorySlots.Place> column = menu.column();
        for (int n = 0; n < column.size(); n++) {
            if (!column.get(n).open()) each.at(rows.columnX(n), rows.columnY(n), "exile_core.inventory.accessory_closed");
        }
    }

    @FunctionalInterface
    private interface Place {
        void at(int x, int y, String why);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        List<AccessorySlots.Place> column = menu.column();
        for (int c = columns() - 1; c >= 0; c--) {   // under the panel, so it tucks beneath its edge; nearer ones on top
            int first = c * rows.columnSlots(), n = Math.min(rows.columnSlots(), column.size() - first), cx = x + rows.columnX(first) - COLUMN_INSET;
            g.blit(TEXTURE, cx, y, COLUMN_U, 0, COLUMN_W, CAP);
            for (int k = 0; k < n; k++) g.blit(TEXTURE, cx, y + CAP + k * SLOT, COLUMN_U, CAP, COLUMN_W, SLOT);
            g.blit(TEXTURE, cx, y + CAP + n * SLOT, COLUMN_U, CAP + SLOT, COLUMN_W, CAP);
        }
        VanityClient.strip(g, x + WIDTH, y + VANITY.top(), VANITY_ROWS);   // under the panel's edge too
        panel(g, x, y);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 26, y + 8, x + 75, y + 78, 30, 0.0625F, mouseX, mouseY,
                minecraft.player);
        blocked((bx, by, why) -> BlockedSlot.draw(g, x + bx, y + by));
        if (menu.handResult().isActive()) InventoryControls.workArrow(g, x + ARROW_X, y + ARROW_Y, menu);
        else InventoryControls.lockedGrid(g, font, x, y, menu);
    }

    /** The panel from the texture's pieces: the body, the open pack rows, the head line, your open rows, the hotbar and foot. */
    private void panel(GuiGraphics g, int x, int y) {
        y = piece(g, x, y, 0, PACK_V);
        y = piece(g, x, y, PACK_V, rows.pack() * SLOT);
        y = piece(g, x, y, HEAD_V, OWN_V - HEAD_V);
        y = piece(g, x, y, OWN_V, rows.own() * SLOT);
        piece(g, x, y, FOOT_V, HEIGHT - FOOT_V);
    }

    private int piece(GuiGraphics g, int x, int y, int v, int h) {
        if (h > 0) g.blit(TEXTURE, x, y, 0, v, imageWidth, h);
        return y + h;
    }

    @Override
    protected void renderSlot(GuiGraphics g, Slot slot) {
        super.renderSlot(g, slot);
        InventoryControls.workVeil(g, slot, menu);
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        List<Component> working = InventoryControls.workTooltip(hoveredSlot, menu.getCarried(), menu,
                this::getTooltipFromContainerItem);
        if (working != null) g.renderComponentTooltip(font, working, mouseX, mouseY);
        else super.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        clearGrid.visible = menu.handResult().isActive();
        super.render(g, mouseX, mouseY, partial);
        blocked((x, y, why) -> {
            if (BlockedSlot.bare(why)) BlockedSlot.strike(g, leftPos + x, topPos + y);
        });
        if (menu.getCarried().isEmpty() && InventoryControls.overLockedGrid(menu, mouseX - leftPos, mouseY - topPos)) {
            g.renderComponentTooltip(font, InventoryControls.gridHint(), mouseX, mouseY);
            return;
        }
        List<Component> why = menu.getCarried().isEmpty() ? blockedAt(mouseX - leftPos, mouseY - topPos) : List.of();
        if (!why.isEmpty()) g.renderComponentTooltip(font, why, mouseX, mouseY);
        else renderTooltip(g, mouseX, mouseY);
    }

    /** What opens the blocked slot under the point, or on the head line (right of sort) the rows that closed up; else nothing. */
    private List<Component> blockedAt(double px, double py) {
        List<Component> found = new ArrayList<>();
        blocked((bx, by, why) -> {
            if (found.isEmpty() && BlockedSlot.over(bx, by, px, py)) found.add(Component.translatable(why));
        });
        boolean head = py >= rows.headY() && py < rows.headY() + OWN_Y - HEAD_Y - 1 && px >= LEFT + SLOT && px < LEFT + 9 * SLOT;
        if (head && rows.own() < OWN_ROWS) found.add(Component.translatable("exile_core.inventory.own_rows"));
        if (head && rows.pack() < PACK_ROWS) {
            found.add(Component.translatable(rows.pack() == 0 ? "exile_core.inventory.pack_none" : "exile_core.inventory.pack_more"));
        }
        return found;
    }

    /** The accessory column left of the panel, in screen pixels; null with no column (a recipe viewer keeps clear of it). */
    @Nullable
    public Rect2i column() {
        if (columns() == 0) return null;
        int x = leftPos + lastColumnX() - COLUMN_INSET;
        return new Rect2i(x, topPos, leftPos - x, CAP * 2 + Math.min(rows.columnSlots(), menu.column().size()) * SLOT);
    }

    /** Where the inventory starts on the left: the accessory column, or the panel with none. */
    public int left() {
        Rect2i column = column();
        return column == null ? leftPos : column.getX();
    }

    /** The vanity strip right of the panel, in screen pixels. */
    public Rect2i strip() {
        return VanityClient.stripArea(leftPos + WIDTH, topPos + VANITY.top(), VANITY_ROWS);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        int mx = (int) Math.floor(mouseX), my = (int) Math.floor(mouseY);
        Rect2i column = column();
        boolean inside = column != null && column.contains(mx, my) || strip().contains(mx, my);
        return !inside && super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }
}
