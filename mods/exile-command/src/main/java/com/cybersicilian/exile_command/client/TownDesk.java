package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.client.TownPlan.Choice;
import com.cybersicilian.exile_command.net.WorkDirectory.Roll;
import com.cybersicilian.exile_core.ui.client.dusk.CivicStyle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static com.cybersicilian.exile_command.client.TownPlan.*;
import static com.cybersicilian.exile_command.client.TownInk.label;
import com.cybersicilian.exile_command.net.WorkDirectory.Face;

/** A shared ruler for the charter, a construction bill and the workforce. The caller owns actions. */
final class TownDesk {
    private TownDesk() {}
    static final int BLACK = CivicStyle.BASE, SLATE = CivicStyle.SURFACE, EVEN = CivicStyle.ROW,
            STROKE = CivicStyle.DIVIDER, GOLD = CivicStyle.ACCENT, TEXT = CivicStyle.TEXT, SOFT = CivicStyle.SECONDARY,
            BLUE = CivicStyle.LINK, GREEN = CivicStyle.POSITIVE, ORANGE = CivicStyle.CAUTION, SELECTED = CivicStyle.FOCUS;
    static Component t(String key, Object... args) { return TownInk.word("desk." + key, args); }

    record Line(String label, String value, int ink, int percent, String shortName, String brief, Face face, ZoneRank ranks) {
        static Line district(DistrictTray.Shown area) {
            var rank=com.cybersicilian.exile.rules.work.WorkPriority.fromNumber(area.view().priority());
            var label=t("priority").getString();
            var value=TownInk.rank(rank);
            return new Line(label,value,TEXT,-1,label,value,null,new ZoneRank(DistrictTray.town(),area));
        }
        Line(String label, String value, int ink, int percent, String shortName, String brief) {
            this(label,value,ink,percent,shortName,brief,null,null);
        }
        Line(String name, String value, int ink) { this(name, value, ink, -1, name, value); }
        static Line detail(String name, String value, String brief, int ink) {
            return new Line(name, value, ink, -1, name, brief);
        }
        static Line resident(String name, String trade, Face face) {
            int space=name.lastIndexOf(' ');
            String shortName=space>0 && space+1<name.length()
                    ? name.substring(0, name.offsetByCodePoints(space+1,1)) : name;
            return new Line(name,trade,face==null ? TEXT : BLUE,-1,shortName,trade,face,null);
        }
        static Line survey(String label, String brief, int seen, int need) {
            return new Line(label, seen + " / " + need, seen < need ? ORANGE : GREEN,
                    -1, brief, seen + "/" + need);
        }
        static Line progress(String name, int amount, int total) {
            return new Line(name, amount + " / " + total, amount >= total ? GREEN : BLUE,
                    total > 0 ? Math.clamp(100L * amount / total, 0, 100) : 0, name, amount+"/"+total);
        }
    }

    /** Short labels and raw values, so the same content is available to narration and pointer users. */
    record Sheet(String title, String detail, List<Line> lines, String hint, String button) {
        Sheet { lines = List.copyOf(lines); }
        List<Component> describe() {
            var out = new ArrayList<Component>();
            out.add(Component.literal(title));
            if (!detail.isBlank()) out.add(Component.literal(detail));
            for (var row : lines) out.add(Component.literal(row.label() + "   " + row.value()));
            if (!hint.isBlank()) out.add(Component.literal(hint));
            if (!button.isBlank()) out.add(Component.literal(button));
            return out;
        }
    }

    /** No color-only states. The count remains legible when no local room census exists. */
    static void header(GuiGraphics g, Font f, TownFrame b, Roll survey, String title, int hover) {
        int edge = b.top();
        g.fill(0, 0, b.width(), edge, BLACK);
        g.fill(0, edge - 1, b.width(), edge, GOLD);
        int titleHeight = edge >= 32 ? 14 : 9;
        int y = (edge - 13 - titleHeight) / 2;
        int left = b.compact() ? 5 : 10;
        int nameWidth = b.metric(0) - 2 * left;
        if (hover == 0) g.fill(1, 1, b.metric(0), edge - 1, SELECTED);
        label(g, f, survey.name(), left, y + 1, nameWidth, GOLD);
        CivicStyle.heading(g, f, title, left, y + 12, nameWidth, titleHeight, TEXT);
        var n = survey.counts();
        for (int i = 0; i < 4; i++) {
            int x = b.metric(i), w = b.metric(i + 1) - x;
            var name = t(switch (i) {
                case 0 -> "population"; case 1 -> "beds"; case 2 -> "working"; default -> "available";
            }).getString();
            int k = switch (i) {
                case 0 -> n.people(); case 1 -> n.beds(); case 2 -> n.working(); default -> n.available();
            };
            if (hover == i + 1) g.fill(x, 1, x + w, edge - 1, SELECTED);
            int pad = b.compact() ? 3 : 6;
            label(g, f, name, x + pad, y + 1, w - pad - 1, SOFT);
            int margin = 0;
            if (w >= 66) {
                var c = switch (i) {
                    case 0 -> Choice.CREW; case 1 -> Choice.BEDS; case 2 -> Choice.WORKS; default -> Choice.JOBS;
                };
                c.icon(g, x + pad + 5, y + 12 + titleHeight / 2);
                margin = 15;
            }
            CivicStyle.heading(g, f, k < 0 ? "—" : Integer.toString(k), x + pad + margin, y + 12,
                    w - pad - margin - 1, titleHeight, i == 2 && k > 0 ? GREEN : TEXT);
        }
    }

    static List<Choice> tools(boolean plan) { return plan ? BRUSHES : MANAGE; }

    static void bar(GuiGraphics g,Font f,HallLayout a,int mx,int my,int x, int right, int top, String text, int ink, boolean active) {
        boolean over = mx>=x && mx<right && my>=top && my<top+a.bar();
        if (over || active) g.fill(x+1,top+2,right-1,top+a.bar()-2,active?SELECTED:EVEN);
        label(g,f,text,x+3,top+(a.bar()-9)/2,right-x-5,ink);
    }

    static Choice tool(boolean plan, int i) {
        if (i < 0) return null;
        if (i < 7) return tools(plan).get(i);
        return switch (i) { case 7 -> plan ? Choice.TOWN : Choice.TOOLS;
            case 8 -> Choice.PAINT; case 9 -> Choice.BUILD; default -> null; };
    }

    static void footer(GuiGraphics g, Font f, TownFrame b, boolean plan, Choice active,
                       int hover, List<Choice> marked, List<Choice> paused) {
        g.fill(0, b.bottom(), b.width(), b.height(), BLACK);
        g.fill(0, b.bottom(), b.width(), b.bottom()+1, STROKE);
        for (int i = 0; i < 10; i++) {
            var c = tool(plan, i);
            int x = b.col(i), right = b.col(i+1) - 2, w = right - x;
            int top = b.bottom()+3, h = b.height()-top-3, y = top+h/2;
            boolean hot = hover == i || active == c;
            g.fill(x, top, right, top+h, hot ? SELECTED : EVEN);
            if (hot) g.renderOutline(x, top, w, h, GOLD);
            int ink = hot ? GOLD : TEXT;
            String key = i < 8 ? Integer.toString(i + 1) : i == 8 ? "K" : "N";
            if (w < 28) {
                c.icon(g, x + w/2, y);
            } else {
                label(g, f, key, x+4, y-4, 10, GOLD);
                String s = t("tool." + c.key).getString();
                int text = f.width(s);
                if (w >= 31 + text) {
                    c.icon(g, x+19, y);
                    label(g, f, s, x+28, y-4, w-31, ink);
                } else if (w >= 16 + text) {
                    label(g,f,s,x+13,y-4,w-15,ink);
                } else if (w >= 45 && h >= 22 && text <= w-3) {
                    c.icon(g, x+w/2, top+6);
                    label(g,f,s,x+(w-text)/2,top+h-10,w-2,ink);
                } else c.icon(g, x+w/2+4, y);
            }
            if (c == active) g.fill(x + 1, top + h - 2, right - 1, top + h, GOLD);
            if (paused.contains(c)) {
                g.fill(right-6, top+2, right-5, top+7, ORANGE);
                g.fill(right-3, top+2, right-2, top+7, ORANGE);
            } else if (marked.contains(c)) {
                // A painted order is distinct from the filled check used for a completed building.
                g.fill(right-5, top+2, right-2, top+5, BLUE);
            }
        }
    }

    /** Leave an optional hint in the full description if the complete sentence won't fit. */
    static List<String> wrap(Font f, String text, int width, int lines) {
        var result = new ArrayList<String>();
        String rest = text;
        while (!rest.isBlank() && result.size()<lines) {
            String part = f.plainSubstrByWidth(rest, width);
            int stop = part.lastIndexOf(' ');
            if (stop>0 && part.length()<rest.length() && rest.charAt(part.length())!=' ') part=part.substring(0,stop);
            if (part.isBlank()) break;
            result.add(part);
            rest = rest.substring(part.length()).stripLeading();
        }
        return rest.isBlank() ? result : List.of();
    }

    static void inspector(GuiGraphics g, Font f, TownFrame b, Sheet s, int mx, int my, int offset, int focus) {
        inspector(g,f,b,s,mx,my,offset,focus,true);
    }

    static void inspector(GuiGraphics g, Font f, TownFrame b, Sheet s, int mx, int my, int offset, int focus,
                          boolean enabled) {
        int x = b.map(), pad = b.pad(), left = x + pad, right = b.width() - pad;
        int w = right-left, top = b.top(), bottom = b.bottom(), row = b.row(), action = b.action();
        g.fill(x, top, b.width(), bottom, SLATE);
        g.fill(x, top, x+1, bottom, STROKE);
        int y = top + pad;
        CivicStyle.heading(g, f, s.title(), left, y, w, b.compact() ? 9 : 14, GOLD);
        y += b.compact() ? 12 : 16;
        label(g, f, s.detail(), left, y, w, TEXT);
        y += b.compact() ? 12 : 16;
        int total = s.lines().size();
        int n = Math.min(total-offset, b.capacity());
        row = b.step(total);
        if (total > b.capacity()) {
            int track = row*n;
            g.fill(b.width()-4,y,b.width()-2,y+track,STROKE);
            g.fill(b.width()-4,y+offset*track/total,b.width()-2,y+(offset+n)*track/total,GOLD);
        }
        for (int i = 0; i < n; i++, y += row) {
            var r = s.lines().get(offset+i);
            if (offset+i == focus) g.fill(left-2,y,right+2,y+row,SELECTED);
            int mid = y + (row - 9)/2;
            g.fill(left, y, right, y+1, STROKE);
            if (r.ranks()!=null) {
                r.ranks().draw(g,f,b,y,row,mx,my,r.label(),r.value());
                continue;
            }
            String key = r.label(), value = r.value();
            int gap = b.compact() ? 2 : 4;
            int start=left;
            if (r.face()!=null && row>=16 && f.width(key)+gap+f.width(value)+16<=w) {
                ResidentPortrait.draw(g,r.face().worker(),left+6,mid+5,offset+i==focus);
                start+=16;
            }
            int room=right-start;
            if (f.width(key)+gap+f.width(value)>room) value=r.brief();
            if (f.width(key)+gap+f.width(value)>room && !r.shortName().equals(key)) key=r.shortName();
            int measure = Math.min(f.width(value), Math.max(room/2, room-f.width(key)-gap));
            if (b.compact() && f.width(value)+gap+f.width(key)>room && f.width(value)<=room-31)
                measure = f.width(value);
            int col = right-measure;
            label(g, f, key, start, mid, col-start-gap, r.face()!=null ? TEXT : SOFT);
            label(g, f, value, col, mid, measure, r.ink());
            if (r.percent() >= 0) TownInk.meter(g,left,y+row-2,w,r.percent(),r.ink());
        }
        int space = action - y - 3;
        if (space >= 11 && !s.hint().isBlank()) {
            var words = wrap(f, s.hint(), w, Math.min(4,space / 11));
            for (int j = 0; j < words.size(); j++)
                label(g, f, words.get(j), left, action - (words.size()-j)*11 - 1, w, SOFT);
        }
        if (!s.button().isBlank()) {
            boolean hot = b.primary(mx,my);
            g.fill(left, action, right, bottom-pad, !enabled ? EVEN : hot ? 0xFFFFE0AB : GOLD);
            int dx = Math.max(3, (w-f.width(s.button()))/2);
            label(g, f, s.button(), left+dx, (action+bottom-pad)/2-4, w-2*dx+1, enabled?BLACK:ORANGE);
        }
    }
}
