package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.BuildQueue.Mode;
import com.cybersicilian.exile_command.net.StampNetwork.Pin;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Visible work in the Build tray. A foundation marker opens that exact site, even on another page. */
final class PlannedLots {
    private PlannedLots() {}
    private static final int RADIUS = 8;

    private static double[] center(Pin pin, TacticalScreen screen) {
        if (!FogOfWar.sees(pin.middle())) return null;
        var at = pin.origin();
        return TacticalView.project(new Vec3(at.getX() + pin.width() * 0.5,
                at.getY() + 2.5, at.getZ() + pin.depth() * 0.5), screen.width, screen.height);
    }

    static void reserve(List<Pin> pins, TacticalScreen screen, MapCaptions places) {
        for (Pin pin : pins) {
            double[] p = center(pin,screen);
            if (p != null) places.reserve((int)p[0]-RADIUS,(int)p[1]-RADIUS,RADIUS*2+1,RADIUS*2+1);
        }
    }

    /** Pick the closest visible marker. Clicking beside it is still a unit selection. */
    static Pin hit(List<Pin> pins, TacticalScreen screen, double x, double y) {
        double best = RADIUS * RADIUS;
        Pin found = null;
        for (Pin pin : pins) {
            double[] at = center(pin, screen);
            if (at == null) continue;
            double dx = at[0] - x, dy = at[1] - y, d = dx * dx + dy * dy;
            if (d <= best) {
                best = d;
                found = pin;
            }
        }
        return found;
    }

    static void render(List<Pin> pins, TacticalScreen screen, GuiGraphics g, Font f, int mx, int my, boolean pick, MapCaptions labels) {
        Pin hovered = pick ? hit(pins, screen, mx, my) : null;
        if (pins.isEmpty()) return;
        var frame = ZoneLayer.lots(g, screen.width, screen.height);
        for (Pin pin : pins) {
            if (center(pin,screen) == null) continue; // Exactly the same lookout test as picking.
            var at = pin.origin();
            frame.paint(at.getX(),at.getY()+1.12,at.getZ(),pin.width(),pin.depth(),-1,
                    color(pin,hovered),false,false,labels);
        }
        g.flush();
        if (!pick) return;
        for (Pin pin : pins) {
            double[] at = center(pin, screen);
            if (at == null || screen.ground.contains(at[0],at[1])) continue;
            int x = (int) Math.round(at[0]), y = (int) Math.round(at[1]);
            if (x < 0 || y < 0 || x >= screen.width || y >= screen.height) continue;
            if (labels!=null) labels.reserve(x-RADIUS,y-RADIUS,2*RADIUS+1,2*RADIUS+1);
            badge(g,pin,x,y,color(pin,hovered));
        }
        if (hovered != null) g.renderComponentTooltip(f, List.of(StampTray.name(hovered.blueprint()),
                Component.translatable("city.exile_command.inspect")), mx, my);
    }

    private static int color(Pin pin, Pin hovered) {
        return pin == hovered ? 0xFFFFFFFF : pin.mode().held() ? 0xFFD1C8B4
                : pin.mode() == Mode.FIRST ? 0xFFFFD27F : 0xFF91DFE1;
    }

    static void badge(GuiGraphics g, Pin pin, int x, int y, int color) {
        g.fill(x-8,y-8,x+8,y+8,TownDesk.BLACK);
        g.renderOutline(x-8,y-8,16,16,color);
        var c = TownPlan.BRUSHES.stream().filter(t -> !t.plan.isEmpty() && t.plan.equals(pin.blueprint()))
                .findFirst().orElse(TownPlan.Choice.WORKS);
        c.icon(g,x,y);
        if (pin.mode() == Mode.NORMAL) return;
        // A paused site and a draft do not share a state mark.
        g.fill(x+3,y-10,x+11,y-2,TownDesk.BLACK);
        if (pin.mode() == Mode.DRAFT) g.renderOutline(x+4,y-9,6,6,color);
        else if (pin.mode() == Mode.PAUSED) {
            g.fill(x+4,y-9,x+6,y-3,color);
            g.fill(x+8,y-9,x+10,y-3,color);
        } else {
            g.fill(x+6,y-9,x+8,y-3,color);
            g.fill(x+5,y-8,x+9,y-6,color);
            g.fill(x+4,y-7,x+10,y-6,color);
        }
    }
}
