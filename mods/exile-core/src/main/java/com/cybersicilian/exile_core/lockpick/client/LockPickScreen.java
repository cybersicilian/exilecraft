package com.cybersicilian.exile_core.lockpick.client;

import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_core.lockpick.LockPicking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The lock in cross-section (#1431): the shell's pin chambers above, the plug below, the shear line between. Each
 * chamber holds a spring, a steel driver pin and a key pin; the pick reaches in along the keyway under the chosen pin
 * and the tension wrench bends at the keyway's mouth as tension runs out. A set pin leaves its driver resting on the
 * plug's ledge with a gap below; an unset driver still crosses the shear line. Nothing tells you which pin binds:
 * you feel it (a spring's tick, a pin's grind, a set's click).
 *
 * <p>Point at a pin and click to lift it, or use the arrow keys and Space, or a pin's number. Escape puts the pick away.
 */
public final class LockPickScreen extends Screen {
    private static final int PITCH = 26, SIDE = 14, H = 112, TOP = 10, SHEAR = 66, PLUG_BOTTOM = 98, KEYWAY = 88;
    private static final int KEY_PIN = 16, DRIVER = 18, NOTCH = 3;
    private static final int CHAMBER = 0xFF15120F, KEY_COLOR = 0xFFD6B04A, KEY_EDGE = 0xFF8A6A1E,
            DRIVER_COLOR = 0xFFC4CBD2, DRIVER_EDGE = 0xFF6B737B, SPRING = 0xFF9AA2AA, PICK = 0xFFDADADA, WRENCH = 0xFF4A4A4E;

    private LockPicking.View view;
    private int selected;
    private int jiggle, spark, shake, closing = -1;
    private int left, top, width0;

    LockPickScreen(LockPicking.View view) {
        super(Component.translatable("exile_core.lockpick.title"));
        this.view = view;
    }

    void update(LockPicking.View v) {
        view = v;
        if (v.state() != LockPicking.PICKING) {
            closing = v.state() == LockPicking.ENDED ? 0 : 12;
            return;
        }
        switch (v.feel()) {
            case SPRING -> jiggle = 5;
            case CLICK -> spark = 8;
            case OVERSET, SLIP -> shake = 10;
            default -> {}
        }
    }

    @Override
    protected void init() {
        width0 = SIDE * 2 + PITCH * view.lifts().length;
        left = (width - width0) / 2;
        top = (height - H) / 2;
    }

    @Override
    public void tick() {
        if (jiggle > 0) jiggle--;
        if (spark > 0) spark--;
        if (shake > 0) shake--;
        if (closing > 0 && --closing == 0) onClose(false);
        else if (closing == 0) onClose(false);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private int pinX(int i) { return left + SIDE + PITCH * i + PITCH / 2; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (closing < 0) hover(mouseX, mouseY);
        int dx = shake > 0 ? (shake % 2 == 0 ? 2 : -2) : 0;
        int x0 = left + dx, y0 = top;
        int[] body = bodyColors(view.tier());
        // The shell and its outline.
        g.fill(x0 - 2, y0 - 2, x0 + width0 + 2, y0 + H + 2, body[1]);
        g.fill(x0, y0, x0 + width0, y0 + H, body[0]);
        // The plug: a lighter cylinder below the shear line, with the keyway through it. It turns when open.
        int turn = view.state() == LockPicking.OPENED ? 3 : 0;
        g.fill(x0 + 4, y0 + SHEAR + turn, x0 + width0 - 4, y0 + PLUG_BOTTOM, body[2]);
        g.fill(x0 + 4, y0 + SHEAR + turn, x0 + width0 - 4, y0 + SHEAR + turn + 1, body[1]);
        g.fill(x0, y0 + KEYWAY, x0 + width0 - 8, y0 + KEYWAY + 6, CHAMBER);
        for (int i = 0; i < view.lifts().length; i++) drawPin(g, i, dx, turn);
        drawPick(g, dx);
        drawWrench(g, dx);
    }

    private static int[] bodyColors(LockTier tier) {
        return switch (tier) {   // shell, outline, plug: each lock in its own metal
            case IRON -> new int[] {0xFF6C6C6C, 0xFF2E2E2E, 0xFF8A8A8A};
            case BRASS -> new int[] {0xFFB08A3A, 0xFF5E4314, 0xFFC9A452};
            case STEEL -> new int[] {0xFF7A8792, 0xFF333B43, 0xFF95A2AD};
        };
    }

    private void drawPin(GuiGraphics g, int i, int dx, int turn) {
        int cx = pinX(i) + dx, y = top;
        // The chamber, from the shell's top down into the plug.
        g.fill(cx - 5, y + TOP, cx + 5, y + PLUG_BOTTOM - 4, CHAMBER);
        boolean set = view.looksSet()[i];
        int restTop = y + KEYWAY - KEY_PIN + 2;
        int lift = set ? 0 : Math.min(view.lifts()[i] * NOTCH, KEY_PIN - 6);
        if (i == selected && jiggle > 0) lift += Math.min(jiggle, 3);
        int keyTop = restTop - lift;
        // A set pin's driver rests on the plug's ledge; otherwise it sits on its key pin, across the shear line.
        int driverBottom = set ? y + SHEAR : keyTop;
        int driverTop = driverBottom - DRIVER;
        // The spring, squeezed between the chamber's top and the driver.
        int springTop = y + TOP + 1;
        for (int sy = springTop, k = 0; sy < driverTop - 1; sy += 2, k++)
            g.fill(cx - 3 + (k % 2) * 3, sy, cx + (k % 2) * 3, sy + 1, SPRING);
        g.fill(cx - 4, driverTop, cx + 4, driverBottom, DRIVER_EDGE);
        g.fill(cx - 3, driverTop + 1, cx + 3, driverBottom - 1, DRIVER_COLOR);
        // The key pin, rounded at its foot where the pick lifts it.
        int keyBottom = keyTop + KEY_PIN + turn;
        g.fill(cx - 4, keyTop + turn, cx + 4, keyBottom - 2, KEY_EDGE);
        g.fill(cx - 3, keyTop + turn + 1, cx + 3, keyBottom - 3, KEY_COLOR);
        g.fill(cx - 2, keyBottom - 2, cx + 2, keyBottom, KEY_EDGE);
        if (spark > 0 && i == selected) {
            g.fill(cx - 6, y + SHEAR - 1, cx + 6, y + SHEAR, 0xFFFFF4C0);
            g.fill(cx - 1, y + SHEAR - 3, cx + 1, y + SHEAR + 2, 0xFFFFFFFF);
        }
    }

    private void drawPick(GuiGraphics g, int dx) {
        int cx = pinX(selected) + dx, y = top + KEYWAY + 3;
        // The pick's shank runs in along the keyway from outside the lock, and hooks up under the chosen pin.
        g.fill(left - 30 + dx, y - 1, cx + 1, y + 1, PICK);
        g.fill(left - 46 + dx, y - 2, left - 30 + dx, y + 2, 0xFF5A3E26);   // the handle, wrapped in cord
        int lifted = view.looksSet()[selected] ? 0 : Math.min(view.lifts()[selected] * NOTCH, KEY_PIN - 6);
        g.fill(cx - 1, y - 4 - lifted / 2, cx + 1, y, PICK);
    }

    private void drawWrench(GuiGraphics g, int dx) {
        // The tension wrench sits in the keyway's mouth; the less tension left, the further its handle bends.
        float left01 = view.maxTension() <= 0 ? 0 : 1f - (float) view.tension() / view.maxTension();
        int x = left + 2 + dx, y = top + KEYWAY + 5;
        g.fill(x, y - 4, x + 3, y + 2, WRENCH);
        for (int k = 0; k < 22; k += 2) {
            int bend = Math.round(left01 * 12 * k / 22f);
            g.fill(x - bend, y + 2 + k, x + 3 - bend, y + 4 + k, WRENCH);
        }
    }

    private void hover(double mx, double my) {
        if (my < top - 20 || my > top + H + 30) return;
        for (int i = 0; i < view.lifts().length; i++)
            if (Math.abs(mx - pinX(i)) <= PITCH / 2) selected = i;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && closing < 0) {
            hover(mx, my);
            lift(selected);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int n = view.lifts().length;
        if (closing < 0) {
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_A) { selected = (selected + n - 1) % n; return true; }
            if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_D) { selected = (selected + 1) % n; return true; }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_W || key == GLFW.GLFW_KEY_SPACE) { lift(selected); return true; }
            if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + n) { selected = key - GLFW.GLFW_KEY_1; lift(selected); return true; }
        }
        return super.keyPressed(key, scan, mods);
    }

    private void lift(int pin) {
        if (view.state() == LockPicking.PICKING) PacketDistributor.sendToServer(new LockPicking.Lift(pin));
    }

    @Override
    public void onClose() { onClose(true); }

    private void onClose(boolean putAway) {
        if (putAway && closing < 0) PacketDistributor.sendToServer(new LockPicking.Lift(-1));
        super.onClose();
    }
}
