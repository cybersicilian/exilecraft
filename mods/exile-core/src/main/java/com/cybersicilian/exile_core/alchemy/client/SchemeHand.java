package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile.rules.alchemy.AlchemyConfig;
import com.cybersicilian.exile.rules.alchemy.AlchemyIngredient;
import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.alchemy.CauldronView;
import com.cybersicilian.exile_core.alchemy.HandTable;
import com.cybersicilian.exile_core.alchemy.MortarItem;
import com.cybersicilian.exile_core.skills.FightSync;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Ghosts of what the thing in your hand would do, drawn faint on the scheme before you do it (Ian, 2026-12-03: "like
 * Potion Craft", "nice to use"): an ingredient's path from where the queued one ends, at its grind; a salt's turn of
 * the marker about the centre; a ladle's pull toward it; and with the paddle, where one stroke leaves the brew on the
 * path. They come with the queued path itself, from Alchemy 10 ({@code AlchemySkill.previewsPath}). A line turns red
 * where it would cross a curdle you can see, depth included. Salt Sense (#2421, "Two salts ahead") carries a salt's
 * ghost on, fainter, to where a second pinch of the same salt would land, so a two-salt turn can be planned.
 */
final class SchemeHand {
    static final int GHOST = 0xA03B2414;
    /** The second salt's leg (Salt Sense): the same ink, fainter. */
    static final int GHOST_FAR = 0x583B2414;
    private static final AlchemyConfig CFG = AlchemyConfig.DEFAULTS;

    private SchemeHand() {}

    /** Where the hand's ghost leaves the brew (depth included), or null when it holds nothing that moves it. */
    static Vec3 draw(GuiGraphics g, CauldronView v, SchemeChart.Plot p, Curdles curdles, Player player) {
        Vec3 out = ghost(g, v, p, curdles, player.getMainHandItem());
        return out != null ? out : ghost(g, v, p, curdles, player.getOffhandItem());
    }

    private static Vec3 ghost(GuiGraphics g, CauldronView v, SchemeChart.Plot p, Curdles curdles, ItemStack held) {
        if (held.isEmpty()) return null;
        Vec3 marker = new Vec3(v.markerX(), v.markerY(), v.markerZ());
        List<Vec3> path = path(v);
        if (held.is(AlchemyRegistry.PADDLE.get())) return stroke(g, p, marker, path, v.stir());
        if (held.is(AlchemyRegistry.LADLE.get())) {
            double len = marker.length();
            if (len < 1e-3) return null;
            return trail(g, p, curdles, List.of(marker, marker.scale(1 - Math.min(CFG.ladleStep(), len) / len)));
        }
        HandTable.Entry e = HandTable.of(held);
        if (e == null) return null;
        if (e.salt()) {   // the marker swings about the centre
            Vec3 end = trail(g, p, curdles, turn(marker, e.degrees()), GHOST);
            if (FightSync.clientHas(FightSync.SALT_SENSE)) trail(g, p, curdles, turn(end, e.degrees()), GHOST_FAR);
            return end;
        }
        List<Vec3> pts = new ArrayList<>();   // the ingredient's path, from where the queued one ends
        Vec3 at = path.isEmpty() ? marker : path.get(path.size() - 1);
        pts.add(at);
        double k = AlchemyIngredient.scaleFor(MortarItem.grind(held), CFG);
        for (Vec3 leg : e.legs()) pts.add(at = at.plus(leg.scale(k)));
        return trail(g, p, curdles, pts);
    }

    /** A salt's arc about the vertical axis from {@code from}, as {@code AlchemyCauldron.salt} turns the marker. */
    private static List<Vec3> turn(Vec3 from, double degrees) {
        int n = Math.max(6, (int) Math.ceil(Math.abs(degrees) / 5));
        List<Vec3> pts = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; i++) pts.add(from.rotate(degrees * i / n));
        return pts;
    }

    /** A dashed ghost line through the points, with a hollow ring where it ends. */
    private static Vec3 trail(GuiGraphics g, SchemeChart.Plot p, Curdles curdles, List<Vec3> pts) {
        return trail(g, p, curdles, pts, GHOST);
    }

    private static Vec3 trail(GuiGraphics g, SchemeChart.Plot p, Curdles curdles, List<Vec3> pts, int ink) {
        for (int i = 1; i < pts.size(); i++) {
            Vec3 a = pts.get(i - 1), b = pts.get(i);
            SchemeChart.line(g, p.x((float) a.x()), p.y((float) a.y()), p.x((float) b.x()), p.y((float) b.y()),
                    curdles.ink(a, b, ink), 2);
        }
        Vec3 end = pts.get(pts.size() - 1);
        SchemeChart.endRing(g, p.x((float) end.x()), p.y((float) end.y()), ink);
        return end;
    }

    /** Where one stroke of the paddle, {@code step} map units along the queued path, leaves the brew. */
    private static Vec3 stroke(GuiGraphics g, SchemeChart.Plot p, Vec3 marker, List<Vec3> path, float step) {
        if (path.isEmpty() || step <= 0) return null;
        Vec3 at = marker;
        double left = step;
        for (Vec3 vertex : path) {
            double d = at.distance(vertex);
            if (d >= left) {
                at = at.lerp(vertex, left / d);
                left = 0;
                break;
            }
            left -= d;
            at = vertex;
        }
        SchemeChart.endRing(g, p.x((float) at.x()), p.y((float) at.y()), SchemeChart.INK);
        return at;
    }

    /** The queued path's vertices, in map units. */
    static List<Vec3> path(CauldronView v) {
        int[] q = v.path();
        List<Vec3> out = new ArrayList<>(q.length / CauldronView.POINT);
        for (int i = 0; i + CauldronView.POINT - 1 < q.length; i += CauldronView.POINT) {
            out.add(new Vec3(q[i] / 100.0, q[i + 1] / 100.0, q[i + 2] / 100.0));
        }
        return out;
    }

    /** The curdles you can see, so a line turns red where it would cross one: on the plan, and only if its depth meets it. */
    record Curdles(int[] c, SchemeChart.Plot p) {
        SchemeChart.Ink ink(Vec3 a, Vec3 b, int base) {
            List<int[]> hit = new ArrayList<>();
            for (int i = 0; i + CauldronView.CURDLE - 1 < c.length; i += CauldronView.CURDLE) {
                if (c[i + 4] == 0) continue;   // keyed to a reagent this brew lacks: it spoils nothing
                Vec3 centre = new Vec3(c[i] / 100.0, c[i + 1] / 100.0, c[i + 2] / 100.0);
                double r = c[i + 3] / 100.0;
                if (!crosses(a, b, centre, r)) continue;
                hit.add(new int[]{p.x((float) centre.x()), p.y((float) centre.y()), Math.round((float) r * p.k())});
            }
            if (hit.isEmpty()) return (x, y) -> base;
            return (x, y) -> {
                for (int[] h : hit) {
                    int dx = x - h[0], dy = y - h[1];
                    if (dx * dx + dy * dy <= h[2] * h[2]) return SchemeChart.CURDLE;
                }
                return base;
            };
        }

        private static boolean crosses(Vec3 a, Vec3 b, Vec3 centre, double r) {
            Vec3 ab = b.minus(a);
            double len2 = ab.dot(ab);
            double t = len2 < 1e-9 ? 0 : Math.max(0, Math.min(1, centre.minus(a).dot(ab) / len2));
            return a.lerp(b, t).distance(centre) <= r;
        }
    }
}
