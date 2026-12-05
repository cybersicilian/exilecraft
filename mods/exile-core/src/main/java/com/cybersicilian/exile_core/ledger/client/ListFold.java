package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;

import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The rows of a Ledger list that nest under a header and fold away: which headers are open, and the arrow that turns one. */
public final class ListFold {
    /** A header: the row it stands for ({@code head}), or a name of its own, and the rows under it. With none under it, a row like any other. */
    public record Group<T>(String id, Component name, @Nullable T head, List<T> rest) {}

    /** One line of the list: a header ({@code row} is null when it is only a name) or a row of its own or under one. */
    public record Line<T>(Group<T> group, @Nullable T row, boolean nested) {
        public boolean folds() { return !nested && !group.rest.isEmpty(); }
    }

    private static final int ARROW = 8;
    private final Set<String> open = new HashSet<>();

    /** The lines to list: every group's header, and what is under it when it is open or {@code all} are. */
    public <T> List<Line<T>> lines(List<Group<T>> groups, boolean all) {
        List<Line<T>> out = new ArrayList<>();
        for (Group<T> group : groups) {
            out.add(new Line<>(group, group.head, false));
            if (all || open.contains(group.id)) group.rest.forEach(row -> out.add(new Line<>(group, row, true)));
        }
        return out;
    }

    public void unfold(String id) { open.add(id); }

    public void turn(String id) {
        if (!open.remove(id)) open.add(id);
    }

    /** The arrow of a header and how many are under it, ending at {@code x1}; returns where the header's name must end. */
    public int arrow(GuiGraphics g, Font font, Group<?> group, boolean all, int x1, int y, int h, Hot hot) {
        String count = Integer.toString(group.rest.size());
        int x = x1 - ARROW - font.width(count) - 3;
        LedgerInk.text(g, font, Component.literal(count), x, y, FADED);
        LedgerInk.text(g, font, Component.literal(all || open.contains(group.id) ? "▾" : "▸"), x1 - ARROW + 1, y, FADED);
        hot.add(x - 2, y - 1, x1 - x + 2, h, all ? null : () -> turn(group.id), null);
        return x - 4;
    }
}
