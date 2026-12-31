package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile_command.client.DistrictTray.Shown;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The terrain and the flat district map share one placement and one legend. */
final class ZoneNames {
    record Tag(MapCaptions.Bounds box, int district) {}

    static List<Tag> draw(GuiGraphics g, Font font, ZoneMesh mesh, MapCaptions captions, List<Shown> book,
                          Predicate<Shown> active, boolean zoning, int w, DistrictMap map) {
        var anchors = new ArrayList<Anchor>();
        for (Shown d : book) {
            var pin = mesh.pin(d.plot(), captions);
            if (pin != null) anchors.add(new Anchor(d, pin.x(), pin.y(), pin, active.test(d), d.mark().color()));
        }
        anchors.sort(java.util.Comparator.comparingInt(Anchor::order).thenComparingInt(a -> a.d.view().id()));
        var placed = new ArrayList<Caption>();
        boolean wings = map != null && map.box().folded() && margins(anchors, placed, map, book);
        if (!wings) for (var a : anchors) {
            int rank = a.d.view().priority();
            // Hover changes ink only. Neither the size nor the placement order may depend on focus.
            boolean priority = rank == 0 || rank > 0 && zoning && rank != WorkPriority.NORMAL.number;
            Predicate<MapCaptions.Bounds> fits = box -> mesh.clearFor(a.d.plot(), box);
            int extra = priority ? 14 : 0;
            String text = a.d.view().name();
            int maximum = Math.min(150, w / 3);
            if (font.width(text) > maximum) text = font.plainSubstrByWidth(text, maximum - font.width("…")) + "…";
            int width = font.width(text) + 33 + extra;
            // A narrow perspective need not hide the plot's name. It can extend over unassigned
            // ground, but never over another order. Prefer the exact name, then a unique short one.
            if (a.pin.fits(width) || map == null && w >= 450 && a.pin.height() >= 21) {
                var label = map==null ? captions.anchored(a.x,a.y,width,16,fits)
                        : captions.centred(a.x, a.y, width, 16, fits);
                if (label.isPresent()) {
                    placed.add(new Caption(a, label.get(), text, priority));
                    continue;
                }
            }
            if (map == null && a.pin.height()>=12) {
                String brief = distinct(a.d,book);
                int shortWidth = font.width(brief) + 33 + extra;
                if (!brief.isBlank() && shortWidth < width && shortWidth < w/4) {
                    var box = captions.anchored(a.x, a.y, shortWidth, 16, fits);
                    if (box.isPresent()) {
                        placed.add(new Caption(a,box.get(),brief,priority));
                        continue;
                    }
                }
            }
            if (map == null && w>=288) {
                String token=direction(distinct(a.d,book));
                if (!token.isBlank()) {
                    var box=captions.anchored(a.x,a.y,31+font.width(token)+extra,16,fits);
                    if (box.isPresent()) {
                        placed.add(new Caption(a,box.get(),token,priority));
                        continue;
                    }
                }
            }
            captions.at(a.x, a.y, 30 + extra, 16, fits).ifPresent(b -> placed.add(new Caption(a, b, "", priority)));
        }
        // Draw connectors first, so they can never strike through another name.
        for (var c : placed) {
            if (wings) {
                int tx = c.b.x() > c.a.x ? c.b.x() : c.b.x() + c.b.w();
                leader(g, c.a.x, c.a.y, tx, c.b.mid(), c.a.color, c.a.focus);
            } else if (c.b.mid() != c.a.y) {
                int x = c.a.x, y = c.a.y;
                g.fill(x - 1, Math.min(y, c.b.mid()), x + 2, Math.max(y, c.b.mid()) + 1, ZoneMark.INK);
                g.fill(x, Math.min(y, c.b.mid()), x + 1, Math.max(y, c.b.mid()) + 1, c.a.color);
                g.fill(x - 1, y - 1, x + 2, y + 2, c.a.color);
            }
        }
        for (var c : placed) {
            var b = c.b;
            int x = b.x(), y = b.y();
            g.fill(x, y, x + b.w(), y + b.h(), c.a.focus ? TownInk.SELECT : 0xED120D0A);
            g.fill(x, y + 1, x + 2, y + b.h() - 1, c.a.color);
            ZoneLayer.seal(g, c.a.d.mark(), x + 22, b.mid());
            if (c.priority) TownInk.priority(g, font, x + b.w() - 15, y, 14, b.h(),
                    WorkPriority.fromNumber(c.a.d.view().priority()), true, false);
            if (c.a.focus) g.renderOutline(x, y, b.w(), b.h(), TownInk.GOLD);
            FieldGlyph.of(c.a.d.kind()).center(g, x + 9, b.mid());
            if (!c.text.isEmpty()) {
                int space = b.w() - 31 - (c.priority ? 14 : 0);
                String name = c.text;
                if (font.width(name) > space) {
                    String suffix = " " + Component.translatable("district.exile_command." + c.a.d.kind().id()).getString();
                    if (name.endsWith(suffix)) name = name.substring(0, name.length() - suffix.length());
                }
                TownInk.label(g, font, name, x + 29, b.mid() - 4, space, c.a.focus ? TownInk.GOLD : TownInk.INK);
            }
        }
        return placed.stream().map(c -> new Tag(c.b, c.a.d.view().id())).toList();
    }

    /** At minimum GUI size the world itself can be narrower than one name. Use the two
     * empty margins as a legend. Sort by longitude, then north to south on each side. */
    private static boolean margins(List<Anchor> anchors, List<Caption> out, DistrictMap map, List<Shown> plots) {
        var b = map.box();
        int capacity = (b.height() - 2) / 18;
        if (anchors.isEmpty() || anchors.size() > 2 * capacity || map.step() > 4) return false;
        double span = 0;
        for (var p : plots) for (var edge : p.plot().sides()) span = Math.max(span, Math.abs(edge.x() - map.cx()));
        int width = Math.min(152, (int) (b.width() / 2 - span * map.step()) - 15);
        if (width < 56) return false;
        anchors.sort(java.util.Comparator.comparingInt(Anchor::x).thenComparingInt(a -> a.d.view().id()));
        int split = 0;
        while (split < anchors.size() && anchors.get(split).x < (b.left() + b.right()) / 2) split++;
        split = Math.clamp(split, Math.max(0, anchors.size() - capacity), Math.min(anchors.size(), capacity));
        side(anchors.subList(0, split), out, b, b.left() + 4, width);
        side(anchors.subList(split, anchors.size()), out, b, b.right() - 4 - width, width);
        return true;
    }

    private static void side(List<Anchor> list, List<Caption> out, DistrictMap.Frame frame, int x, int width) {
        list.sort(java.util.Comparator.comparingInt(Anchor::y).thenComparingInt(a -> a.d.view().id()));
        int start = frame.north() + 2;
        for (int i = 0; i < list.size(); i++) {
            var a = list.get(i);
            int y = Math.clamp(a.y - 8, start, frame.south() - 18 * (list.size() - i));
            var b = new MapCaptions.Bounds(x, y, width, 16);
            out.add(new Caption(a, b, a.d.view().name(), a.d.view().priority() == 0));
            start = y + 18;
        }
    }

    private static void leader(GuiGraphics g, int x, int y, int tx, int ty, int color, boolean focus) {
        int ink = focus ? TownInk.GOLD : 0xAA000000 | (color & 0xFFFFFF);
        int n = Math.max(Math.abs(tx - x), Math.abs(ty - y));
        for (int i = 0; i < n; i++) {
            int px = x + Math.round((tx - x) * i / (float)n);
            int py = y + Math.round((ty - y) * i / (float)n);
            g.fill(px, py, px + 1, py + 1, ink);
        }
        g.fill(x - 2, y - 2, x + 3, y + 3, ZoneMark.INK);
        g.fill(x - 1, y - 1, x + 2, y + 2, ink);
    }

    /** Only shorten the standard compass words in generated names. Keep custom names intact. */
    static String direction(String stem) {
        return switch(stem) {
            case "North" -> "N"; case "Northeast" -> "NE"; case "East" -> "E";
            case "Southeast" -> "SE"; case "South" -> "S"; case "Southwest" -> "SW";
            case "West" -> "W"; case "Northwest" -> "NW"; case "Central" -> "C";
            default -> "";
        };
    }

    private static String distinct(Shown shown, List<Shown> book) {
        String name = shown.view().name().strip();
        int split = name.lastIndexOf(' ');
        if (split < 1) return "";
        String prefix = name.substring(0,split);
        for (var d : book) if (d!=shown && d.kind()==shown.kind()
                && (d.view().name().equalsIgnoreCase(prefix) || d.view().name().regionMatches(true,0,prefix+" ",0,prefix.length()+1)))
            return "";
        return prefix;
    }

    private record Anchor(Shown d, int x, int y, ZoneFootprint.Pin pin, boolean focus, int color) {
        int order() { return d.view().priority() == 0 ? 0 : 1; }
    }
    private record Caption(Anchor a, MapCaptions.Bounds b, String text, boolean priority) {}
}
