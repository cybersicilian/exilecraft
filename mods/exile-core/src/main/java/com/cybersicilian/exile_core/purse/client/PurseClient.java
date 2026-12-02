package com.cybersicilian.exile_core.purse.client;

import com.cybersicilian.exile.rules.Coins;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The purse beside every container window (the inventory, chests, trade windows): a leather strip hanging off the
 * window's left edge (past an inventory's accessory column) with the four coins and how many of each the purse holds. Click a coin to take one out onto the
 * cursor (shift: ten); click the purse with coins on the cursor to put them back.
 */
public final class PurseClient {
    static final int W = 26;
    static final int ROW = 19;
    static final int H = 8 + ROW * 4;
    public static final int LEATHER = 0xFF6B4A2E;
    public static final int LEATHER_DARK = 0xFF3E2A18;
    static final int STITCH = 0xFFB08A5A;

    private PurseClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(PurseClient::render);
        NeoForge.EVENT_BUS.addListener(PurseClient::click);
        com.cybersicilian.exile_core.shop.client.ShopClient.init();
    }

    static boolean shows(Screen s) {
        return s instanceof AbstractContainerScreen<?> && !(s instanceof CreativeModeInventoryScreen)
                && Minecraft.getInstance().player != null && !Minecraft.getInstance().player.isSpectator();
    }

    static int left(AbstractContainerScreen<?> s) { return InventoryViews.left(s) - W - 2; }

    /** Where the window and its purse start on the left, in screen pixels. */
    public static int edge(AbstractContainerScreen<?> s) {
        return shows(s) && left(s) >= 0 ? left(s) : InventoryViews.left(s);
    }

    static int top(AbstractContainerScreen<?> s) { return s.getGuiTop() + 4; }

    /** How many of each bead the purse holds, garnets first. */
    public static long[] counts() {
        Coins.Purse p = Coins.split(Purse.ClientState.copper());
        return new long[] {p.garnet(), p.topaz(), p.sapphire(), p.diamond()};
    }

    static void render(ScreenEvent.Render.Post event) {
        if (!shows(event.getScreen())) return;
        AbstractContainerScreen<?> s = (AbstractContainerScreen<?>) event.getScreen();
        GuiGraphics g = event.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        int x = left(s), y = top(s);
        if (x < 0) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x, y, x + W, y + H, LEATHER_DARK);
        g.fill(x + 1, y + 1, x + W - 1, y + H - 1, LEATHER);
        for (int i = y + 3; i < y + H - 3; i += 3) {
            g.fill(x + 2, i, x + 3, i + 1, STITCH);
            g.fill(x + W - 3, i, x + W - 2, i + 1, STITCH);
        }
        g.fill(x + 4, y + 2, x + W - 4, y + 4, LEATHER_DARK); // the drawstring
        long[] counts = counts();
        int hovered = -1;
        for (int i = 0; i < 4; i++) {
            int kind = 3 - i; // diamond beads on top
            int cy = y + 6 + i * ROW;
            ItemStack coin = Purse.coin(Purse.Kind.values()[kind], 1);
            if (coin.isEmpty()) continue;
            boolean none = counts[kind] == 0;
            g.renderItem(coin, x + 5, cy);
            String n = counts[kind] > 999 ? "999+" : Long.toString(counts[kind]);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200); // above the item, as vanilla draws stack counts
            if (none) g.fill(x + 5, cy, x + 21, cy + 16, 0x88402A18);
            g.drawString(mc.font, n, x + 22 - mc.font.width(n), cy + 9, none ? 0xFF8A7560 : 0xFFFFF0D0, true);
            g.pose().popPose();
            if (inside(event.getMouseX(), event.getMouseY(), x + 3, cy - 1, W - 6, ROW - 1)) hovered = kind;
        }
        g.pose().popPose();
        if (hovered >= 0) {
            g.renderTooltip(mc.font, java.util.List.of(
                    Component.translatable("exile_core.purse.title", format(Purse.ClientState.copper())),
                    Component.translatable("exile_core.purse.take")), java.util.Optional.empty(),
                    event.getMouseX(), event.getMouseY());
        } else if (inside(event.getMouseX(), event.getMouseY(), x, y, W, H)) {
            g.renderTooltip(mc.font, java.util.List.of(
                    Component.translatable("exile_core.purse.title", format(Purse.ClientState.copper())),
                    Component.translatable("exile_core.purse.put")), java.util.Optional.empty(),
                    event.getMouseX(), event.getMouseY());
        }
    }

    static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!shows(event.getScreen()) || event.getButton() != 0) return;
        AbstractContainerScreen<?> s = (AbstractContainerScreen<?>) event.getScreen();
        int x = left(s), y = top(s);
        double mx = event.getMouseX(), my = event.getMouseY();
        if (x < 0 || !inside(mx, my, x, y, W, H)) return;
        event.setCanceled(true);
        ItemStack carried = s.getMenu().getCarried();
        if (!carried.isEmpty()) {
            if (Purse.value(carried) > 0) PacketDistributor.sendToServer(new Purse.Deposit());
            return;
        }
        for (int i = 0; i < 4; i++) {
            int cy = y + 6 + i * ROW;
            if (inside(mx, my, x + 3, cy - 1, W - 6, ROW - 1)) {
                PacketDistributor.sendToServer(new Purse.Withdraw(3 - i, Screen.hasShiftDown() ? 10 : 1));
                return;
            }
        }
    }

    static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** "1s 20t 5g" (a sapphire, 20 topaz, 5 garnets), "0g" when empty. */
    public static String format(long copper) {
        Coins.Purse p = Coins.split(copper);
        StringBuilder sb = new StringBuilder();
        if (p.diamond() > 0) sb.append(p.diamond()).append("d ");
        if (p.sapphire() > 0) sb.append(p.sapphire()).append("s ");
        if (p.topaz() > 0) sb.append(p.topaz()).append("t ");
        if (p.garnet() > 0 || sb.isEmpty()) sb.append(p.garnet()).append("g");
        return sb.toString().trim();
    }
}
