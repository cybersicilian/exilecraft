package com.cybersicilian.exile_core.trial.client;

import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.cybersicilian.exile_core.trial.TrialView;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The recorded fights, newest first (their {@code index.jsonl} summaries): pick one to see its blows (how often each
 * landed, hit and killed), and copy its summary, its file's path, or every fight shown as JSON lines for an assistant.
 * Its figures stay exact at every Precision (#2142): this is the balance bench (/exile trial), read against the copied
 * JSON, not a screen of the character's.
 *
 * <p>A boss that has returned in another form (Starborn, after the Seal: #3380) is recorded under that form's own
 * name with the form in its {@code context}; the list shows both, and the form filters keep one or the other.
 */
final class FightsTab implements TrialScreen.Tab {
    /** The {@code context.form} of the form a boss is first met in; a fight recorded before forms has none. */
    private static final String FIRST_FORM = "base";
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault());

    /** One fight's summary line, read once. */
    private record Fight(String line, String file, String when, String boss, String outcome, double secs, double dps,
                         double taken, int averted, double closest, List<JsonObject> attacks, String form) {
        boolean killed() { return outcome.equals("boss_killed"); }

        /** Fought in a returned form ({@code context.form} other than the first: {@code starborn}). */
        boolean returned() { return !form.isEmpty() && !form.equals(FIRST_FORM); }
    }

    private final BiConsumer<String, String> copy;
    private final TrialSearch<Fight> search = new TrialSearch<>("Find a fight by boss or outcome",
            f -> f.boss() + " " + f.outcome() + " " + f.file() + " " + f.form(), () -> {});
    private final List<ListSearch.Filter<Fight>> filters = List.of(
            new ListSearch.Filter<>("outcome", "killed", Items.SKELETON_SKULL, Component.literal("Boss killed"), Fight::killed),
            new ListSearch.Filter<>("outcome", "not", Items.SHIELD, Component.literal("Not killed"), f -> !f.killed()),
            new ListSearch.Filter<>("form", "first", Items.IRON_INGOT, Component.literal("First form"), f -> !f.returned()),
            new ListSearch.Filter<>("form", "returned", Items.NETHER_STAR, Component.literal("Returned form (Starborn)"), Fight::returned));
    private final Map<String, Fight> read = new HashMap<>();
    private List<Fight> rows = List.of();
    private String folder = "";
    @Nullable private String chosen;
    private int blowFrom, blowY, blowH = -1;

    /** {@code copy}: text to the clipboard, and what to say once it is there. */
    FightsTab(BiConsumer<String, String> copy) { this.copy = copy; }

    @Override
    public String name() { return "Fights"; }

    @Override
    public ItemStack icon() { return new ItemStack(Items.PAPER); }

    @Override
    public void update(TrialView v) {
        folder = v.folder();
        List<Fight> out = new ArrayList<>();
        for (String line : v.fights()) {
            Fight f = read.computeIfAbsent(line, FightsTab::parse);
            if (f != null) out.add(f);
        }
        read.keySet().retainAll(new HashSet<>(v.fights()));
        if (!out.equals(rows)) rows = out;
        if (chosen == null && !rows.isEmpty()) chosen = rows.getFirst().file();
    }

    private static @Nullable Fight parse(String line) {
        try {
            JsonObject o = JsonParser.parseString(line).getAsJsonObject();
            String started = str(o, "started");
            String when = started.isEmpty() ? "" : WHEN.format(Instant.parse(started));
            String boss = str(o, "boss_name").isEmpty() ? str(o, "boss") : str(o, "boss_name");
            List<JsonObject> attacks = new ArrayList<>();
            if (o.get("attacks") instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject row) attacks.add(row);
            return new Fight(line, str(o, "file"), when, boss, str(o, "outcome"), num(o, "duration_s"), num(o, "boss_dps"),
                    num(o, "damage_taken"), (int) num(o, "deaths_averted"), num(o, "closest_call_vital"), attacks,
                    o.get("context") instanceof JsonObject ctx ? str(ctx, "form") : "");
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String str(JsonObject o, String key) {
        return o.get(key) != null && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : "";
    }

    private static double num(JsonObject o, String key) {
        return o.get(key) != null && o.get(key).isJsonPrimitive() && o.get(key).getAsJsonPrimitive().isNumber() ? o.get(key).getAsDouble() : 0;
    }

    private static String f1(double d) { return String.format(Locale.ROOT, "%.1f", d); }

    private static String pct(double d) { return Math.round(d * 100) + "%"; }

    @Override
    public void draw(TrialUi.Ctx c, int x, int y, int w, int h) {
        String all = "Copy all shown";
        int aw = c.font().width(all) + 8;
        TrialUi.button(c, x + w - aw, y - 1, all, false, TrialUi.tip("Every fight the search keeps, one JSON line each",
                "Paste it to an assistant with what you felt."), () -> copy.accept(String.join("\n",
                search.kept().stream().map(Fight::line).toList()), "Copied " + search.kept().size() + " fight summaries."));
        int top = search.draw(c, x, y, w - aw - 8, rows, filters) + 2;
        int listH = Math.max(TrialUi.ROW * 3 + 13, (y + h - top) * 9 / 20);
        list(c, x, top, w, listH);
        Fight f = search.kept().stream().filter(r -> r.file().equals(chosen)).findFirst().orElse(null);
        if (f == null) {
            blowH = -1;
            if (rows.isEmpty()) c.g().drawString(c.font(), "No fights yet: turn Record on and fight a boss.", x + 2, top + 18, TrialUi.MUTED, false);
            return;
        }
        detail(c, f, x, top + listH + 6, w, y + h - top - listH - 6);
    }

    private void list(TrialUi.Ctx c, int x, int y, int w, int h) {
        int[] at = {2, 62, w * 42 / 100, w - 214, w - 172, w - 130, w - 84, w - 42};
        TrialUi.head(c, x, y, w, new TrialUi.Col("When", at[0]), new TrialUi.Col("Boss", at[1]), new TrialUi.Col("Outcome", at[2]),
                new TrialUi.Col("Time", at[3]), new TrialUi.Col("DPS", at[4]), new TrialUi.Col("Taken", at[5]),
                new TrialUi.Col("Saved", at[6]), new TrialUi.Col("Closest", at[7]));
        int ty = y + 13, th = h - 13, fit = th / TrialUi.ROW;
        List<Fight> kept = search.kept();
        int from = search.from(kept.size(), fit, x, ty, w, th);
        for (int i = from; i < Math.min(kept.size(), from + fit); i++) {
            Fight f = kept.get(i);
            int ry = ty + (i - from) * TrialUi.ROW;
            boolean lit = f.file().equals(chosen);
            if (lit) c.g().fill(x, ry, x + w - 4, ry + TrialUi.ROW, TrialUi.HOVER);
            else TrialUi.row(c, x, ry, w - 4, i);
            int ink = lit ? TrialUi.GILT_HI : TrialUi.TEXT;
            String[] cells = {f.when(), f.boss(), f.outcome().replace('_', ' '), Math.round(f.secs()) + " s", f1(f.dps()), f1(f.taken()),
                    Integer.toString(f.averted()), pct(f.closest())};
            for (int k = 0; k < cells.length; k++) {
                int right = k + 1 < at.length ? at[k + 1] - 4 : w - 4;
                int colour = k == 2 ? (f.killed() ? TrialUi.GOOD : TrialUi.MUTED) : k == 6 && f.averted() > 0 ? TrialUi.BAD : ink;
                TrialUi.clip(c, cells[k], x + at[k], ry + 2, right - at[k], colour);
            }
            c.spots().add(x, ry, w - 4, TrialUi.ROW, () -> {
                chosen = f.file();
                blowFrom = 0;
            }, null, TrialUi.tip(f.file(), "Saved: deaths averted. Closest: the lowest vital health (head or torso)."));
        }
        TrialUi.bar(c, x + w - 2, ty, th, from, fit, kept.size());
    }

    private void detail(TrialUi.Ctx c, Fight f, int x, int y, int w, int h) {
        DuskArt.rule(c.g(), x, y - 3, w);
        TrialUi.clip(c, f.boss() + ": " + f.outcome().replace('_', ' ') + ", " + Math.round(f.secs()) + " s", x + 2, y + 1, w / 2, TrialUi.HEAD);
        Path file = Path.of(folder, "fights", f.file());
        int bx = x + w;
        String[] labels = {"Copy path", "Copy summary"};
        bx -= c.font().width(labels[0]) + 8;
        TrialUi.button(c, bx, y, labels[0], false, TrialUi.tip(file.toString(), "The whole fight: events, samples, loadout."),
                () -> copy.accept(file.toString(), "Copied the fight file's path."));
        bx -= c.font().width(labels[1]) + 11;
        TrialUi.button(c, bx, y, labels[1], false, TrialUi.tip("This fight's summary as JSON"),
                () -> copy.accept(f.line(), "Copied the summary of " + f.boss() + "."));
        int top = y + 14, w0 = w - 4;
        int[] at = {2, w0 - 230, w0 - 186, w0 - 142, w0 - 96, w0 - 50};
        TrialUi.head(c, x, top, w, new TrialUi.Col("Blow", at[0]), new TrialUi.Col("Landed", at[1]), new TrialUi.Col("Hit", at[2]),
                new TrialUi.Col("Per hit", at[3]), new TrialUi.Col("Lethal", at[4]), new TrialUi.Col("Tell", at[5]));
        int ty = top + 13, fit = Math.max(1, (y + h - ty) / TrialUi.ROW);
        blowY = ty;
        blowH = fit * TrialUi.ROW;
        blowFrom = Math.max(0, Math.min(blowFrom, f.attacks().size() - fit));
        for (int i = blowFrom; i < Math.min(f.attacks().size(), blowFrom + fit); i++) {
            JsonObject a = f.attacks().get(i);
            int ry = ty + (i - blowFrom) * TrialUi.ROW;
            TrialUi.row(c, x, ry, w - 4, i);
            String blow = str(a, "attack");
            String shortName = blow.substring(blow.lastIndexOf('.') + 1);
            TrialUi.clip(c, shortName, x + at[0], ry + 2, at[1] - at[0] - 4, TrialUi.TEXT);
            String[] cells = {(int) num(a, "landed") + "/" + (int) num(a, "started"), pct(num(a, "hit_rate")), f1(num(a, "damage_per_hit")),
                    Integer.toString((int) num(a, "lethal")), f1(num(a, "tell_s")) + " s"};
            for (int k = 0; k < cells.length; k++) {
                int colour = k == 3 && num(a, "lethal") > 0 ? TrialUi.BAD : TrialUi.TEXT;
                c.g().drawString(c.font(), cells[k], x + at[k + 1], ry + 2, colour, false);
            }
            c.spots().add(x, ry, w - 4, TrialUi.ROW, null, null, TrialUi.tip(blow, "Landed: wind-ups that landed, of those started.",
                    "Hit: landed ones that hurt anyone. " + (int) num(a, "player_hits") + " player hits, " + f1(num(a, "damage")) + " damage."));
        }
        TrialUi.bar(c, x + w - 2, ty, blowH, blowFrom, fit, f.attacks().size());
        if (f.attacks().isEmpty()) c.g().drawString(c.font(), "No named blows: this boss is logged by cause only.", x + 2, ty + 2, TrialUi.MUTED, false);
    }

    @Override
    public void blur() { search.blur(); }

    @Override
    public boolean key(int key, int scan, int mods) { return search.key(key, scan, mods); }

    @Override
    public boolean typed(char ch, int mods) { return search.typed(ch, mods); }

    @Override
    public boolean scrolled(double mx, double my, double dy) {
        if (blowH > 0 && my >= blowY && my < blowY + blowH) {
            blowFrom = Math.max(0, blowFrom - (int) Math.signum(dy) * 3);
            return true;
        }
        return search.scrolled(mx, my, dy);
    }
}
