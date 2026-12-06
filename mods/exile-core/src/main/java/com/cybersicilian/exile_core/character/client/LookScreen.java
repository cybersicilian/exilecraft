package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.client.perf.CoversWorld;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Edits only the awake character's look; closing leaves it unchanged. */
final class LookScreen extends Screen implements CoversWorld {
    private final CharacterNet.LookView view;
    private final Draft draft;
    private final LookPage look;
    private final Figure figure = new Figure();
    private boolean turning;
    private int leftW;

    LookScreen(CharacterNet.LookView view) {
        super(Component.translatable("exile_core.sleepers.edit_look"));
        this.view = view;
        draft = new Draft(view);
        look = new LookPage(draft);
    }

    @Override protected void init() {
        leftW = Math.min(210, Math.max(120, (width - 40) / 2));
        look.rows.place(20, 42, leftW, height - 82);
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(20, height - 30, 80, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            if (!draft.look.wellFormed()) return;
            PacketDistributor.sendToServer(new CharacterNet.EditLook(view.character(), draft.look));
            onClose();
        }).bounds(width - 100, height - 30, 80, 20).build());
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, CreationScreen.LEATHER_DARK);
        g.fill(10, 10, width - 10, height - 10, PAPER_EDGE);
        g.fill(11, 11, width - 11, height - 11, PAPER);
        g.drawString(font, title, 20, 20, INK, false);
        look.render(g, font, mx, my);
        int cx = (20 + leftW + width - 20) / 2, feet = height - 65;
        int tall = Math.max(20, Math.min((feet - 50) * 7 / 10, (width - leftW - 60) * 3 / 2));
        figure.render(g, draft.look, Draft.kit().build(draft.speciesId(), draft.look), Map.of(), cx, feet, tall,
                view.scale(), mx, my, (Util.getMillis() % 3_600_000L) / 50f);
        String hint = Component.translatable("exile_core.creation.turn").getString();
        g.drawString(font, hint, cx - font.width(hint) / 2, feet + 5, FADED, false);
        if (look.rows.hovered != null) g.drawString(font, look.rows.hovered, 20 + leftW + 10, height - 45, INK, false);
        super.render(g, mx, my, pt);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (look.rows.mouseClicked(x, y) || super.mouseClicked(x, y, button)) return true;
        turning = x > 20 + leftW && y >= 42 && y < height - 40;
        return turning;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (turning) { figure.drag(dx); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        turning = false;
        return super.mouseReleased(x, y, button);
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        return look.rows.mouseScrolled(x, y, dy) || super.mouseScrolled(x, y, dx, dy);
    }
    @Override public boolean isPauseScreen() { return false; }
}
