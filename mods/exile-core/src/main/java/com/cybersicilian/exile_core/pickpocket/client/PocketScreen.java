package com.cybersicilian.exile_core.pickpocket.client;

import com.cybersicilian.exile_core.pickpocket.PocketNet;
import com.cybersicilian.exile_core.pickpocket.PocketShape;
import com.cybersicilian.exile_core.stealth.client.StealthClient;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.Input;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The pocket view (#1430): the mark's coat flap, drawn as stitched cloth. Each pocket is a slit; with Light Touch you
 * see what's in it, without it a full pocket is only a bulge. A hostile's two hands hang below its pockets. Click a
 * pocket to lift from it; with Plant, click an item on the strip of your own hotbar to slip it into a free pocket. A
 * red thread draws across the hem while the lift is under way; the game stays live (no pause), so you can be seen.
 *
 * <p>Sneaking through a screen: NeoForge makes the sneak key count only with no screen open (its in-game key context),
 * so under any screen the player's input reads "not sneaking" and the thief stood up the tick the view opened, which
 * ended the lift (#3330). {@link #holdCrouch} puts the crouch back into the player's movement input each tick while
 * this view is open and the player still sneaks: the sneak key physically held, or, with toggled sneaking, the crouch
 * they came in with. Let go of the key and they stand, and the pocket shuts, as it should. The stealth eye is drawn
 * over the flap ({@link StealthClient#drawEye}), so the thief sees who is watching without looking away.
 */
public final class PocketScreen extends Screen {
    private static final int SLOT = 22, GAP = 6, PAD = 10;
    private static final int CLOTH = 0xFF7A6248, CLOTH_DARK = 0xFF5E4A35, STITCH = 0xFFD8C7A0, SLIT = 0xFF2E2419,
            BULGE = 0xFF97805F, LINEN = 0xFFB9A783, THREAD = 0xFFB0302A, INK = 0xFF2A1F14;

    private PocketNet.View view;
    private long liftStart = -1;
    /** The player was crouched when the view opened (read before any input tick under the screen could clear it). */
    private final boolean cameCrouched;

    private PocketScreen(PocketNet.View view) {
        super(view.name());
        this.view = view;
        var player = Minecraft.getInstance().player;
        this.cameCrouched = player != null && (player.isShiftKeyDown() || player.isCrouching());
    }

    /** Opens the view, or refreshes it after a lift in the same pocket. */
    static void show(PocketNet.View v) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PocketScreen s && s.view.entity() == v.entity()) {
            s.view = v;
            s.liftStart = -1;
        } else mc.setScreen(new PocketScreen(v));
    }

    static void close(PocketNet.Close c) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PocketScreen s && s.view.entity() == c.entity()) {
            s.liftStart = -2; // the server closed it: don't tell it we left
            mc.setScreen(null);
        }
    }

    /**
     * Keeps the thief crouched under the open view: called with the player's movement input each tick, after the game
     * has read the keys (NeoForge's {@code MovementInputUpdateEvent}, hooked in {@link PocketClient}).
     */
    static void holdCrouch(Input input) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof PocketScreen s)) return;
        boolean still = mc.options.toggleCrouch().get() ? s.cameCrouched : sneakHeld(mc);
        if (still) input.shiftKeyDown = true;
    }

    /** Whether the sneak key is physically down now, read from the window (the key mapping says no under a screen). */
    private static boolean sneakHeld(Minecraft mc) {
        KeyMapping sneak = mc.options.keyShift;
        InputConstants.Key key = sneak.getKey();
        long window = mc.getWindow().getWindow();
        return key.getType() == InputConstants.Type.MOUSE
                ? GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS
                : key.getType() == InputConstants.Type.KEYSYM && InputConstants.isKeyDown(window, key.getValue());
    }

    private int pockets() { return view.items().size() - view.hands(); }

    private int panelWidth() {
        return PAD * 2 + Math.max(pockets(), view.plant() ? Inventory.getSelectionSize() : 0) * (SLOT + GAP) - GAP;
    }

    private int left() { return (width - panelWidth()) / 2; }

    private int top() { return height / 2 - 50; }

    private int slotX(int i) {
        int row = i < pockets() ? pockets() : view.hands();
        int col = i < pockets() ? i : i - pockets();
        int span = row * (SLOT + GAP) - GAP;
        return (width - span) / 2 + col * (SLOT + GAP);
    }

    private int slotY(int i) { return top() + 20 + (i < pockets() ? 0 : SLOT + GAP + 6); }

    private int hotbarY() { return top() + 20 + (view.hands() > 0 ? 2 : 1) * (SLOT + GAP + 6) + 4; }

    private int bottom() { return (view.plant() ? hotbarY() + SLOT : top() + 20 + (view.hands() > 0 ? 2 : 1) * (SLOT + GAP + 6)) + 14; }

    private boolean lifting() { return liftStart >= 0; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int x0 = left(), y0 = top(), x1 = x0 + panelWidth(), y1 = bottom();
        g.fill(x0, y0, x1, y1, CLOTH);
        g.fill(x0, y0, x1, y0 + 3, CLOTH_DARK); // the flap's fold
        stitch(g, x0 + 3, y0 + 3, x1 - 3, y1 - 3);
        g.drawCenteredString(font, getTitle(), width / 2, y0 + 7, STITCH);
        StealthClient.drawEye(g, width / 2, y0 - 10);   // who's watching, over the flap
        for (int i = 0; i < view.items().size(); i++) pocket(g, i, mouseX, mouseY);
        if (view.plant()) hotbar(g, mouseX, mouseY);
        if (lifting()) {
            float done = Math.min(1, (Minecraft.getInstance().level.getGameTime() - liftStart + partial) / Math.max(1, view.ticks()));
            int tx = x0 + 6 + Math.round((panelWidth() - 12) * done);
            g.fill(x0 + 6, y1 - 7, tx, y1 - 5, THREAD);
        }
    }

    // Stitch each silhouette in the pocket's linen. Shape order follows PocketShape.
    private static final int[][] PROFILES={
        {}, {96,112,56,29,14,23,33}, {30,63,72,8,8,8,8},
        {28,8,8,28,62,62,28}, {30,54,62,62,62,62,62}, {8,54,73,73,73,54,8},
        {28,62,127,127,127,62,28}, {64,32,16,8,4,2,1}, {6,10,18,34,18,10,6},
        {96,120,124,60,28,6,1}, {62,99,127,62,28,8,0}, {54,28,8,28,62,127,62}
    };

    private void pocket(GuiGraphics g, int i, int mouseX, int mouseY) {
        int x = slotX(i), y = slotY(i);
        boolean hand = i >= pockets();
        boolean hover = !lifting() && in(mouseX, mouseY, x, y) && view.holds(i);
        g.fill(x, y, x + SLOT, y + SLOT, hover ? BULGE : CLOTH_DARK);
        g.fill(x + 2, y + 3, x + SLOT - 2, y + 5, SLIT); // the pocket's mouth
        ItemStack s = view.items().get(i);
        if (!s.isEmpty()) {
            g.renderItem(s, x + 3, y + 4);
            g.renderItemDecorations(font, s, x + 3, y + 4);
        } else if (PocketShape.read(view.full(),i)!=PocketShape.HIDDEN) {
            var profile=PocketShape.read(view.full(),i);
            var outline=PROFILES[profile.ordinal()];
            for (int row=0;row<outline.length;row++) {
                int top=y+6+row*2;
                for (int col=0;col<7;col++) if ((outline[row] & (1<<col))!=0)
                    g.fill(x+4+col*2,top,x+6+col*2,top+2,LINEN);
            }
            if (hover) g.renderTooltip(font,Component.literal(profile.name().toLowerCase(java.util.Locale.ROOT)),mouseX,mouseY);
        } else if (view.holds(i)) {
            g.fill(x + 5, y + 9, x + SLOT - 5, y + SLOT - 3, BULGE); // felt, not seen
            g.fill(x + 7, y + 11, x + SLOT - 9, y + 13, LINEN);
        }
        if (hand) g.drawCenteredString(font, Component.translatableWithFallback("exile_core.pickpocket.hand", "hand"), x + SLOT / 2, y + SLOT + 1, STITCH);
        if (hover && !s.isEmpty()) g.renderTooltip(font, s, mouseX, mouseY);
    }

    private void hotbar(GuiGraphics g, int mouseX, int mouseY) {
        Inventory inv = Minecraft.getInstance().player.getInventory();
        int y = hotbarY(), n = Inventory.getSelectionSize();
        int x0 = (width - (n * (SLOT + GAP) - GAP)) / 2;
        g.fill(x0 - 4, y - 3, x0 + n * (SLOT + GAP) - GAP + 4, y + SLOT + 3, LINEN);
        for (int j = 0; j < n; j++) {
            int x = x0 + j * (SLOT + GAP);
            ItemStack s = inv.getItem(j);
            if (!lifting() && in(mouseX, mouseY, x, y) && !s.isEmpty()) g.fill(x, y, x + SLOT, y + SLOT, BULGE);
            if (!s.isEmpty()) {
                g.renderItem(s, x + 3, y + 3);
                g.renderItemDecorations(font, s, x + 3, y + 3);
            }
        }
        g.drawString(font, Component.translatableWithFallback("exile_core.pickpocket.plant", "Slip in"), x0 - 4, y - 12, INK, false);
    }

    private static void stitch(GuiGraphics g, int x0, int y0, int x1, int y1) {
        for (int x = x0; x < x1; x += 4) { g.fill(x, y0, x + 2, y0 + 1, STITCH); g.fill(x, y1 - 1, x + 2, y1, STITCH); }
        for (int y = y0; y < y1; y += 4) { g.fill(x0, y, x0 + 1, y + 2, STITCH); g.fill(x1 - 1, y, x1, y + 2, STITCH); }
    }

    private static boolean in(double mx, double my, int x, int y) {
        return mx >= x && mx < x + SLOT && my >= y && my < y + SLOT;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (lifting() || button != 0) return super.mouseClicked(mx, my, button);
        for (int i = 0; i < view.items().size(); i++) {
            if (in(mx, my, slotX(i), slotY(i)) && view.holds(i)) return start(i, -1);
        }
        if (view.plant()) {
            int n = Inventory.getSelectionSize(), x0 = (width - (n * (SLOT + GAP) - GAP)) / 2;
            Inventory inv = Minecraft.getInstance().player.getInventory();
            for (int j = 0; j < n; j++) {
                if (in(mx, my, x0 + j * (SLOT + GAP), hotbarY()) && !inv.getItem(j).isEmpty()) return start(-1, j);
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private boolean start(int slot, int hotbar) {
        liftStart = Minecraft.getInstance().level.getGameTime();
        PacketDistributor.sendToServer(new PocketNet.Act(view.entity(), slot, hotbar));
        return true;
    }

    @Override
    public void removed() {
        if (liftStart != -2) PacketDistributor.sendToServer(PocketNet.Act.leave(view.entity()));
        super.removed();
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
