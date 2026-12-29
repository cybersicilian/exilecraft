package com.cybersicilian.exile_core.company.client;

import com.cybersicilian.exile_core.company.PartyTradeNet;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Select a stack, inspect both offers, then accept the current revision. Escape cancels. */
public final class PartyTradeScreen extends Screen {
    private static final int W = 202, H = 176;
    private static Screen requestingScreen;
    private PartyTradeNet.View view;
    private final OfferQueue<ItemStack> edits = new OfferQueue<>();
    private boolean serverClosed;
    private boolean full;
    private boolean empty;

    private PartyTradeScreen(PartyTradeNet.View view) {
        super(Component.translatable("exile_core.company.trade.title"));
        this.view = view;
    }
    public static void initClient() { PartyTradeNet.onView = PartyTradeScreen::receive; }
    /** Remember the exact screen that initiated the request; never replace a later screen. */
    public static void request(UUID character) {
        requestingScreen = Minecraft.getInstance().screen;
        PacketDistributor.sendToServer(new PartyTradeNet.Action(character, PartyTradeNet.Action.REQUEST, -1, 0));
    }
    private static void receive(PartyTradeNet.View v) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.screen instanceof PartyTradeScreen s && s.view.id().equals(v.id())) {
            if (v.status() == PartyTradeNet.View.FINISHED || v.status() == PartyTradeNet.View.CANCELLED) {
                s.serverClosed = true;
                mc.setScreen(null);
                mc.player.displayClientMessage(Component.translatable(v.status() == PartyTradeNet.View.FINISHED
                        ? "exile_core.company.trade.done" : "exile_core.company.trade.cancelled"), true);
            } else {
                s.view = v;
                s.full = v.status() == PartyTradeNet.View.FULL;
                s.empty = v.status() == PartyTradeNet.View.EMPTY;
                if (v.status() == PartyTradeNet.View.OFFERED || v.status() == PartyTradeNet.View.RETRY
                        || v.status() == PartyTradeNet.View.REFUSED) {
                    var next = s.edits.reply(v.slot(), v.status() == PartyTradeNet.View.RETRY,
                            edit -> edit.slot() < 0 || (!InventoryLock.isLocked(mc.player, edit.slot())
                                    && ItemStack.matches(edit.snapshot(), mc.player.getInventory().getItem(edit.slot()))));
                    if (next != null) s.action(PartyTradeNet.Action.OFFER, next.slot());
                }
            }
        } else if (v.status() == PartyTradeNet.View.START || v.status() == PartyTradeNet.View.INVITE) {
            boolean permitted = v.status() == PartyTradeNet.View.START
                    ? requestingScreen != null && mc.screen == requestingScreen : mc.screen == null;
            if (v.status() == PartyTradeNet.View.START) requestingScreen = null;
            if (permitted) mc.setScreen(new PartyTradeScreen(v));
            else PacketDistributor.sendToServer(new PartyTradeNet.Action(v.id(), PartyTradeNet.Action.CANCEL, -1, v.revision()));
        }
    }
    private void action(int operation, int slot) {
        PacketDistributor.sendToServer(new PartyTradeNet.Action(view.id(), operation, slot, view.revision()));
    }
    @Override public void removed() {
        if (!serverClosed && Minecraft.getInstance().player != null) action(PartyTradeNet.Action.CANCEL, -1);
        super.removed();
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0x99000000); }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g, mx, my, pt);
        int x = (width - W) / 2, y = (height - H) / 2;
        g.fill(x, y, x + W, y + H, 0xff382a20);
        g.fill(x + 2, y + 2, x + W - 2, y + H - 2, 0xffe2d0aa);
        g.drawCenteredString(font, title, width / 2, y + 7, 0xff392a20);
        g.drawString(font, Component.translatable("exile_core.company.trade.mine"), x + 15, y + 25, 0xff392a20, false);
        g.drawString(font, Component.literal(font.plainSubstrByWidth(view.other(), 83)), x + 112, y + 25, 0xff392a20, false);
        slot(g, x + 40, y + 39, view.mine(), false);
        slot(g, x + 138, y + 39, view.theirs(), false);
        g.drawString(font, Component.translatable(view.accepted() ? "exile_core.company.trade.ready" : "exile_core.company.trade.waiting"), x + 14, y + 61, 0xff574735, false);
        g.drawString(font, Component.translatable(view.otherAccepted() ? "exile_core.company.trade.ready" : "exile_core.company.trade.waiting"), x + 112, y + 61, 0xff574735, false);
        var player = Minecraft.getInstance().player;
        if (player != null) for (int i = 0; i < 36; i++) {
            int sx = x + 20 + (i % 9) * 18, sy = y + 80 + (i / 9) * 18;
            slot(g, sx, sy, player.getInventory().getItem(i), InventoryLock.isLocked(player, i));
            if (i == edits.selected(view.slot())) g.renderOutline(sx - 1, sy - 1, 18, 18, 0xffb08636);
        }
        g.fill(x + 20, y + 154, x + 92, y + 170, 0xff6d5137);
        g.fill(x + 110, y + 154, x + 182, y + 170, 0xff6d5137);
        g.drawCenteredString(font, edits.pending() ? Component.literal("…") : Component.translatable("exile_core.company.trade.accept"), x + 56, y + 158, 0xffffffff);
        g.drawCenteredString(font, Component.translatable("gui.cancel"), x + 146, y + 158, 0xffffffff);
        if (full) g.drawCenteredString(font, Component.translatable("exile_core.company.trade.full"), width / 2, y - 12, 0xffffb0a0);
        if (empty) g.drawCenteredString(font, Component.translatable("exile_core.company.trade.empty"), width / 2, y - 12, 0xffffb0a0);
        ItemStack hover = ItemStack.EMPTY;
        if (mx >= x + 40 && mx < x + 56 && my >= y + 39 && my < y + 55) hover = view.mine();
        if (mx >= x + 138 && mx < x + 154 && my >= y + 39 && my < y + 55) hover = view.theirs();
        if (player != null && mx >= x + 20 && mx < x + 182 && my >= y + 80 && my < y + 152) {
            int slot = (my - y - 80) / 18 * 9 + (mx - x - 20) / 18;
            if (!InventoryLock.isLocked(player, slot)) hover = player.getInventory().getItem(slot);
        }
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
    }
    private void slot(GuiGraphics g, int x, int y, ItemStack stack, boolean locked) {
        g.fill(x - 1, y - 1, x + 17, y + 17, locked ? 0xff6c5b4f : 0xff9e896e);
        if (!stack.isEmpty()) { g.renderItem(stack, x, y); g.renderItemDecorations(font, stack, x, y); }
        if (locked) g.fill(x, y, x + 16, y + 16, 0x99000000);
    }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        int x = (width - W) / 2, y = (height - H) / 2;
        if (mx >= x + 20 && mx < x + 182 && my >= y + 80 && my < y + 152) {
            int col = (int)(mx - x - 20) / 18, row = (int)(my - y - 80) / 18;
            int slot = row * 9 + col;
            var player = Minecraft.getInstance().player;
            if (player != null && !InventoryLock.isLocked(player, slot)) {
                int target = slot == edits.selected(view.slot()) ? -1 : slot;
                ItemStack stack = target < 0 ? ItemStack.EMPTY : player.getInventory().getItem(target).copy();
                if (edits.select(target, stack)) action(PartyTradeNet.Action.OFFER, target);
            }
            return true;
        }
        if (my >= y + 154 && my < y + 170) {
            if (!edits.pending() && mx >= x + 20 && mx < x + 92) action(PartyTradeNet.Action.ACCEPT, -1);
            else if (mx >= x + 110 && mx < x + 182) onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
