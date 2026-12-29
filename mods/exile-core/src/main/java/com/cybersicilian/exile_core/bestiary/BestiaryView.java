package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.Drops.Drop;
import com.cybersicilian.exile.rules.bestiary.Ecology;
import com.cybersicilian.exile.rules.bestiary.Ecology.Side;
import com.cybersicilian.exile.rules.bestiary.StudyTrack;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * What the Ledger's Bestiary page shows, built on the server and sent with the Ledger's other pages: only pages the
 * player has studied, and on each only the fields its stage has revealed (unrevealed fields are left empty, so the
 * client cannot show what the player has not learned). Which fields a page will still show, and at how many studies, is
 * sent too ({@link Page#track}): that is what its progress bars count to.
 *
 * @param pages     the studied creatures, in the order they were first met in the registry
 * @param unstudied creatures this world can hold that the player has not studied (also read from older servers)
 * @param locked    ids only, for exact name searches before the first study
 */
public record BestiaryView(List<Page> pages, int unstudied, List<String> locked) {
    /**
     * One studied creature.
     *
     * @param entity the entity type id
     * @param kind   {@code BestiaryEntry.Kind#id()}
     * @param track  kills and sketches so far, and what each count shows
     * @param shown  bit mask of {@link Field#ordinal()}s revealed
     * @param damage its blow, half hearts (0 when it strikes none or health is not yet known)
     * @param read   its level against the viewer's, a {@link com.cybersicilian.exile.rules.LevelGap.Read} ordinal
     * @param armour its armour points
     * @param drops  what it drops
     * @param traits {@link BodyTrait#id()}s, rarest first
     * @param foods  item ids the player knows it likes
     * @param unfed  how many more it likes
     */
    public record Page(String entity, String kind, StudyTrack track, int shown, int level, int read, int health, int damage, int armour,
                       List<String> habitat, List<Drop> drops, List<String> weaknesses, List<String> resistances,
                       List<String> traits, Ecology ecology, String lore, String behaviour,
                       List<String> foods, int unfed, LastIteration lastDeath, String abundance) {
        public boolean shows(Field f) { return (shown >> f.ordinal() & 1) != 0; }
    }

    public static final BestiaryView EMPTY = new BestiaryView(List.of(), 0, List.of());

    /** Every creature the book has room for in this world: studied ones and the rest. */
    public int total() { return pages.size() + unstudied; }

    /** A set of fields as the bit mask pages carry. */
    static int mask(Set<Field> fields) {
        int mask = 0;
        for (Field f : fields) mask |= 1 << f.ordinal();
        return mask;
    }

    static Set<Field> fields(int mask) {
        Set<Field> out = EnumSet.noneOf(Field.class);
        for (Field f : Field.values()) if ((mask >> f.ordinal() & 1) != 0) out.add(f);
        return out;
    }

    public CompoundTag write() {
        ListTag list = new ListTag();
        for (Page p : pages) {
            CompoundTag t = new CompoundTag();
            t.putString("entity", p.entity);
            t.putString("kind", p.kind);
            t.putInt("studies", p.track.studies());
            t.putIntArray("unlock_at", p.track.unlocks().stream().mapToInt(StudyTrack.Unlock::at).toArray());
            t.putIntArray("unlock_shows", p.track.unlocks().stream().mapToInt(u -> mask(u.reveals())).toArray());
            t.putInt("shown", p.shown);
            t.putInt("level", p.level);
            t.putInt("read", p.read);
            t.putInt("health", p.health);
            t.putInt("damage", p.damage);
            t.putInt("armour", p.armour);
            t.put("habitat", strings(p.habitat));
            t.put("drops", drops(p.drops));
            t.put("weaknesses", strings(p.weaknesses));
            t.put("resistances", strings(p.resistances));
            t.put("traits", strings(p.traits));
            t.put("hunts", side(p.ecology.hunts()));
            t.put("hunted_by", side(p.ecology.huntedBy()));
            t.put("flees", side(p.ecology.flees()));
            t.putIntArray("group", new int[] {p.ecology.least(), p.ecology.most()});
            t.putString("lore", p.lore);
            t.putString("behaviour", p.behaviour);
            t.put("foods", strings(p.foods));
            t.putInt("unfed", p.unfed);
            if (p.lastDeath != null && !p.lastDeath.empty()) t.put("last_death", p.lastDeath.write());
            if (p.abundance != null && !p.abundance.isEmpty()) t.putString("abundance", p.abundance);
            list.add(t);
        }
        CompoundTag out = new CompoundTag();
        out.put("pages", list);
        out.putInt("unstudied", unstudied);
        out.put("locked", strings(locked));
        return out;
    }

    public static BestiaryView read(CompoundTag tag) {
        List<Page> pages = new ArrayList<>();
        ListTag list = tag.getList("pages", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            pages.add(new Page(t.getString("entity"), t.getString("kind"), track(t), t.getInt("shown"), t.getInt("level"), t.getInt("read"),
                    t.getInt("health"), t.getInt("damage"), t.getInt("armour"),
                    strings(t.getList("habitat", Tag.TAG_STRING)), drops(t.getList("drops", Tag.TAG_COMPOUND)),
                    strings(t.getList("weaknesses", Tag.TAG_STRING)), strings(t.getList("resistances", Tag.TAG_STRING)),
                    strings(t.getList("traits", Tag.TAG_STRING)), ecology(t),
                    t.getString("lore"), t.getString("behaviour"),
                    strings(t.getList("foods", Tag.TAG_STRING)), t.getInt("unfed"),
                    LastIteration.read(t.getCompound("last_death")), t.getString("abundance")));
        }
        return new BestiaryView(pages, tag.getInt("unstudied"), strings(tag.getList("locked", Tag.TAG_STRING)));
    }

    static StudyTrack track(CompoundTag t) {
        int[] at = t.getIntArray("unlock_at"), shows = t.getIntArray("unlock_shows");
        List<StudyTrack.Unlock> unlocks = new ArrayList<>();
        for (int i = 0; i < Math.min(at.length, shows.length); i++) unlocks.add(new StudyTrack.Unlock(at[i], fields(shows[i])));
        return new StudyTrack(t.getInt("studies"), unlocks);
    }

    private static ListTag drops(List<Drop> drops) {
        ListTag out = new ListTag();
        for (Drop d : drops) {
            CompoundTag t = new CompoundTag();
            t.putString("item", d.item());
            t.putIntArray("n", new int[] {d.min(), d.max()});
            t.putFloat("chance", (float) d.chance());
            out.add(t);
        }
        return out;
    }

    private static List<Drop> drops(ListTag list) {
        List<Drop> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            int[] n = t.getIntArray("n");
            if (n.length == 2) out.add(new Drop(t.getString("item"), n[0], n[1], t.getFloat("chance")));
        }
        return out;
    }

    private static CompoundTag side(Side side) {
        CompoundTag t = new CompoundTag();
        t.put("known", strings(side.known()));
        t.putInt("others", side.others());
        return t;
    }

    private static Ecology ecology(CompoundTag t) {
        int[] group = t.getIntArray("group");
        return new Ecology(side(t.getCompound("hunts")), side(t.getCompound("hunted_by")), side(t.getCompound("flees")),
                group.length == 2 ? group[0] : 0, group.length == 2 ? group[1] : 0);
    }

    private static Side side(CompoundTag t) { return new Side(strings(t.getList("known", Tag.TAG_STRING)), t.getInt("others")); }

    private static ListTag strings(List<String> values) {
        ListTag out = new ListTag();
        for (String s : values) out.add(StringTag.valueOf(s));
        return out;
    }

    private static List<String> strings(ListTag list) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) out.add(list.getString(i));
        return out;
    }
}
