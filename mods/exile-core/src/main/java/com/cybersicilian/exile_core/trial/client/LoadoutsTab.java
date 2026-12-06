package com.cybersicilian.exile_core.trial.client;

import com.cybersicilian.exile_core.trial.TrialNet.Verb;
import com.cybersicilian.exile_core.trial.TrialView;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * Saved loadouts ({@code exile-trials/loadouts/}): save the character as it stands under a name, click a row to load
 * it, save over or delete one (each asks once more), and restore your own character from before the trial.
 */
final class LoadoutsTab implements TrialScreen.Tab {
    private static final int CONFIRM_MS = 4000;

    private final TrialSearch<String> search = new TrialSearch<>("Find a loadout", s -> s, () -> {});
    @Nullable private EditBox name;
    private List<String> rows = List.of();
    private boolean kept;
    /** What a second click carries out ({@code delete:name}, {@code over:name}, {@code restore}), and when it was asked. */
    private String asked = "";
    private long askedAt;

    @Override
    public String name() { return "Loadouts"; }

    @Override
    public ItemStack icon() { return new ItemStack(Items.WRITABLE_BOOK); }

    @Override
    public void update(TrialView v) {
        rows = List.copyOf(v.loadouts());
        kept = v.switches().kept();
    }

    /** Whether {@code what} was asked a moment ago, so this click carries it out. */
    private boolean sure(String what) { return asked.equals(what) && TrialScreen.now() - askedAt < CONFIRM_MS; }

    /** Runs {@code then} on the second click of {@code what}. */
    private void twice(String what, Runnable then) {
        if (sure(what)) {
            asked = "";
            then.run();
        } else {
            asked = what;
            askedAt = TrialScreen.now();
        }
    }

    @Override
    public void draw(TrialUi.Ctx c, int x, int y, int w, int h) {
        if (name == null) {
            name = new EditBox(c.font(), x + 2, y + 1, 150, 9, Component.literal("Loadout name"));
            name.setBordered(false);
            name.setMaxLength(48);
            name.setTextColor(TrialUi.TEXT);
            name.setHint(Component.literal("Name this build").withStyle(s -> s.withColor(TrialUi.MUTED & 0xFFFFFF)));
        }
        c.g().fill(x, y - 1, x + 156, y + 11, name.isFocused() ? TrialUi.GILT : TrialUi.EDGE);
        c.g().fill(x + 1, y, x + 155, y + 10, TrialUi.SLOT);
        name.setX(x + 3);
        name.setY(y + 1);
        name.render(c.g(), c.mx(), c.my(), 0f);
        c.spots().add(x, y - 1, 156, 12, () -> name.setFocused(true), null, null);
        TrialUi.button(c, x + 160, y - 1, "Save", false, TrialUi.tip("Save skills, perks, attributes, feats and every slot",
                "as exile-trials/loadouts/<name>.json"), this::save);
        boolean restoring = sure("restore");
        TrialUi.button(c, x + w - c.font().width(restoring ? "Sure? Click again" : "Restore my character") - 8, y - 1,
                restoring ? "Sure? Click again" : "Restore my character", restoring,
                kept ? TrialUi.tip("Your character as it was before the trial", "Skills, perks and inventory; the trial build is lost unless saved.")
                        : TrialUi.tip("Nothing to restore", "No trial change has touched this character yet."),
                () -> twice("restore", () -> TrialScreen.act(Verb.RESTORE)));
        int top = search.draw(c, x, y + 16, w, rows, List.of()) + 2;
        TrialUi.head(c, x, top, w, new TrialUi.Col("Loadout (click to load)", 2));
        int ty = top + 13, th = y + h - ty, fit = th / TrialUi.ROW;
        List<String> list = search.kept();
        int from = search.from(list.size(), fit, x, ty, w, th);
        for (int i = from; i < Math.min(list.size(), from + fit); i++) {
            String n = list.get(i);
            int ry = ty + (i - from) * TrialUi.ROW;
            boolean hover = TrialUi.row(c, x, ry, w - 4, i);
            c.g().drawString(c.font(), n, x + 2, ry + 2, hover ? TrialUi.GILT_HI : TrialUi.TEXT, false);
            c.spots().add(x, ry, w - 120, TrialUi.ROW, () -> TrialScreen.act(Verb.LOAD, n, 0), null,
                    TrialUi.tip("Load " + n, "Replaces skills, perks, attribute picks and the inventory."));
            String del = "delete:" + n, over = "over:" + n;
            int ax = x + w - 4;
            String dl = sure(del) ? "Sure?" : "Delete", ol = sure(over) ? "Sure?" : "Save over";
            ax -= c.font().width(dl) + 8;
            TrialUi.button(c, ax, ry, dl, sure(del), TrialUi.tip("Delete " + n + ".json", "Click twice."),
                    () -> twice(del, () -> TrialScreen.act(Verb.DELETE, n, 0)));
            ax -= c.font().width(ol) + 11;
            TrialUi.button(c, ax, ry, ol, sure(over), TrialUi.tip("Save the character as it stands over " + n, "Click twice."),
                    () -> twice(over, () -> TrialScreen.act(Verb.SAVE, n, 0)));
        }
        TrialUi.bar(c, x + w - 2, ty, th, from, fit, list.size());
        if (list.isEmpty()) {
            c.g().drawString(c.font(), rows.isEmpty() ? "No loadouts yet: name this build and save it." : "No loadout fits.",
                    x + 2, ty + 4, TrialUi.MUTED, false);
        }
    }

    private void save() {
        if (name == null || name.getValue().isBlank()) return;
        TrialScreen.act(Verb.SAVE, name.getValue().strip(), 0);
        name.setValue("");
        name.setFocused(false);
    }

    @Override
    public void blur() {
        search.blur();
        if (name != null) name.setFocused(false);
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        if (name != null && name.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) save();
            else if (key == GLFW.GLFW_KEY_ESCAPE) name.setFocused(false);
            else name.keyPressed(key, scan, mods);
            return true;
        }
        return search.key(key, scan, mods);
    }

    @Override
    public boolean typed(char ch, int mods) {
        if (name != null && name.isFocused()) return name.charTyped(ch, mods);
        return search.typed(ch, mods);
    }

    @Override
    public boolean scrolled(double mx, double my, double dy) { return search.scrolled(mx, my, dy); }
}
