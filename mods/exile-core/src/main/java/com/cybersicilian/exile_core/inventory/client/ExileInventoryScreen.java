package com.cybersicilian.exile_core.inventory.client;

import static com.cybersicilian.exile_core.inventory.InventoryLayout.*;

import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.inventory.PackRows;
import com.cybersicilian.exile_core.ledger.client.LedgerButton;
import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.ui.client.BlockedSlot;
import com.cybersicilian.exile_core.vanity.VanityLayout;
import com.cybersicilian.exile_core.vanity.client.VanityClient;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

/**
 * The inventory ({@link ExileInventoryMenu}): armour, the player and your own 3x3 grid on top, then every slot you can
 * carry, the worn pack's rows above your own three; the accessory column on the left. What you don't have yet stays in place, blocked out
 * ({@link BlockedSlot}), and says how it opens when you point at it. The inventory's controls ({@link InventoryControls}):
 * sort at the head of your rows, return the grid under the arrow, and the work on the result (the arrow fills, the result waits faded); each accessory's eye stands in the column's gutter.
 * The Ledger's button ({@link LedgerButton}) stands over the result. Right of the panel, the vanity strip ({@link VanityClient#strip}): each look beside its armour row with its dye, the cape's pair below.
 */
public final class ExileInventoryScreen extends AbstractContainerScreen<ExileInventoryMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/gui/container/inventory.png");
    /** The column's pieces in the texture, right of the panel: its top, one slot's band, its bottom. */
    /** The column's pieces are 32 wide plus the eye gutter; a place sits that far in from the piece's left. */
    private static final int COLUMN_U = 176, COLUMN_W = 32 + InventoryControls.GUTTER, CAP = 7,
            COLUMN_INSET = 8 + InventoryControls.GUTTER;
    /** The arrow between your grid and its result, in the texture (dusk_textures.py draws it there). */
    private static final int ARROW_X = 134, ARROW_Y = 28;

    public ExileInventoryScreen(ExileInventoryMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    private int columns() {
        return (menu.column().size() + COLUMN_SLOTS - 1) / COLUMN_SLOTS;
    }

    @Override
    protected void init() {
        super.init();
        int extra = columns() == 0 ? 0 : COLUMN_INSET - columnX((columns() - 1) * COLUMN_SLOTS);
        leftPos = (width - imageWidth - extra - VanityLayout.STRIP_WIDTH) / 2 + extra;   // the column, panel and strip, centred together
        addRenderableWidget(InventoryControls.sort(leftPos + LEFT, topPos + HEAD_Y));
        addRenderableWidget(new LedgerButton(leftPos + LEDGER_X, topPos + LEDGER_Y));
        addRenderableWidget(InventoryControls.clearGrid(leftPos + ARROW_X + InventoryControls.UNDER_ARROW,
                topPos + CRAFT_Y + (CRAFT_SIZE - 1) * SLOT + 3, menu, menu));
    }

    /** No labels: the grid, the rows and the column say what they are. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    /** What's blocked now, and why: each blocked place's slot position and its hover text's key. */
    private void blocked(Place each) {
        for (int i = menu.packSize(); i < PackRows.MAX; i++) {
            each.at(packX(i), packY(i), menu.packSize() == 0 ? "exile_core.inventory.pack_none" : "exile_core.inventory.pack_more");
        }
        if (menu.handRing() == 0) each.at(RESULT_X, RESULT_Y, "exile_core.inventory.hand_grid");
        for (int r = 0; r < CRAFT_SIZE; r++) {
            for (int c = 0; c < CRAFT_SIZE; c++) {
                if (CraftGrid.ringOf(r, c) > menu.handRing()) each.at(CRAFT_X + c * SLOT, CRAFT_Y + r * SLOT, "exile_core.inventory.hand_grid");
            }
        }
        Player player = minecraft.player;
        for (int i = 9; i < 36; i++) {
            if (InventoryLock.isLocked(player, i)) each.at(LEFT + (i % 9) * SLOT, ownY(i), "exile_core.inventory.own_rows");
        }
        List<AccessorySlots.Place> column = menu.column();
        for (int n = 0; n < column.size(); n++) {
            if (!column.get(n).open()) each.at(columnX(n), columnY(n), "exile_core.inventory.accessory_closed");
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
            int n = Math.min(COLUMN_SLOTS, column.size() - c * COLUMN_SLOTS), cx = x + columnX(c * COLUMN_SLOTS) - COLUMN_INSET;
            g.blit(TEXTURE, cx, y, COLUMN_U, 0, COLUMN_W, CAP);
            for (int k = 0; k < n; k++) g.blit(TEXTURE, cx, y + CAP + k * SLOT, COLUMN_U, CAP, COLUMN_W, SLOT);
            g.blit(TEXTURE, cx, y + CAP + n * SLOT, COLUMN_U, CAP + SLOT, COLUMN_W, CAP);
        }
        VanityClient.strip(g, x + WIDTH, y + VANITY.top(), VANITY_ROWS);   // under the panel's edge too
        g.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 26, y + 8, x + 75, y + 78, 30, 0.0625F, mouseX, mouseY,
                minecraft.player);
        blocked((bx, by, why) -> BlockedSlot.draw(g, x + bx, y + by));
        InventoryControls.workArrow(g, x + ARROW_X, y + ARROW_Y, menu);
    }

    @Override
    protected void renderSlot(GuiGraphics g, Slot slot) {
        super.renderSlot(g, slot);
        InventoryControls.workVeil(g, slot, menu);
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        List<Component> working = hoveredSlot == null ? null : InventoryControls.workTooltip(hoveredSlot, menu.getCarried(), menu,
                getTooltipFromContainerItem(hoveredSlot.getItem()));
        if (working != null) g.renderComponentTooltip(font, working, mouseX, mouseY);
        else super.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        Component why = menu.getCarried().isEmpty() ? blockedAt(mouseX - leftPos, mouseY - topPos) : null;
        if (why != null) g.renderTooltip(font, why, mouseX, mouseY);
        else renderTooltip(g, mouseX, mouseY);
    }

    /** What opens the blocked slot under the point, or null. */
    @Nullable
    private Component blockedAt(double px, double py) {
        String[] found = new String[1];
        blocked((bx, by, why) -> {
            if (found[0] == null && BlockedSlot.over(bx, by, px, py)) found[0] = why;
        });
        return found[0] == null ? null : Component.translatable(found[0]);
    }

    /** The accessory column left of the panel, in screen pixels; null with no column (a recipe viewer keeps clear of it). */
    @Nullable
    public Rect2i column() {
        if (columns() == 0) return null;
        int x = leftPos + columnX((columns() - 1) * COLUMN_SLOTS) - COLUMN_INSET;
        return new Rect2i(x, topPos, leftPos - x, CAP * 2 + Math.min(COLUMN_SLOTS, menu.column().size()) * SLOT);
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
