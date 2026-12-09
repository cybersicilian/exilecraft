package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile.rules.defence.Readiness;
import com.cybersicilian.exile_command.net.DefenceView;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The weak points layer (#1908; L toggles it, shown by default): the town's edge as its raiders read it. Each of the
 * eight stretches is an arc where its barrier stands (where nothing stands, out at {@link #OPEN_RING}), red where a
 * coming role is drawn to it, amber where another role would be, green where none is, with the icons of the roles it is
 * open to; a chevron marks the side the next wave strikes, each role's icon stands where it aims, turrets with nothing
 * to fire pulse, and the rally banner stands where the town gathers.
 */
final class DefenceLayer {
    static final int RED = 0xE0FF5050, AMBER = 0xE0FFB030, GREEN = 0x9055DD55, DRY = 0xFFFFB030, RALLY = 0xFFFFFFFF;
    /** Where an unbarred stretch is drawn: blocks from the town's middle. */
    static final int OPEN_RING = 40;
    private static final int ARC_POINTS = 12, MAX_ICONS = 3;
    private static boolean shown = true;

    private DefenceLayer() {
    }

    static void toggle() {
        shown = !shown;
    }

    static boolean shown() {
        return shown;
    }

    static void render(GuiGraphics g, int w, int h) {
        DefenceView v = UnitBook.defence();
        Level level = Minecraft.getInstance().level;
        if (!shown || level == null) return;
        if (v.fronts().size() == Approach.SIDES) edge(g, w, h, level, v);
        v.aims().forEach((role, at) -> icon(g, w, h, Vec3.atBottomCenterOf(at).add(0, 1.2, 0), List.of(role)));
        boolean pulse = Util.getMillis() / 300 % 2 == 0;
        if (pulse) for (BlockPos p : v.dry()) Draw.ring(g, w, h, Vec3.atBottomCenterOf(p).add(0, 0.05, 0), 0.9, DRY);
        v.rally().ifPresent(p -> {
            Draw.ring(g, w, h, Vec3.atBottomCenterOf(p).add(0, 0.05, 0), 1.5, RALLY);
            double[] s = TacticalView.project(Vec3.atBottomCenterOf(p).add(0, 2, 0), w, h);
            if (s != null) g.renderItem(new ItemStack(Items.RED_BANNER), (int) s[0] - 8, (int) s[1] - 8);
        });
    }

    /** The eight arcs, their open roles and the strike side's chevron. */
    private static void edge(GuiGraphics g, int w, int h, Level level, DefenceView v) {
        Set<RaidRole> focus = v.named();
        BlockPos c = v.center();
        double half = Math.PI / Approach.SIDES;
        for (int s = 0; s < Approach.SIDES; s++) {
            double a = Approach.angle(v.first(), s);
            int barrier = s < v.barriers().size() ? v.barriers().get(s) : -1;
            double r = barrier >= 0 ? barrier + 0.5 : OPEN_RING;
            List<RaidRole> open = new ArrayList<>(Readiness.open(v.fronts().get(s), List.of(RaidRole.values())));
            open.removeIf(role -> !Readiness.answer(role).onWall());
            boolean hot = open.stream().anyMatch(focus.isEmpty() ? role -> true : focus::contains);
            int color = hot ? RED : open.isEmpty() ? GREEN : AMBER;
            Vec3 prev = null;
            for (int i = 0; i <= ARC_POINTS; i++) {
                Vec3 p = on(level, c, a - half + 2 * half * i / ARC_POINTS, r);
                if (prev != null) Draw.path(g, w, h, prev, p, color);
                prev = p;
            }
            List<RaidRole> marked = focus.isEmpty() ? open : open.stream().filter(focus::contains).toList();
            if (!marked.isEmpty()) icon(g, w, h, on(level, c, a, r).add(0, 1.5, 0), marked);
            if (s == v.side()) chevron(g, w, h, level, c, a, r);
        }
    }

    /** Two strokes pointing in at the stretch from beyond it. */
    private static void chevron(GuiGraphics g, int w, int h, Level level, BlockPos c, double a, double r) {
        Vec3 tip = on(level, c, a, r + 3);
        for (double d = -0.12; d <= 0.12; d += 0.24) Draw.path(g, w, h, on(level, c, a + d, r + 10), tip, RED);
        Draw.path(g, w, h, on(level, c, a, r + 12), tip, RED);
    }

    /** Up to {@link #MAX_ICONS} role icons side by side, centred over {@code at}. */
    private static void icon(GuiGraphics g, int w, int h, Vec3 at, List<RaidRole> roles) {
        double[] s = TacticalView.project(at, w, h);
        if (s == null) return;
        List<RaidRole> some = new ArrayList<>(roles.subList(0, Math.min(MAX_ICONS, roles.size())));
        int x = (int) s[0] - some.size() * 5, y = (int) s[1] - 4;
        g.fill(x - 1, y - 1, x + some.size() * 10, y + 9, 0x90000000);
        for (int i = 0; i < some.size(); i++) DefenceIcons.small(g, DefenceIcons.role(some.get(i)), x + i * 10, y);
    }

    /** The point {@code r} blocks out from {@code c} along {@code a} (radians, 0 east), on top of what stands there. */
    private static Vec3 on(Level level, BlockPos c, double a, double r) {
        double x = c.getX() + 0.5 + Math.cos(a) * r, z = c.getZ() + 0.5 + Math.sin(a) * r;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return new Vec3(x, y <= level.getMinBuildHeight() ? c.getY() : y + 0.1, z);
    }

    /** The compass point of stretch {@code side} ("E", "NW"), for the prep list. */
    static String point(DefenceView v, int side) {
        String[] names = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};
        double a = Approach.angle(v.first(), side);
        return names[Math.floorMod((int) Math.round(a / (Math.PI / 4)), 8)];
    }

    /** Where stretch {@code side}'s barrier stands, for the prep list to look at. */
    static Vec3 stretch(DefenceView v, int side) {
        Level level = Minecraft.getInstance().level;
        int barrier = side < v.barriers().size() ? v.barriers().get(side) : -1;
        double r = barrier >= 0 ? barrier + 0.5 : OPEN_RING;
        double a = Approach.angle(v.first(), side);
        return level == null ? Vec3.atCenterOf(v.center()) : on(level, v.center(), a, r);
    }
}
