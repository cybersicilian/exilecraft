package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.StationOffers.message;
import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_command.net.TownView.Station;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Direct station requests are different from a town's standing Job posts. */
final class StationTab {
    private final TacticalScreen screen;
    private final StationOffers offers;
    private final TableIntent<Station, BlockPos> intent = new TableIntent<>(Station::at);
    private BlockPos focus;
    private StationReview review;
    private StationOffers.Hand offered;

    StationTab(TacticalScreen screen) {
        this.screen = screen;
        offers = new StationOffers(screen);
    }

    void tick() { offers.tick(); }
    boolean cancel() {
        boolean had = review != null;
        review = null;
        return had;
    }

    void clear() { focus = null; cancel(); }

    private void begin(Station row) {
        if (!post(row) || offers.waiting(row.at())) return;
        if (offered == null) { screen.toast(message("no_worker")); return; }
        var people = offers.choices();
        var pick = new StationReview(row, name(row).getString(), offered);
        if (pick.index(people) < 0) { screen.toast(word("pick_again")); return; }
        review = pick;
        announce(pick.details(people));
    }

    private void change(Station row, StationReview.Layout.Action action) {
        if (action == StationReview.Layout.Action.CANCEL) { cancel(); return; }
        var people = offers.choices();
        if (review == null || !post(row) || offers.waiting(row.at())
                || !review.valid(row, name(row).getString(), people)) {
            cancel();
            screen.toast(word("pick_again"));
            return;
        }
        switch (action) {
            case PREVIOUS, NEXT -> {
                review.cycle(people, action == StationReview.Layout.Action.NEXT ? 1 : -1);
                announce(review.details(people));
            }
            case SUBMIT -> {
                if (!review.presented()) return;
                var hand = review.hand();
                cancel();
                offers.request(row, hand);
            }
            default -> { }
        }
    }

    boolean reviewKey(int key, int first, int visible) {
        if (review == null) return false;
        if (key == GLFW.GLFW_KEY_ESCAPE) return cancel();
        var action = switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_LEFT_BRACKET -> StationReview.Layout.Action.PREVIOUS;
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_RIGHT_BRACKET -> StationReview.Layout.Action.NEXT;
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> StationReview.Layout.Action.SUBMIT;
            default -> StationReview.Layout.Action.NONE;
        };
        if (action == StationReview.Layout.Action.NONE) return false;
        int at = index();
        if (TableIntent.selected(at, first, visible, rows().size())) change(rows().get(at), action);
        else cancel();
        return true;
    }
    private List<Station> rows() { return TownLayer.view().stations(); }
    int index() {
        if (focus != null) for (int i = 0; i < rows().size(); i++)
            if (rows().get(i).at().equals(focus)) return i;
        return -1;
    }

    private boolean post(Station st) { return !screen.planning && StationOffers.vacant(st); }

    void click(int at, int dx, int width) {
        var row = rows().get(at);
        if (!intent.accept(at, row)) {
            screen.toast(word("pick_again"));
            return;
        }
        if (review != null && review.station.at().equals(row.at())) {
            change(row, new StationReview.Layout(width).action(dx));
            return;
        }
        cancel();
        focus = row.at();
        if (post(row) && dx >= width - 24) begin(row);
        else locate(row);
    }

    private void locate(Station row) { screen.townPage.lookAt(Vec3.atCenterOf(row.at())); }

    boolean key(int key, int first, int visible) {
        int at = index();
        int step = TableWindow.step(key, visible);
        if (step != 0 && !rows().isEmpty()) {
            int next = Math.clamp(at < 0 ? first : at + step, 0, rows().size() - 1);
            var row = rows().get(next);
            focus = row.at();
            cancel();
            announce(describe(row, offered));
            return true;
        }
        if (!TableIntent.selected(at, first, visible, rows().size())) return false;
        var row = rows().get(at);
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_F -> locate(row);
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> { if (review == null) begin(row); }
            default -> { return false; }
        }
        return true;
    }

    private static Component name(Station row) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.hasChunkAt(row.at())) return message("col.station");
        return level.getBlockState(row.at()).getBlock().getName();
    }

    private static Component worker(Station row) {
        if (row.hand() < 0) return message("unfilled");
        var level = Minecraft.getInstance().level;
        var entity = level == null ? null : level.getEntity(row.hand());
        if (entity instanceof PathfinderMob mob) return Draw.name(mob);
        return entity == null ? message("unseen") : entity.getDisplayName();
    }

    static boolean working(Station row) {
        return row.state() == TownView.State.WORKED && UnitBook.state(row.hand())
                .filter(u -> u.task() == Task.WORKING && u.station().filter(row.at()::equals).isPresent()).isPresent();
    }

    private Component state(Station row) {
        if (offers.waiting(row.at())) return message("pending");
        return message("state." + (working(row) ? "active" : row.state().name().toLowerCase(Locale.ROOT)));
    }

    private List<Component> describe(Station row, StationOffers.Hand hand) {
        var lines = new ArrayList<Component>();
        lines.add(name(row).copy().append("   " + row.at().toShortString()));
        lines.add(worker(row).copy().append("   ").append(state(row)));
        if (row.hand() >= 0) UnitBook.state(row.hand()).ifPresent(u -> lines.add(Component.translatable(u.task().langKey())));
        if (post(row) && !offers.waiting(row.at()))
            lines.add(hand == null ? message("no_worker") : message("assign_tip", hand.name()));
        lines.add(message("locate"));
        return lines;
    }

    void draw(GuiGraphics g, Font f, int x, int y, int w, int first, int count, int mx, int my) {
        int h = TownGrid.ROW, who = w * 40 / 100, state = w * 69 / 100;
        int hover = mx < x || mx >= x + w ? -1 : TableIntent.at(first, count, h, my - y - h);
        g.fill(x, y, x + w, y + h - 1, HEAD);
        var rows = rows();
        List<StationOffers.Hand> people = List.of();
        for (int i = first; i < Math.min(rows.size(), first + count); i++) {
            var st = rows.get(i);
            if (post(st) && !offers.waiting(st.at())) {
                people = offers.choices();
                break;
            }
        }
        offered = people.isEmpty() ? null : people.getFirst();
        if (review != null) {
            int selected = index();
            if (!TableIntent.selected(selected, first, count, rows.size())) cancel();
            else {
                var selectedRow = rows.get(selected);
                if (!post(selectedRow) || offers.waiting(selectedRow.at())
                        || !review.valid(selectedRow, name(selectedRow).getString(), people)) {
                    cancel();
                    screen.toast(word("pick_again"));
                }
            }
        }
        if (review != null) {
            CivicGlyph.BEADS.draw(g, x + 4, y + 3);
            label(g, f, message("wages").getString(), x + 19, y + 5, w - 23, GOLD);
        } else {
            CivicGlyph.STATIONS.draw(g, x + 4, y + 3);
            label(g, f, message("col.station").getString(), x + 19, y + 5, who - 22, GOLD);
            label(g, f, message("col.worker").getString(), x + who, y + 5, state - who - 2, INK);
            label(g, f, message("col.state").getString(), x + state, y + 5, w - state - 4, INK);
        }
        intent.paint(rows, first, count, hover, mx, my);
        if (rows.isEmpty()) { TownInk.buildRow(g, f, x, y, w, mx, my, message("no_stations")); return; }
        var hand = offered;
        for (int i = first; i < Math.min(first + count, rows.size()); i++) {
            var st = rows.get(i);
            int ry = y + h * (i - first + 1);
            if (review != null && review.station.equals(st)) {
                review.draw(g, f, x, ry, w, i == hover ? mx - x : -1, people);
                continue;
            }
            row(g, x, ry, w, h - 1, i, i == hover, st.at().equals(focus));
            int color = switch (st.state()) {
                case WORKED -> working(st) ? GREEN : INK;
                case SHORT -> WARN;
                case IDLE -> DIM;
            };
            target(g, x + 9, ry + 8, i == hover ? GOLD : DIM);
            label(g, f, name(st).getString(), x + 19, ry + 5, who - 22, INK);
            label(g, f, worker(st).getString(), x + who, ry + 5, state - who - 3, st.hand() < 0 ? DIM : INK);
            label(g, f, state(st).getString(), x + state, ry + 5, w - state - 26, color);
            if (post(st)) {
                boolean wait = offers.waiting(st.at());
                int right = x + w - 24;
                g.fill(right, ry + 1, x + w - 2, ry + h - 2, i == hover && mx >= right ? SELECT : HEAD);
                if (wait) CivicGlyph.CLOCK.draw(g, right + 5, ry + 3);
                else g.drawCenteredString(f, "+", right + 11, ry + 4, hand == null ? DIM : GOLD);
            }
        }
        if (hover >= 0 && hover < rows.size()) {
            var current = rows.get(hover);
            g.renderComponentTooltip(f, review != null && review.station.equals(current)
                    ? review.details(people) : describe(current, hand), mx, my);
        }
    }
}
