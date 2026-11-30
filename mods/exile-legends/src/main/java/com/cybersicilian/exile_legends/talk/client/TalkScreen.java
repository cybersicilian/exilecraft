package com.cybersicilian.exile_legends.talk.client;

import com.cybersicilian.exile_legends.talk.TalkNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** A slip of parchment with what you could say; picking a line says it and closes the slip. */
public final class TalkScreen extends Screen {
    private static final int PAPER = 0xFFE8D9B0, EDGE = 0xFF6B5433, INK = 0xFF3B2A17;
    private static final int W = 180, ROW = 22;
    private final TalkNet.Open offer;

    private TalkScreen(TalkNet.Open offer) {
        super(Component.literal(offer.name()));
        this.offer = offer;
    }

    public static void open(TalkNet.Open offer) {
        Minecraft.getInstance().setScreen(new TalkScreen(offer));
    }

    private int top() {
        return (height - (offer.options().size() * ROW + 24)) / 2;
    }

    @Override
    protected void init() {
        int y = top() + 20;
        for (String id : offer.options()) {
            addRenderableWidget(Button.builder(Component.translatable("exile_legends.talk.option." + id), b -> {
                PacketDistributor.sendToServer(new TalkNet.Choose(offer.entity(), id));
                onClose();
            }).bounds((width - W) / 2 + 8, y, W - 16, ROW - 2).build());
            y += ROW;
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = (width - W) / 2, y = top(), h = offer.options().size() * ROW + 24;
        g.fill(x - 1, y - 1, x + W + 1, y + h + 1, EDGE);
        g.fill(x, y, x + W, y + h, PAPER);
        g.drawString(font, title, (width - font.width(title)) / 2, y + 6, INK, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
