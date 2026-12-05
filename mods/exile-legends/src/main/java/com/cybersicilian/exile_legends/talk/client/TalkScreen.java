package com.cybersicilian.exile_legends.talk.client;

import com.cybersicilian.exile_core.ui.client.dusk.TalkBox;
import com.cybersicilian.exile_legends.talk.TalkNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** What you could say to someone, in the pack's talk box ({@link TalkBox}); picking a line says it and closes the box. */
public final class TalkScreen extends Screen {
    private final TalkNet.Open offer;
    private TalkBox box;

    private TalkScreen(TalkNet.Open offer) {
        super(Component.literal(offer.name()));
        this.offer = offer;
    }

    public static void open(TalkNet.Open offer) {
        Minecraft.getInstance().setScreen(new TalkScreen(offer));
    }

    @Override
    protected void init() {
        box = new TalkBox(font, width, height, minecraft.level == null ? null : minecraft.level.getEntity(offer.entity()), title,
                Component.empty(), offer.options().stream()
                        .map(id -> new TalkBox.Answer(Component.translatable("exile_legends.talk.option." + id))).toList());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        box.draw(g, mx, my);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {} // the world stays in view, unblurred

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return button == 0 && say(box.at(mx, my)) || super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        return key <= GLFW.GLFW_KEY_9 && say(key - GLFW.GLFW_KEY_1) || super.keyPressed(key, scan, mods);
    }

    private boolean say(int i) {
        if (i < 0 || i >= offer.options().size()) return false;
        PacketDistributor.sendToServer(new TalkNet.Choose(offer.entity(), offer.options().get(i)));
        onClose();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
