package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TownView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The town layer of the strategy bar (#2440; Y toggles it, off by default): where the town's labour goes. Each work
 * station is a ring (green while a hand works it, amber while its hand is short of inputs, grey while nobody does) with
 * a head over a worked one; each typed room's floor is outlined in its type's colour, and a free bedroom carries a bed.
 * The bar's figures (people and beds, mood, tier) come from the same readout ({@link TownView}).
 */
public final class TownLayer {
    static final int WORKED = 0xE055DD55, SHORT = 0xE0FFB030, IDLE = 0xA0A0A0A0;
    private static boolean shown;
    private static TownView view = TownView.NONE;

    private TownLayer() {}

    /** The server's readout, kept while a view is open. */
    public static void received(TownView msg) {
        if (TacticalView.active) view = msg;
    }

    static TownView view() {
        return view;
    }

    /** The view closed: forget the town. */
    static void end() {
        view = TownView.NONE;
    }

    static void toggle() {
        shown = !shown;
    }

    static boolean shown() {
        return shown;
    }

    static void render(GuiGraphics g, int w, int h) {
        if (!shown) return;
        TownView v = view;
        for (TownView.Room r : v.rooms()) room(g, w, h, r);
        for (TownView.Station s : v.stations()) {
            Vec3 c = Vec3.atBottomCenterOf(s.at()).add(0, 1.05, 0);
            int color = switch (s.state()) {
                case WORKED -> WORKED;
                case SHORT -> SHORT;
                case IDLE -> IDLE;
            };
            Draw.ring(g, w, h, c, 0.7, color, 12);
            if (s.state() == TownView.State.IDLE) continue;
            double[] p = TacticalView.project(c.add(0, 1.2, 0), w, h);
            if (p != null) DefenceIcons.small(g, new ItemStack(Items.PLAYER_HEAD), (int) p[0] - 4, (int) p[1] - 4);
        }
    }

    /** A room's floor outline in its type's colour, with a bed in a free bedroom. */
    private static void room(GuiGraphics g, int w, int h, TownView.Room r) {
        int color = color(r.type());
        double y = r.min().getY() + 0.05;
        Vec3 a = new Vec3(r.min().getX(), y, r.min().getZ()), b = new Vec3(r.max().getX() + 1, y, r.min().getZ()),
                c = new Vec3(r.max().getX() + 1, y, r.max().getZ() + 1), d = new Vec3(r.min().getX(), y, r.max().getZ() + 1);
        Draw.path(g, w, h, a, b, color);
        Draw.path(g, w, h, b, c, color);
        Draw.path(g, w, h, c, d, color);
        Draw.path(g, w, h, d, a, color);
        if (!r.freeBed()) return;
        double[] p = TacticalView.project(a.lerp(c, 0.5).add(0, 0.5, 0), w, h);
        if (p != null) g.renderItem(new ItemStack(Items.WHITE_BED), (int) p[0] - 8, (int) p[1] - 8);
    }

    /** A room type's colour: homes blue, food warm, work grey, the watch red, the town's seats gold. */
    static int color(String type) {
        return switch (type) {
            case "bedroom" -> 0xD05A9BFF;
            case "kitchen", "tavern", "farmhouse" -> 0xD0FF9A3C;
            case "workshop", "storehouse" -> 0xD0B0B0B0;
            case "guardhouse", "cell" -> 0xD0FF5050;
            case "command_post", "town_hall", "market_hall" -> 0xD0FFD27F;
            case "study", "shrine", "clinic", "museum" -> 0xD0C08CFF;
            default -> 0x90FFFFFF;
        };
    }
}
