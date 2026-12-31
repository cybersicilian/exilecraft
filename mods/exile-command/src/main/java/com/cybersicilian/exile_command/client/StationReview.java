package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.StationOffers.message;
import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.client.StationOffers.Hand;
import com.cybersicilian.exile_command.net.TownView.Station;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** A vacancy owns one inline choice. An updated unit list is not permission to pick a replacement. */
final class StationReview {
    final Station station;
    final String workplace;
    private Hand hand;
    private Hand shown;

    StationReview(Station station, String workplace, Hand hand) {
        this.station = station;
        this.workplace = workplace;
        this.hand = hand;
    }

    Hand hand() { return hand; }
    boolean presented() { return shown != null && shown.equals(hand); }

    int index(List<Hand> available) {
        for (int i = 0; i < available.size(); i++) {
            var current = available.get(i);
            if (hand.id() == current.id() && hand.person().equals(current.person())
                    && hand.name().getString().equals(current.name().getString())) return i;
        }
        return -1;
    }

    boolean valid(Station current, String name, List<Hand> people) {
        return station.equals(current) && StationOffers.vacant(current)
                && workplace.equals(name) && index(people) >= 0;
    }

    void cycle(List<Hand> people, int direction) {
        int at = index(people);
        if (at < 0 || people.size() < 2) return;
        shown = null;
        hand = people.get(Math.floorMod(at + direction, people.size()));
    }

    List<Component> details(List<Hand> people) {
        return List.of(Component.literal(workplace), message("candidate", hand.name(), index(people) + 1, people.size()),
                message("cycle"), message("wages"), message("accept"));
    }

    record Layout(int width) {
        int previous() { return width * 29 / 100; }
        int next() { return submit() - 18; }
        int submit() { return width - 78; }
        int cancel() { return width - 24; }
        enum Action { NONE, PREVIOUS, NEXT, SUBMIT, CANCEL }

        Action action(int x) {
            if (x < previous() || x >= width) return Action.NONE;
            if (x < previous() + 18) return Action.PREVIOUS;
            if (x < next()) return Action.NONE;
            if (x < submit()) return Action.NEXT;
            if (x < cancel()) return Action.SUBMIT;
            return Action.CANCEL;
        }
    }

    void draw(GuiGraphics g, Font f, int x, int y, int w, int dx, List<Hand> people) {
        int h = TownGrid.ROW - 1;
        var b = new Layout(w);
        var hot = b.action(dx);
        g.fill(x, y, x + w, y + h, SELECT);
        CivicGlyph.STATIONS.draw(g, x + 3, y + 3);
        label(g, f, workplace, x + 18, y + 5, b.previous() - 20, INK);
        int ink = people.size() == 1 ? DIM : GOLD;
        for (int side = 0; side < 2; side++) {
            int l = side == 0 ? b.previous() : b.next();
            g.fill(x + l, y, x + l + 17, y + h, hot == b.action(l) ? HEAD : BG);
            g.drawCenteredString(f, side == 0 ? "‹" : "›", x + l + 8, y + 4, ink);
        }
        label(g, f, hand.name().getString(), x + b.previous() + 20, y + 5, b.next() - b.previous() - 22, GOLD);
        int left = x + b.submit();
        g.fill(left, y, x + b.cancel() - 1, y + h, hot == Layout.Action.SUBMIT ? HEAD : BED);
        if (hot == Layout.Action.SUBMIT) g.renderOutline(left, y, b.cancel() - b.submit() - 1, h, GOLD);
        label(g, f, message("assign").getString(), left + 5, y + 5, b.cancel() - b.submit() - 7, GOLD);
        cross(g, x + b.cancel() + 11, y + 8);
        shown = hand;
    }
}
