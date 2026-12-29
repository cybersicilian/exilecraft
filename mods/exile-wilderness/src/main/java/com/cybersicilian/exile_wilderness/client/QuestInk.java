package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_core.ask.QuestPins;
import com.cybersicilian.exile_core.map.MapLayers;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPlaces;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** The open map only. One edge direction, even if all three destinations are beyond the page. */
final class QuestInk {
    private static final int INK = 0xFF382110, GOLD = 0xFFFFCB52, LIGHT = 0xFFFFF2BC;

    private QuestInk() {}

    static MapLayers.Mark draw(GuiGraphics g, MapLayers.View view, int[] plate, double cx, double cz, float scale,
                               int mouseX, int mouseY, MapLayers.Mark hovered) {
        List<QuestPins.Pin> pins = QuestPins.pins(view.dimension().location());
        if (pins.isEmpty()) return hovered;
        double midX = (plate[0] + plate[2]) * 0.5, midY = (plate[1] + plate[3]) * 0.5;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(0, 0, 55);
        boolean edge = false;
        for (QuestPins.Pin pin : pins) {
            double dx = (pin.x() + 0.5 - cx) * scale, dy = (pin.z() + 0.5 - cz) * scale;
            var at = AtlasPlaces.onPlate(plate, midX + dx, midY + dy, 12);
            int x = Math.round(at.x()), y = Math.round(at.y());
            if (at.inside()) {
                seal(g, x, y, pin.letter());
            } else {
                if (edge) continue;
                edge = true;
                pose.pushPose();
                pose.translate(x, y, 0);
                pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
                for (int i = 0; i <= 4; i++) {
                    g.fill(1 - i, -i, 5 - i, i + 1, INK);
                    if (i > 0) g.fill(2 - i, 1 - i, 4 - i, i, GOLD);
                }
                pose.popPose();
            }
            if (Math.abs(mouseX - x) <= 5 && Math.abs(mouseY - y) <= 5) {
                hovered = AtlasLayers.together(hovered, new MapLayers.Mark(pin.x(), pin.z(), GOLD, ItemStack.EMPTY, pin.label()));
            }
        }
        pose.popPose();
        return hovered;
    }

    /** Sealed envelope while a reply is due, gilt exclamation once the player has a task. */
    private static void seal(GuiGraphics g, int x, int y, boolean letter) {
        if (letter) {
            g.fill(x - 5, y - 3, x + 6, y + 4, INK);
            g.fill(x - 4, y - 2, x + 5, y + 3, LIGHT);
            for (int i = 0; i < 3; i++) {
                g.fill(x - 4 + i, y - 2 + i, x - 2 + i, y - 1 + i, INK);
                g.fill(x + 3 - i, y - 2 + i, x + 5 - i, y - 1 + i, INK);
            }
            g.fill(x - 1, y, x + 2, y + 2, 0xFFA8322A);
        } else {
            g.fill(x - 2, y - 5, x + 3, y + 6, INK);
            g.fill(x - 1, y - 4, x + 2, y - 1, GOLD);
            g.fill(x, y - 1, x + 1, y + 1, GOLD);
            g.fill(x - 1, y + 3, x + 2, y + 5, GOLD);
            g.fill(x - 1, y - 4, x + 1, y - 3, LIGHT);
        }
    }
}
