package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.api.ExileServices;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ledger's Realm page (docs/plans/ck3-layer.md C11, #2318): this character's place in the realm records, as rows
 * by section: their house's people, its titles, its claims (with where they came from), its pacts and grudges, and the
 * plots they know of (signs of one on the house, the house's own schemes). Each row is an icon, a short name and a
 * figure; its plain words show on hover (icons before words). Exile Legends fills it ({@link ExileServices#realm});
 * sent under {@value #KEY}, and the client keeps the last in {@link #latest}.
 *
 * @param house the page title, or "" when no realm provider is installed
 */
public record RealmPage(String house, List<Row> rows) {
    public static final String KEY = "realm";
    public static final RealmPage EMPTY = new RealmPage("", List.of());
    /** Client: the page from the last Ledger the server sent. */
    public static RealmPage latest = EMPTY;

    public RealmPage {
        rows = List.copyOf(rows);
    }

    /** Where a row stands on the page: the house and its titles on the left, its dealings on the right. */
    public enum Section { HOUSE, TITLES, CLAIMS, PACTS, GRUDGES, PLOTS, COUNCIL }

    /** What a row's icon shows. */
    public enum Icon { LEADER, MEMBER, KIN, BARONY, DUCHY, KINGDOM, CLAIM, FORGED, PACT, GRUDGE, HELD_AGAINST, SIGN, SCHEME, TABLE }

    /** One row: its icon, its name, a short figure beside it ("" for none), and the plain line its hover shows. */
    public record Row(Section section, Icon icon, String name, String figure, String detail) {}

    public boolean any() { return !house.isEmpty(); }

    public List<Row> of(Section s) { return rows.stream().filter(r -> r.section() == s).toList(); }

    public static CompoundTag write(ServerPlayer p) { return ExileServices.realm().page(p).tag(); }

    public CompoundTag tag() {
        CompoundTag t = new CompoundTag();
        t.putString("house", house);
        ListTag l = new ListTag();
        for (Row r : rows) {
            CompoundTag c = new CompoundTag();
            c.putString("section", r.section().name());
            c.putString("icon", r.icon().name());
            c.putString("name", r.name());
            c.putString("figure", r.figure());
            c.putString("detail", r.detail());
            l.add(c);
        }
        t.put("rows", l);
        return t;
    }

    public static RealmPage read(CompoundTag t) {
        List<Row> rows = new ArrayList<>();
        ListTag l = t.getList("rows", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag c = l.getCompound(i);
            Section s = parse(Section.class, c.getString("section"));
            Icon icon = parse(Icon.class, c.getString("icon"));
            if (s == null || icon == null) continue;
            rows.add(new Row(s, icon, c.getString("name"), c.getString("figure"), c.getString("detail")));
        }
        return new RealmPage(t.getString("house"), rows);
    }

    private static <E extends Enum<E>> E parse(Class<E> k, String name) {
        try {
            return Enum.valueOf(k, name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
