package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * What the Ledger's Bestiary page shows, built on the server and sent with the Ledger's other pages: only pages the
 * player has studied, and on each only the fields its stage has revealed (unrevealed fields are left empty, so the
 * client cannot show what the player has not learned).
 *
 * @param pages     the studied creatures, in the order they were first met in the registry
 * @param unstudied creatures this world can hold that the player has not studied (only the count is sent)
 */
public record BestiaryView(List<Page> pages, int unstudied) {
    /**
     * One studied creature.
     *
     * @param entity  the entity type id
     * @param kind    {@code BestiaryEntry.Kind#id()}
     * @param studies kills and sketches so far
     * @param stage   stages reached
     * @param stages  stages the page has
     * @param shown   bit mask of {@link Field#ordinal()}s revealed
     */
    public record Page(String entity, String kind, int studies, int stage, int stages, int shown, int level, int health,
                       List<String> habitat, String drops, List<String> weaknesses, List<String> resistances,
                       String lore, String behaviour) {
        public boolean shows(Field f) { return (shown >> f.ordinal() & 1) != 0; }
    }

    public static final BestiaryView EMPTY = new BestiaryView(List.of(), 0);

    /** Every creature the book has room for in this world: studied ones and the rest. */
    public int total() { return pages.size() + unstudied; }

    public CompoundTag write() {
        ListTag list = new ListTag();
        for (Page p : pages) {
            CompoundTag t = new CompoundTag();
            t.putString("entity", p.entity);
            t.putString("kind", p.kind);
            t.putInt("studies", p.studies);
            t.putInt("stage", p.stage);
            t.putInt("stages", p.stages);
            t.putInt("shown", p.shown);
            t.putInt("level", p.level);
            t.putInt("health", p.health);
            t.put("habitat", strings(p.habitat));
            t.putString("drops", p.drops);
            t.put("weaknesses", strings(p.weaknesses));
            t.put("resistances", strings(p.resistances));
            t.putString("lore", p.lore);
            t.putString("behaviour", p.behaviour);
            list.add(t);
        }
        CompoundTag out = new CompoundTag();
        out.put("pages", list);
        out.putInt("unstudied", unstudied);
        return out;
    }

    public static BestiaryView read(CompoundTag tag) {
        List<Page> pages = new ArrayList<>();
        ListTag list = tag.getList("pages", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            pages.add(new Page(t.getString("entity"), t.getString("kind"), t.getInt("studies"), t.getInt("stage"),
                    t.getInt("stages"), t.getInt("shown"), t.getInt("level"), t.getInt("health"),
                    strings(t.getList("habitat", Tag.TAG_STRING)), t.getString("drops"),
                    strings(t.getList("weaknesses", Tag.TAG_STRING)), strings(t.getList("resistances", Tag.TAG_STRING)),
                    t.getString("lore"), t.getString("behaviour")));
        }
        return new BestiaryView(pages, tag.getInt("unstudied"));
    }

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
