package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.Specimen;
import com.cybersicilian.exile.rules.bestiary.Specimen.Book;
import com.cybersicilian.exile.rules.bestiary.Specimen.Kind;
import com.cybersicilian.exile.rules.bestiary.StudyTrack;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * What the Ledger's Herbarium and Lapidary show, built on the server as {@link BestiaryView} is: only the pages the
 * player has studied, on each only what its stage has revealed, and the name keys for exact searches of locked pages.
 */
public record SpecimenView(List<Page> pages, Map<Book, Integer> totals, Map<Book, List<String>> locked) {
    /**
     * One studied plant or mineral.
     *
     * @param look     the items it is drawn from (its sketch)
     * @param latin    its scientific name or formula, once learned
     * @param parts    every item of it, once learned
     */
    public record Page(String id, Kind kind, StudyTrack track, Set<Field> shown, String latin, List<String> lineage, double hardness,
                       List<String> look, String gem, List<String> parts) {
        public boolean shows(Field f) { return shown.contains(f); }
    }

    public static final SpecimenView EMPTY = new SpecimenView(List.of(), Map.of(), Map.of());

    public List<Page> pages(Book book) { return pages.stream().filter(p -> p.kind.book() == book).toList(); }

    public int total(Book book) { return totals.getOrDefault(book, 0); }

    /** A specimen's page for a reader whose studies of it are on {@code track}. */
    static Page page(Specimen s, StudyTrack track) {
        Set<Field> shown = Specimen.shown(track);
        boolean taxon = shown.contains(Field.TAXON), parts = shown.contains(Field.DROPS);
        return new Page(s.id(), s.kind(), track, shown, taxon ? s.latin() : "", taxon ? s.lineage() : List.of(),
                shown.contains(Field.SIZE) ? s.hardness() : 0, s.items(), s.gem(), parts ? s.items() : List.of());
    }

    public CompoundTag write() {
        ListTag list = new ListTag();
        for (Page p : pages) {
            CompoundTag t = new CompoundTag();
            t.putString("id", p.id);
            t.putInt("kind", p.kind.ordinal());
            t.putInt("studies", p.track.studies());
            t.putIntArray("unlock_at", p.track.unlocks().stream().mapToInt(StudyTrack.Unlock::at).toArray());
            t.putIntArray("unlock_shows", p.track.unlocks().stream().mapToInt(u -> BestiaryView.mask(u.reveals())).toArray());
            t.putInt("shown", BestiaryView.mask(p.shown));
            t.putString("latin", p.latin);
            t.put("lineage", strings(p.lineage));
            t.putDouble("hardness", p.hardness);
            t.put("look", strings(p.look));
            t.putString("gem", p.gem);
            t.put("parts", strings(p.parts));
            list.add(t);
        }
        CompoundTag out = new CompoundTag();
        out.put("pages", list);
        totals.forEach((book, n) -> out.putInt(book.id(), n));
        locked.forEach((book, ids) -> out.put("locked_" + book.id(), strings(ids)));
        return out;
    }

    public static SpecimenView read(CompoundTag tag) {
        List<Page> pages = new ArrayList<>();
        for (Tag each : tag.getList("pages", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) each;
            pages.add(new Page(t.getString("id"), Kind.values()[t.getInt("kind")], BestiaryView.track(t), BestiaryView.fields(t.getInt("shown")),
                    t.getString("latin"), strings(t.getList("lineage", Tag.TAG_STRING)), t.getDouble("hardness"),
                    strings(t.getList("look", Tag.TAG_STRING)), t.getString("gem"), strings(t.getList("parts", Tag.TAG_STRING))));
        }
        Map<Book, Integer> totals = new EnumMap<>(Book.class);
        Map<Book, List<String>> locked = new EnumMap<>(Book.class);
        for (Book book : Book.values()) {
            totals.put(book, tag.getInt(book.id()));
            locked.put(book, strings(tag.getList("locked_" + book.id(), Tag.TAG_STRING)));
        }
        return new SpecimenView(pages, totals, locked);
    }

    private static ListTag strings(List<String> values) {
        ListTag out = new ListTag();
        values.forEach(s -> out.add(StringTag.valueOf(s)));
        return out;
    }

    private static List<String> strings(ListTag list) { return list.stream().map(Tag::getAsString).toList(); }
}
