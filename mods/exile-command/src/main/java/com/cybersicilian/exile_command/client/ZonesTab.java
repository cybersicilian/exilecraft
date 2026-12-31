package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import com.cybersicilian.exile_command.role.work.DistrictPegs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/** Map-linked zones. Resolve by district id each frame, so a repainted list never retargets keyboard input. */
final class ZonesTab {
    static final int PALETTE = 24;
    private static final DistrictKind[] KINDS = DistrictKind.values();
    private record Target(int id, DistrictKind kind, int priority, String peg) {}
    private final TableIntent<DistrictTray.Shown, Target> intent = new TableIntent<>(d ->
            new Target(d.view().id(), d.kind(), d.view().priority(), d.view().peg()));
    private java.util.UUID paintedTown;
    private final ZoneLabel editor = new ZoneLabel();
    private final TacticalScreen screen;
    final ZoneSurvey survey;
    final ZonePlan plan = new ZonePlan();

    DistrictMap.Frame frame() { return DistrictMap.Frame.fit(screen.width, screen.height); }

    void toggleMap() {
        clearPointer();
        plan.toggle();
        announce(List.of(word(plan.active() ? "map_help" : "map_world")));
    }

    private void locate(DistrictTray.Shown row) {
        plan.close();
        survey.locate(row);
    }

    void mapClick(double x, double y, int button) {
        var box = frame();
        if (button == 2) { plan.grab(box, x, y); return; }
        if (button != 0) return;
        if (box.world(x, y)) { toggleMap(); return; }
        if (!plan.current(box)) { screen.toast(word("pick_again")); return; }
        if (box.fitButton(x, y)) { plan.reset(); return; }
        if (box.find(x, y)) {
            int at = index();
            if (at >= 0 && plan.drawnSelection() == focus) locate(DistrictTray.book().get(at));
            return;
        }
        if (!box.land(x, y)) return;
        int id = plan.hover(box, x, y);
        clearPointer();
        focus = id;
        keys = linkedFocus = true;
        int i = index();
        if (i >= 0) announce(tip(DistrictTray.book().get(i)));
    }

    void drawMap(GuiGraphics g, Font font, int active, int mx, int my) {
        if (!DistrictTray.town().equals(paintedTown)) {
            focus = -1;
            clearPointer();
            paintedTown = DistrictTray.town();
        }
        if (frame().folded()) {
            if (!linkedFocus && (mx != lastX || my != lastY)) keys = false;
            linkedFocus = false;
            lastX = mx;
            lastY = my;
        }
        plan.draw(g, font, screen.width, screen.height, screen.post.getX(), screen.post.getZ(), active,
                index() < 0 ? -1 : focus, mx, my);
    }
    private int focus = -1, paint = -1, preview = -1;
    private boolean keys, linkedFocus;
    private int lastX, lastY;

    ZonesTab(TacticalScreen screen) { this.screen = screen; survey = new ZoneSurvey(screen); }

    int rows() { return DistrictTray.book().size(); }
    int index() {
        for (int i = 0; i < rows(); i++) if (DistrictTray.book().get(i).view().id() == focus) return i;
        return -1;
    }
    boolean selected(int id) { return id == focus; }
    /** A hover previews a boundary without changing the keyboard target, priority or camera. */
    int highlight(int row, int mx, int my, boolean onMap) {
        preview = -1;
        if (linkedFocus || editing() || keys && mx == lastX && my == lastY) return paint < 0 ? focus : -1;
        if (row >= 0 && row < rows()) preview = DistrictTray.book().get(row).view().id();
        else if (plan.active()) preview = plan.hover(frame(), mx, my);
        else if (onMap && my >= TownGrid.TOP && my < screen.height - TableWindow.STRIP) {
            int plot = screen.districts.under(mx, my);
            if (plot >= 0) preview = DistrictTray.book().get(plot).view().id();
        }
        return preview >= 0 ? preview : index() >= 0 ? focus : -1;
    }

    boolean typed(char c) { return editor.typed(c); }
    boolean editing() { return editor.typing(); }
    void leave() { plan.close(); survey.leave(); clearPointer(); }
    private void clearPointer() { intent.reset(); editor.cancel(); paint = preview = -1; keys = linkedFocus = false; }

    /** Opening a shortage never starts a brush, recentres, changes priority or selects a different town. */
    void source(MaterialSource lead) {
        clearPointer();
        int at = MaterialSource.choice(lead.kind(), DistrictTray.town().equals(paintedTown) ? focus : -1, DistrictTray.book());
        paintedTown = DistrictTray.town();
        keys = linkedFocus = true;
        if (at < 0) {
            focus = -1;
            paint = lead.kind().ordinal();
            var hint = word("source_missing", kind(lead.kind()));
            screen.toast(hint);
            announce(List.of(hint, word("paint_hint")));
            return;
        }
        var lot = DistrictTray.book().get(at);
        focus = lot.view().id();
        var name = BuiltInRegistries.ITEM.get(ResourceLocation.parse(lead.item())).getDescription();
        screen.toast(word("source_lot", name, lot.view().name()));
        announce(tip(lot));
    }
    void inspect(int district) {
        clearPointer();
        focus = district;
        paintedTown = DistrictTray.town();
        keys = linkedFocus = true;
        if (index() >= 0) announce(tip(DistrictTray.book().get(index())));
    }

    void overview() {
        plan.close();
        clearPointer();
        survey.toggle();
        announce(List.of(survey.hint()));
    }
    void scroll() { clearPointer(); focus = -1; }

    private void order(DistrictTray.Shown d, int rank) {
        new ZoneRank(DistrictTray.town(),d).submit(rank);
    }

    void click(int index, int dx, int button, TownGrid grid) {
        if (index < 0 || index >= rows() || button > 1) return;
        var d = DistrictTray.book().get(index);
        if (!DistrictTray.town().equals(paintedTown) || !intent.accept(index, d)) {
            screen.toast(word("pick_again"));
            return;
        }
        editor.cancel();
        focus = d.view().id();
        keys = false;
        int step = button == 0 ? -1 : 1;
        if (dx >= grid.zone() && dx < grid.size() && d.view().priority() >= 0)
            order(d, WorkPriority.fromNumber(d.view().priority()).step(step).number);
        else if (dx >= grid.peg() && dx < grid.hands()) DistrictTable.stepPeg(d, -step);
        else if (button == 0 && dx >= grid.hands() && dx < grid.yieldAt()) staffing(d);
        else if (button == 1 && dx < grid.zone()) editor.start(d);
        else if (button == 0 && dx < 18) screen.districts.forJob(d.kind());
        else if (button == 0) locate(d);
    }

    private void staffing(DistrictTray.Shown d) {
        if (screen.townPage.founding()) screen.townPage.link(TownPage.Tab.CAMP);
        else screen.townPage.staff(d.kind().trade);
    }

    void palette(int dx, TownGrid grid) {
        int i = grid.iconAt(dx, KINDS.length);
        if (i >= 0) screen.districts.forJob(KINDS[i]);
    }

    boolean key(int key, int first, int visible) {
        if (editor.key(key)) return true;
        if (key == GLFW.GLFW_KEY_HOME || plan.active() && key == GLFW.GLFW_KEY_ESCAPE) {
            toggleMap();
            return true;
        }
        if (plan.active() && frame().folded() && key != GLFW.GLFW_KEY_Z) {
            // Hidden controls cannot change work. Keyboard navigation still inspects each district.
            int at = index(), step = TableWindow.step(key, visible);
            if (rows() > 0 && step != 0) {
                int next = Math.clamp(at < 0 ? first : at + step, 0, rows() - 1);
                var row = DistrictTray.book().get(next);
                focus = row.view().id();
                keys = linkedFocus = true;
                announce(tip(row));
            } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_F) {
                if (at >= 0 && plan.current(frame()) && plan.drawnSelection() == focus) locate(DistrictTray.book().get(at));
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_Z && (rows() > 0 || survey.active())
                || key == GLFW.GLFW_KEY_ESCAPE && survey.active() && paint < 0) {
            overview();
            return true;
        }
        if (survey.compact() && !plan.active()) return false;
        if (key == GLFW.GLFW_KEY_LEFT_BRACKET || key == GLFW.GLFW_KEY_RIGHT_BRACKET) {
            boolean next = key == GLFW.GLFW_KEY_RIGHT_BRACKET;
            paint = paint < 0 ? (next ? 0 : KINDS.length - 1) : Math.floorMod(paint + (next ? 1 : -1), KINDS.length);
            keys = true;
            announce(List.of(kind(KINDS[paint])));
            return true;
        }
        if (paint >= 0) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { paint = -1; return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                screen.districts.forJob(KINDS[paint]);
                paint = -1;
                return true;
            }
        }
        if (rows() == 0) return false;
        int step = switch (key) {
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_PAGE_UP -> -visible;
            case GLFW.GLFW_KEY_PAGE_DOWN -> visible;
            default -> 0;
        };
        int at = index();
        if (step != 0) {
            var row = DistrictTray.book().get(Math.clamp(at < 0 ? first : at + step, 0, rows() - 1));
            focus = row.view().id();
            announce(tip(row));
            paint = -1;
        } else {
            if (at < first || at >= first + visible) return false;
            var d = DistrictTray.book().get(at);
            switch (key) {
                case GLFW.GLFW_KEY_F2 -> editor.start(d);
                case GLFW.GLFW_KEY_J -> { staffing(d); return true; }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_F -> locate(d);
                case GLFW.GLFW_KEY_P, GLFW.GLFW_KEY_SPACE -> order(d, d.view().priority() == 0 ? 2 : 0);
                case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> DistrictTable.stepPeg(d, -1);
                case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> DistrictTable.stepPeg(d, 1);
                case GLFW.GLFW_KEY_0, GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_2, GLFW.GLFW_KEY_3 -> order(d, key - GLFW.GLFW_KEY_0);
                default -> { return false; }
            }
        }
        keys = true;
        return true;
    }

    private static Component kind(DistrictKind k) { return Component.translatable(DistrictTray.kindKey(k)); }
    private static String setting(DistrictTray.Shown d) {
        String id = d.view().peg();
        if (d.kind() == DistrictKind.MINE) return (id.isBlank() ? "6" : id) + "↓";
        if (d.kind() == DistrictKind.FIELD || d.kind() == DistrictKind.WOODLOT)
            return id.isBlank() ? Component.translatable("roster.exile_command.district_any").getString() : id;
        return "";
    }

    private List<Component> tip(DistrictTray.Shown d) {
        var list = new ArrayList<Component>();
        var s = d.view().status();
        list.add(word("zone_title", d.view().name(), kind(d.kind()), d.cells().size()));
        if (d.view().priority() >= 0) list.add(word("zone_rank", rank(WorkPriority.fromNumber(d.view().priority()))));
        if (!s.tool().isBlank()) list.add(word("tool", BuiltInRegistries.ITEM.get(ResourceLocation.parse(s.tool())).getDescription(), s.wear()));
        if (!s.lacks().isEmpty()) list.add(Component.literal(DistrictTable.lacks(s)));
        if (DistrictPegs.options(d.kind()).size() > 1) list.add(word("peg_hint"));
        list.add(word("zone_output", s.workers(), s.yield()));
        list.add(screen.townPage.founding() ? word("zone_camp") : word("zone_jobs", SkillTable.trade(d.kind().trade)));
        list.add(word("zone_hint"));
        return list;
    }

    /** Keep a full spoken description on focus, even where the compact column fits just an icon. */
    private static Item signal(String key) {
        if (key.startsWith("renew:")) return Items.OAK_SAPLING;
        if (key.startsWith("dry:")) return Items.WATER_BUCKET;
        if (key.startsWith("no_tool.")) return switch (key) {
            case "no_tool.woodlot" -> Items.STONE_AXE;
            case "no_tool.mine" -> Items.STONE_PICKAXE;
            case "no_tool.field" -> Items.STONE_HOE;
            default -> Items.IRON_INGOT;
        };
        return switch (key) {
            case "search" -> Items.COMPASS;
            case "detour" -> Items.OAK_FENCE_GATE;
            case "no_stairs" -> Items.COBBLESTONE_STAIRS;
            case "no_in_crate" -> Items.CHEST;
            default -> Items.AIR;
        };
    }

    void render(GuiGraphics g, Font f, int x, int y, int w, int h, int first, int count, int mx, int my) {
        var grid = new TownGrid(w);
        if (!linkedFocus && (mx != lastX || my != lastY)) { keys = false; paint = -1; }
        linkedFocus = false;
        lastX = mx;
        lastY = my;
        int dx = mx - x;
        boolean in = !keys && dx >= 0 && dx < w;
        int hover = in && my >= y + h ? first + (my - y - h) / h : -1;
        if (!DistrictTray.town().equals(paintedTown)) {
            if (paintedTown != null) { focus = -1; clearPointer(); }
            paintedTown = DistrictTray.town();
        }
        intent.paint(DistrictTray.book(), first, count, hover, mx, my);
        var tip = List.<Component>of();
        g.fill(x, y, x + w, y + h - 1, HEAD);
        boolean mapHot = in && dx < grid.zone() && my >= y && my < y + h;
        g.fill(x, y, x + grid.zone() - 1, y + h - 1, plan.active() || mapHot ? SELECT : BED);
        CivicGlyph.ZONES.draw(g, x + 4, y + 3);
        label(g, f, word("map_name").getString(), x + 20, y + 5,
                grid.zone() - 23, GOLD);
        CivicGlyph.PRIORITY.draw(g, x + grid.zone() + 9, y + 3);
        CivicGlyph.AREA.draw(g, x + grid.size() + 12, y + 3);
        CivicGlyph.SETTING.draw(g, x + grid.peg() + 13, y + 3);
        CivicGlyph.WORKERS.draw(g, x + grid.hands() + 8, y + 3);
        CivicGlyph.GOODS.draw(g, x + grid.yieldAt() + 12, y + 3);
        if (grid.toolWidth() > 0) CivicGlyph.BUILD.draw(g, x + grid.tool() + 3, y + 3);
        label(g, f, word("state").getString(), x + grid.reason() + 2, y + 5, grid.locate() - grid.reason(), INK);
        boolean header = in && my >= y && my < y + h;
        boolean canSurvey = rows() > 0 || survey.active();
        if (canSurvey) ZoneSurvey.symbol(g, x + grid.locate() + 10, y + 9, survey.active(),
                header && dx >= grid.locate() ? GOLD : INK);
        if (mapHot) tip = List.of(word("map_toggle"), word("map_help"));
        else if (header) tip = canSurvey && dx >= grid.locate() ? List.of(survey.hint())
                : List.of(word("zone_columns"), word("zone_keys"));
        if (rows() == 0) label(g, f, word("no_zones").getString(), x + 4, y + h + 5, w - 8, DIM);
        for (int i = first; i < Math.min(first + count, rows()); i++) {
            var d = DistrictTray.book().get(i);
            int top = y + (i - first + 1) * h;
            int cy = top + h / 2;
            boolean over = in && my >= top && my < top + h;
            var s = d.view().status();
            int rank = d.view().priority();
            boolean linked = preview >= 0 ? preview == d.view().id() : selected(d.view().id());
            row(g, x, top, w, h - 1, i, over, linked);
            FieldGlyph.of(d.kind()).center(g, x + 10, cy);
            ZoneLayer.seal(g, d.mark(), x + 22, cy);
            int room = grid.zone() - 31;
            String name = editor.name(d);
            if (editor.editing(d)) while (name.length() > 1 && f.width(name) > room) name = name.substring(1);
            label(g, f, name, x + 29, cy - 4, room, editor.editing(d) ? GOLD : rank == 0 ? DIM : INK);
            if (rank >= 0) priority(g, f, x + grid.zone(), top, 28, h, WorkPriority.fromNumber(rank), true,
                    over && dx >= grid.zone() && dx < grid.size());
            label(g, f, Integer.toString(d.cells().size()), x + grid.size() + 5, cy - 4, 29, DIM);
            String peg = setting(d);
            if (peg.contains(":")) icon(g, BuiltInRegistries.ITEM.get(ResourceLocation.parse(peg)), x + grid.peg() + 18, cy);
            else label(g, f, peg, x + grid.peg() + 4, cy - 4, 31, GOLD);
            boolean hands = over && dx >= grid.hands() && dx < grid.yieldAt();
            int start = x + grid.hands();
            if (hands) g.fill(start, top, x + grid.yieldAt(), top + h - 1, SELECT);
            g.drawCenteredString(f, Integer.toString(s.workers()), start + 10, cy - 4, s.workers() > 0 ? INK : DIM);
            g.drawString(f, "›", start + 20, cy - 4, hands ? GOLD : PALE, false);
            label(g, f, Long.toString(s.yield()), x + grid.yieldAt() + 5, cy - 4, 29, s.yield() > 0 ? GREEN : DIM);
            if (!s.tool().isEmpty()) {
                int startTool = x + grid.tool(), size = grid.toolWidth();
                int wear = Math.clamp(s.wear(), 0, 100);
                if (size > 0) {
                    icon(g, BuiltInRegistries.ITEM.get(ResourceLocation.parse(s.tool())), startTool + 8, cy - 1);
                    if (size >= 40) label(g, f, wear + "%", startTool + 16, cy - 4, size - 16, wear < 20 ? WARN : INK);
                }
                meter(g, size > 0 ? startTool + 2 : startTool - 30, cy + 6, size > 0 ? 13 : 25, wear,
                        wear < 20 ? WARN : GREEN);
            }
            int left = x + grid.reason() + 1, available = grid.locate() - grid.reason() - 2;
            if (rank == 0 || s.lacks().isEmpty()) {
                if (rank == 0) {
                    g.fill(left + 3, cy - 4, left + 6, cy + 4, DIM);
                    g.fill(left + 8, cy - 4, left + 11, cy + 4, DIM);
                } else if (s.workers() > 0) label(g, f, word("active").getString(), left, cy - 4, available, GREEN);
            } else {
                String key = s.lacks().getFirst();
                var symbol = signal(key);
                if (symbol != Items.AIR) icon(g, symbol, left + 7, cy);
                int gap = symbol == Items.AIR ? 0 : 15;
                var text = DistrictTable.lacks(s);
                if (f.width(text) > available - gap) {
                    int split = key.indexOf(':');
                    text = split >= 0 ? key.substring(split + 1) : s.lacks().size() > 1
                            ? "+" + (s.lacks().size() - 1) : key.equals("search") ? "…" : "!";
                }
                label(g, f, text, left + gap, cy - 4, available - gap, key.equals("search") ? PALE : WARN);
            }
            target(g, x + grid.locate() + 10, cy, over ? GOLD : DIM);
            if (over || keys && paint < 0 && selected(d.view().id()) && !editing()) tip = tip(d);
        }
        int bar = y + (count + 1) * h + 2;
        g.fill(x, bar, x + w, bar + 1, SEAM);
        label(g, f, word("paint").getString(), x + 4, bar + 8, grid.iconLeft(0, KINDS.length) - 7, GOLD);
        int pick = keys ? paint : in && my >= bar && my < bar + PALETTE ? grid.iconAt(dx, KINDS.length) : -1;
        for (int i = 0; i < KINDS.length; i++) {
            var k = KINDS[i];
            int left = x + grid.iconLeft(i, KINDS.length);
            g.fill(left + 1, bar + 3, left + 20, bar + 22, i == pick ? SELECT : BED);
            FieldGlyph.of(k).center(g, left + 10, bar + 11);
            g.fill(left + 3, bar + 18, left + 18, bar + 20, 0xFF000000 | k.rgb);
            if (i == pick) {
                g.renderOutline(left + 1, bar + 3, 19, 19, GOLD);
                tip = List.of(kind(k), word("paint_hint"));
            }
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(f, tip, keys ? x : mx, keys ? bar : my);
    }
}
