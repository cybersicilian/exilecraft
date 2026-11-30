package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Talk;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The client half of {@link Talk}: Terraria's talk box. A translucent panel at the top centre holds the speaker's
 * line, wrapped; under it a row of buttons drawn as words that light up yellow under the mouse, Close last. The game
 * isn't paused or blurred, so the speaker stays in view. Number keys 1 to 9 press buttons; Escape closes; walking
 * out of reach closes it too.
 */
public final class TalkScreen extends Screen {
    static final int MAX_WIDTH = 320, PAD = 8, ROW = 10, BUTTON_GAP = 14, TOP = 8;
    static final int PANEL = 0xC0233A6B, EDGE = 0xE07F96CC, TEXT = 0xFFFFFF, NAME = 0xFFE9C46A;
    static final int BUTTON = 0xFFC8C8C8, HOVER = 0xFFFFF014;

    private Talk.Open talk;
    private List<FormattedCharSequence> rows = List.of();
    private final List<Button> buttons = new ArrayList<>();
    private int left, width2, height2;

    private record Button(Talk.Option option, int x, int y, int w) {
        boolean over(double mx, double my) { return mx >= x - 2 && mx <= x + w + 2 && my >= y - 2 && my <= y + 11; }
    }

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
        width2 = Math.min(MAX_WIDTH, width - 20);
        left = (width - width2) / 2;
        rows = font.split(talk.line(), width2 - 2 * PAD);
        List<Talk.Option> all = new ArrayList<>(talk.options());
        all.add(new Talk.Option(Talk.CLOSE, Component.translatable("exile_core.talk.close")));
        buttons.clear();
        int y = TOP + PAD + ROW + rows.size() * ROW + 6;
        int x = left + PAD;
        for (Talk.Option o : all) {
            int w = font.width(o.label()) + (o.icons().isEmpty() ? 0 : 2 + o.icons().size() * 10);
            if (x + w > left + width2 - PAD && x > left + PAD) {
                x = left + PAD;
                y += ROW + 4;
            }
            buttons.add(new Button(o, x, y, w));
            x += w + BUTTON_GAP;
        }
        height2 = y + ROW + PAD - TOP;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(left - 1, TOP - 1, left + width2 + 1, TOP + height2 + 1, EDGE);
        g.fill(left, TOP, left + width2, TOP + height2, PANEL);
        g.drawString(font, talk.name(), left + PAD, TOP + PAD, NAME, true);
        int y = TOP + PAD + ROW + 2;
        for (FormattedCharSequence row : rows) {
            g.drawString(font, row, left + PAD, y, TEXT, true);
            y += ROW;
        }
        for (Button b : buttons) {
            int colour = b.over(mx, my) ? HOVER : BUTTON;
            g.drawString(font, b.option().label(), b.x(), b.y(), colour, true);
            int ix = b.x() + font.width(b.option().label()) + 2;
            for (ItemStack icon : b.option().icons()) {
                g.pose().pushPose();
                g.pose().translate(ix, b.y() - 1, 0);
                g.pose().scale(0.625f, 0.625f, 1f);
                g.renderItem(icon, 0, 0);
                g.renderItemDecorations(font, icon, 0, 0);
                g.pose().popPose();
                ix += 10;
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {} // the world stays in view, unblurred

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) for (Button b : buttons) {
            if (b.over(mx, my)) {
                press(b.option());
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int n = key - GLFW.GLFW_KEY_1;
        if (n >= 0 && n < 9 && n < buttons.size()) {
            press(buttons.get(n).option());
            return true;
        }
        return super.keyPressed(key, scan, mods);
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
                || mc.player.distanceToSqr(speaker) > (Talk.REACH + 2) * (Talk.REACH + 2)) onClose();
    }

    @Override
    public void onClose() {
        PacketDistributor.sendToServer(new Talk.Choose(talk.speaker(), Talk.CLOSE));
        super.onClose();
    }
}
