package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile_core.company.CompanyNet;
import com.cybersicilian.exile_core.company.client.CompanyClient;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPin;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPlaces.Mark;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasView;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A ring for you, blue diamonds for companions, pennants for ink. Keep every name when symbols coincide. */
final class AtlasSymbols {
    private static final int INK = 0xFF22150B, PAPER = 0xFFFFF4CF, RED = 0xFFBB392A;
    private static final int BLUE = CompassBar.ALLY | 0xFF000000;

    private AtlasSymbols() {}

    static Component text(String id, Object... args) {
        return Component.translatable("screen.exile_wilderness.atlas." + id, args);
    }

    static List<Component> draw(GuiGraphics g, AtlasView view, LocalPlayer player, ItemStack atlas,
                                int mx, int my, boolean mini, float tick) {
        String dim = player.level().dimension().location().toString();
        int[] p = view.plate();
        boolean hover = !mini && mx >= p[0] && my >= p[1] && mx < p[2] && my < p[3];
        List<Component> tips = hover ? new ArrayList<>() : List.of();
        var pose = g.pose();
        pose.pushPose();
        pose.translate(0, 0, 65);
        var pins = AtlasPin.read(atlas);
        for (var pin : pins) {
            if (!pin.dimension().equals(dim)) continue;
            int x = (int) Math.round(view.x(pin.x() + 0.5)), y = (int) Math.round(view.y(pin.z() + 0.5));
            if (x < p[0] || x >= p[2] || y < p[1] || y >= p[3]) continue;
            int h = mini ? 5 : 8;
            g.fill(x - 1, y - h, x + 2, y + 1, INK);
            g.fill(x, y - h, x + 1, y, PAPER);
            g.fill(x, y - h, x + h, y - h / 2, INK);
            g.fill(x + 1, y - h + 1, x + h - 1, y - h / 2 - 1, 0xFFFF6654);
        }

        double px = mini ? view.cx() : player.getX(), pz = mini ? view.cz() : player.getZ();
        Mark self = view.locate(px, pz, mini ? 5 : 9);
        boolean compass = Survey.carries(player, Instrument.COMPASS);
        if (hover && near(self, mx, my)) tips.add(text("you"));
        var groups = view.groups(CompanyClient.marks(), CompanyNet.Mark::x, CompanyNet.Mark::z, mini ? 4 : 8);
        for (var group : groups) {
            Mark at = group.at();
            int x = Math.round(at.x()), y = Math.round(at.y());
            int color = group.members().getFirst().flare() ? 0xFFFFAB43 : BLUE;
            if (hover && near(at, mx, my)) {
                for (var member : group.members()) tips.add(range(member.name(), member.x() - px, member.z() - pz));
            }
            boolean together = near(at, self.x(), self.y());
            if (!at.inside()) {
                pointer(g, view, at, color, mini);
            } else {
                int r = together ? (mini ? 6 : 9) : (mini ? 2 : 4);
                // Two rotated squares give the diamond a one-pixel outline at any GUI scale.
                pose.pushPose();
                pose.translate(x, y, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(45));
                g.fill(-r, -r, r, r, INK);
                g.fill(1 - r, 1 - r, r - 1, r - 1, color);
                pose.popPose();
            }
            if (group.members().size() > 1) {
                int bx = x + (x > (p[0] + p[2]) / 2 ? -1 : 1) * (mini ? 4 : together ? 12 : 8);
                if (mini) {
                    g.fill(bx - 2, y - 2, bx + 3, y + 3, INK);
                    g.fill(bx - 1, y, bx + 2, y + 1, PAPER);
                    g.fill(bx, y - 1, bx + 1, y + 2, PAPER);
                } else {
                    var font = Minecraft.getInstance().font;
                    String count = Integer.toString(group.members().size());
                    int half = (font.width(count) + 1) / 2;
                    g.fill(bx - half - 1, y - 5, bx + half + 1, y + 5, INK);
                    g.drawString(font, count, bx - half, y - 4, PAPER, false);
                }
            }
        }
        PartyInk.draw(g, view, dim, px, pz, player.level().getGameTime(), mini, hover, mx, my, tips);
        if (hover) {
            AtlasPin pin = view.hit(pins, dim, mx, my);
            if (pin != null) {
                int x = (int) Math.round(view.x(pin.x() + 0.5));
                int y = (int) Math.round(view.y(pin.z() + 0.5));
                PartyInk.circle(g, x, y, pin.radius() * view.ppb(), PAPER);
                tips.add(range(pin.name(), pin.x() + 0.5 - px, pin.z() + 0.5 - pz));
                tips.add(PartyInk.accuracy(pin.radius()));
                if (Minecraft.getInstance().screen instanceof AtlasScreen && AtlasPinScreen.unlocked()) tips.add(text("edit_hint"));
            }
        }
        if (!self.inside()) {
            pointer(g, view, self, RED, mini);
        } else if (compass) {
            Minimap.arrow(g, self.x(), self.y(), player.getViewYRot(tick));
        } else {
            int x = Math.round(self.x()), y = Math.round(self.y()), r = mini ? 3 : 5;
            for (int dy = -r; dy <= r; dy++) {
                int dx = (int) Math.sqrt(r * r + r - dy * dy);
                g.fill(x - dx, y + dy, x + dx + 1, y + dy + 1, INK);
                if (Math.abs(dy) < r) g.fill(x - dx + 1, y + dy, x + dx, y + dy + 1, PAPER);
            }
            g.fill(x - 1, y - 1, x + 2, y + 2, RED);
        }
        pose.popPose();
        if (mini && compass) {
            int north = (p[0] + p[2]) / 2;
            g.fill(north, p[1] - 2, north + 1, p[1] + 2, RED);
        }
        return tips;
    }

    private static Component range(String name, double dx, double dz) {
        return text("range", name, Math.round(Math.hypot(dx, dz)));
    }

    private static boolean near(Mark at, float x, float y) {
        return Math.abs(x - at.x()) <= 6 && Math.abs(y - at.y()) <= 6;
    }

    static void pointer(GuiGraphics g, AtlasView view, Mark at, int color, boolean mini) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(at.x(), at.y(), 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(at.y() - view.y(view.cz()), at.x() - view.x(view.cx()))));
        int size = mini ? 3 : 5;
        for (int i = 0; i <= size; i++) {
            int x = size / 2 - i;
            g.fill(x, -i, x + 1, i + 1, INK);
            if (i > 0 && i < size) g.fill(x, 1 - i, x + 1, i, color);
        }
        pose.popPose();
    }
}
