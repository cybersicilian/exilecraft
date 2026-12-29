package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.ui.client.dusk.TalkBox;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The client half of {@link Talk}: a box low on the screen ({@link TalkBox}) with the speaker's portrait, the line, and
 * the answers numbered under it, Close last. The game isn't paused or blurred, so the speaker stays in view. Number keys
 * 1 to 9 answer; Escape closes; walking out of reach closes it too.
 */
public final class TalkScreen extends Screen {
    private Talk.Open talk;
    // The same screen is relaid out when a speaker replaces an unavailable offer.
    // Never interpret auto-repeat as consent to the new occupant of the same row.
    private int heldAnswers, focus = -1;
    private final java.util.Set<Integer> heldConfirm = new java.util.HashSet<>();
    private List<Talk.Option> options = List.of();
    private TalkBox box;

    TalkScreen(Talk.Open talk) {
        super(talk.name());
        this.talk = talk;
    }

    public static void install() {
        Talk.onOpen = TalkScreen::open;
    }

    static void open(Talk.Open o) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TalkScreen open && open.talk.speaker() == o.speaker()) {
            open.talk = o;
            open.layout();
        } else {
            mc.setScreen(new TalkScreen(o));
        }
    }

    @Override
    protected void init() {
        layout();
    }

    private void layout() {
        focus = -1;
        options = new ArrayList<>(talk.options());
        options.add(new Talk.Option(Talk.CLOSE, Component.translatable("exile_core.talk.close")));
        box = new TalkBox(font, width, height, minecraft.level == null ? null : minecraft.level.getEntity(talk.speaker()),
                talk.name(), talk.line(), options.stream().map(o -> new TalkBox.Answer(o.label(), o.icons())).toList());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        box.draw(g, mx, my, focus);
        Component whole = box.clippedAt(focus >= 0 ? focus : box.at(mx, my));
        if (whole != null) g.renderTooltip(font, font.split(whole, Math.max(80, Math.min(width - 40, 240))),
                focus >= 0 ? box.focusX(focus) : mx, focus >= 0 ? box.focusY(focus) : my);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {} // the world stays in view, unblurred

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void mouseMoved(double x, double y) {
        focus = -1;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        focus = -1;
        return box.scroll((int) Math.signum(dy) * 24);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = button == 0 ? box.at(mx, my) : -1;
        if (i >= 0) {
            press(options.get(i));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int vertical = switch (key) {
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_TAB -> hasShiftDown() ? -1 : 1;
            default -> 0;
        };
        int horizontal = key == GLFW.GLFW_KEY_LEFT ? -1 : key == GLFW.GLFW_KEY_RIGHT ? 1 : 0;
        if (vertical != 0 || horizontal != 0) {
            focus = box.navigate(focus, vertical, horizontal);
            minecraft.getNarrator().sayNow(options.get(focus).label());
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) {
            if (heldConfirm.add(key) && focus >= 0) press(options.get(focus));
            return true;
        }
        int n = key - GLFW.GLFW_KEY_1;
        if (n >= 0 && n < 9) {
            int bit = 1 << n;
            if ((heldAnswers & bit) != 0) return true;
            heldAnswers |= bit;
            if (n < options.size()) {
                press(options.get(n));
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        int n = key - GLFW.GLFW_KEY_1;
        heldConfirm.remove(key);
        if (n >= 0 && n < 9) heldAnswers &= ~(1 << n);
        return super.keyReleased(key, scan, mods);
    }

    private void press(Talk.Option o) {
        if (o.id().equals(Talk.CLOSE)) {
            onClose();
            return;
        }
        PacketDistributor.sendToServer(new Talk.Choose(talk.speaker(), o.id()));
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        Entity speaker = mc.level == null ? null : mc.level.getEntity(talk.speaker());
        if (speaker == null || !speaker.isAlive() || mc.player == null
                || mc.player.distanceToSqr(speaker) > Talk.REACH * Talk.REACH) onClose();
    }

    @Override
    public void onClose() {
        PacketDistributor.sendToServer(new Talk.Choose(talk.speaker(), Talk.CLOSE));
        super.onClose();
    }
}
