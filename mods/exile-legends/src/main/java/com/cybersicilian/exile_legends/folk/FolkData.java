package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.story.Past;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Every townsperson Legends knows ({@link Folk}, keyed by the Commons Townsperson UUID), saved with the overworld. */
public final class FolkData extends SavedData {
    private static final String NAME = "exile_legends_folk";

    public final Map<UUID, Folk> folk = new HashMap<>();
    /** Word left by those who went, until it comes off the Census Board. */
    public final List<Breaks.Letter> letters = new ArrayList<>();

    /** What is going on between them, and what lately was ({@link com.cybersicilian.exile_legends.tale.Tale}). */
    public final List<com.cybersicilian.exile_legends.tale.Tale> tales = new ArrayList<>();

    public static FolkData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(FolkData::new, FolkData::load, null), NAME);
    }

    public List<Folk> ofTown(UUID town) {
        return folk.values().stream().filter(f -> town.equals(f.town)).toList();
    }

    public String name(UUID id) {
        Folk f = folk.get(id);
        return f != null ? f.name : "a townsperson";
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Folk f : folk.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", f.id);
            if (f.town != null) t.putUUID("town", f.town);
            t.putString("name", f.name);
            if (!f.family.isEmpty()) t.putString("family", f.family);
            ListTag traits = new ListTag();
            f.traits.forEach(s -> traits.add(StringTag.valueOf(s)));
            t.put("traits", traits);
            CompoundTag likes = new CompoundTag();
            likes.putString("material", f.likes.material());
            likes.putString("materialName", f.likes.materialName());
            likes.putString("food", f.likes.food());
            likes.putString("foodName", f.likes.foodName());
            likes.putString("foodCommodity", f.likes.foodCommodity());
            likes.putString("room", f.likes.room());
            t.put("likes", likes);
            ListTag mems = new ListTag();
            for (Memory m : f.memories()) {
                CompoundTag mt = new CompoundTag();
                mt.putString("kind", m.kind());
                mt.putInt("weight", m.weight());
                mt.putLong("day", m.day());
                mt.putInt("fade", m.fadeDays());
                if (m.about() != null) mt.putUUID("about", m.about());
                mt.putString("detail", m.detail());
                mems.add(mt);
            }
            t.put("memories", mems);
            ListTag ties = new ListTag();
            for (Tie tie : f.ties.values()) {
                CompoundTag tt = new CompoundTag();
                tt.putUUID("other", tie.other());
                tt.putString("kind", tie.kind().id());
                tt.putLong("since", tie.since());
                if (!tie.why().isEmpty()) tt.putString("why", tie.why());
                ties.add(tt);
            }
            t.put("ties", ties);
            if (f.refuses != null) t.putUUID("refuses", f.refuses);
            t.putLong("refuseUntil", f.refuseUntil);
            t.putLong("sulkUntil", f.sulkUntil);
            t.putLong("lastBlack", f.lastBlackDay);
            if (f.looming != null) t.put("looming", saveLooming(f.looming));
            if (f.breaking != null) t.put("breaking", saveBreaking(f.breaking));
            if (f.moves > 0) t.putInt("moves", f.moves);
            t.putInt("age", f.age);
            t.putLong("agedOn", f.agedOn);
            if (f.past != null) t.put("past", savePast(f.past));
            if (f.want != null) t.put("want", saveWant(f.want));
            if (f.wantMetOn >= 0) t.putLong("wantMetOn", f.wantMetOn);
            if (!f.words.isEmpty()) t.put("words", WordHooks.save(f.words));
            saveStories(f.stories, t);
            list.add(t);
        }
        tag.put("folk", list);
        ListTag posted = new ListTag();
        for (Breaks.Letter l : letters) posted.add(saveLetter(l));
        tag.put("letters", posted);
        tag.put("tales", com.cybersicilian.exile_legends.tale.TaleCodec.save(tales));
        return tag;
    }

    static void saveStories(PersonalStories stories, CompoundTag tag) {
        var memories = stories.entries();
        if (memories.isEmpty()) return;
        ListTag rows = new ListTag();
        memories.forEach((key, m) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("listener", key.listener());
            row.putString("trade", key.trade());
            row.putString("topic", key.topic());
            row.putString("path", m.path());
            row.putLong("day", m.day());
            rows.add(row);
        });
        tag.put("personalStories", rows);
    }

    static void loadStories(PersonalStories stories, CompoundTag tag) {
        for (Tag raw : tag.getList("personalStories", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag) raw;
            if (row.hasUUID("listener")) stories.restore(row.getUUID("listener"), row.getString("trade"),
                    row.getString("topic"), row.getString("path"), row.getLong("day"));
        }
    }

    private static CompoundTag saveWant(com.cybersicilian.exile.rules.folk.Wants.Want w) {
        CompoundTag t = new CompoundTag();
        t.putString("kind", w.kind().id());
        if (w.rival() != null) t.putUUID("rival", w.rival());
        t.putString("detail", w.detail());
        t.putLong("since", w.since());
        t.putInt("mark", w.mark());
        return t;
    }

    /** A saved want, or null when its kind is no longer one (it is drawn again). */
    private static com.cybersicilian.exile.rules.folk.Wants.Want loadWant(CompoundTag t) {
        com.cybersicilian.exile.rules.folk.Wants.Kind kind = com.cybersicilian.exile.rules.folk.Wants.Kind.byId(t.getString("kind"));
        if (kind == null || (kind.rivalrous() && !t.hasUUID("rival"))) return null;
        return new com.cybersicilian.exile.rules.folk.Wants.Want(kind, t.hasUUID("rival") ? t.getUUID("rival") : null,
                t.getString("detail"), t.getLong("since"), t.getInt("mark"));
    }

    private static CompoundTag savePast(Past.Facts p) {
        CompoundTag t = new CompoundTag();
        t.putInt("origin", p.origin().v());
        t.putString("originKind", p.originKind().name());
        t.putLong("originEvent", p.originEvent());
        t.putString("befell", p.befell().name());
        t.putLong("experienceEvent", p.experienceEvent());
        t.putString("tieKind", p.tieKind().name());
        p.wrongedByHouse().ifPresent(h -> t.putInt("wrongedByHouse", h.v()));
        p.tiedSite().ifPresent(s -> t.putInt("tiedSite", s.v()));
        return t;
    }

    private static Past.Facts loadPast(CompoundTag t) {
        try {
            SiteId origin = new SiteId(t.getInt("origin"));
            Past.OriginKind originKind = Past.OriginKind.valueOf(t.getString("originKind"));
            Past.BefellKind befell = Past.BefellKind.valueOf(t.getString("befell"));
            Past.TieKind tieKind = Past.TieKind.valueOf(t.getString("tieKind"));
            Optional<HouseId> house = t.contains("wrongedByHouse") ? Optional.of(new HouseId(t.getInt("wrongedByHouse"))) : Optional.empty();
            Optional<SiteId> site = t.contains("tiedSite") ? Optional.of(new SiteId(t.getInt("tiedSite"))) : Optional.empty();
            return new Past.Facts(origin, originKind, t.getLong("originEvent"), befell, t.getLong("experienceEvent"),
                    tieKind, house, site);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static CompoundTag saveLooming(Breaks.Looming l) {
        CompoundTag t = new CompoundTag();
        t.putString("what", l.what().name());
        t.putLong("signed", l.signed());
        if (l.other() != null) t.putUUID("other", l.other());
        t.putString("need", l.need());
        t.putBoolean("room", l.room());
        return t;
    }

    private static CompoundTag saveBreaking(Breaks.Breaking b) {
        CompoundTag t = new CompoundTag();
        t.putString("what", b.what.name());
        t.putLong("since", b.since);
        if (b.other != null) t.putUUID("other", b.other);
        t.putDouble("floor", b.floor);
        t.putLong("hour", b.hour);
        return t;
    }

    private static CompoundTag saveLetter(Breaks.Letter l) {
        CompoundTag t = new CompoundTag();
        t.putUUID("town", l.town());
        t.putUUID("who", l.who());
        t.putString("name", l.name());
        t.putString("to", l.toName());
        t.putString("why", l.why().key());
        t.putString("detail", l.why().detail());
        t.putLong("day", l.day());
        return t;
    }

    private static Breaks.Looming loadLooming(CompoundTag t) {
        return blackMood(t).map(what -> new Breaks.Looming(what, t.getLong("signed"), t.hasUUID("other") ? t.getUUID("other") : null,
                t.getString("need"), t.getBoolean("room"))).orElse(null);
    }

    private static Breaks.Breaking loadBreaking(CompoundTag t) {
        return blackMood(t).map(what -> new Breaks.Breaking(what, t.getLong("since"), t.hasUUID("other") ? t.getUUID("other") : null,
                t.getDouble("floor"), t.getLong("hour"))).orElse(null);
    }

    private static Optional<FolkRules.BlackMood> blackMood(CompoundTag t) {
        try {
            return Optional.of(FolkRules.BlackMood.valueOf(t.getString("what")));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static FolkData load(CompoundTag tag, HolderLookup.Provider registries) {
        FolkData d = new FolkData();
        for (Tag raw : tag.getList("folk", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Folk f = new Folk(t.getUUID("id"), t.hasUUID("town") ? t.getUUID("town") : null, t.getString("name"));
            loadStories(f.stories, t);
            f.family = t.getString("family");   // "" for folk named before #2516: no family passes from them
            for (Tag s : t.getList("traits", Tag.TAG_STRING)) f.traits.add(s.getAsString());
            CompoundTag l = t.getCompound("likes");
            f.likes = new Likes(l.getString("material"), l.getString("materialName"), l.getString("food"),
                    l.getString("foodName"), l.getString("foodCommodity"), l.getString("room"));
            for (Tag m : t.getList("memories", Tag.TAG_COMPOUND)) {
                CompoundTag mt = (CompoundTag) m;
                f.restore(new Memory(mt.getString("kind"), mt.getInt("weight"), mt.getLong("day"), mt.getInt("fade"),
                        mt.hasUUID("about") ? mt.getUUID("about") : null, mt.getString("detail")));
            }
            for (Tag x : t.getList("ties", Tag.TAG_COMPOUND)) {
                CompoundTag tt = (CompoundTag) x;
                Tie.Kind kind = Tie.Kind.byId(tt.getString("kind"));
                if (kind != null) f.ties.put(tt.getUUID("other"), new Tie(tt.getUUID("other"), kind, tt.getLong("since"), tt.getString("why")));
            }
            f.refuses = t.hasUUID("refuses") ? t.getUUID("refuses") : null;
            f.refuseUntil = t.getLong("refuseUntil");
            f.sulkUntil = t.getLong("sulkUntil");
            f.lastBlackDay = t.getLong("lastBlack");
            if (t.contains("looming", Tag.TAG_COMPOUND)) f.looming = loadLooming(t.getCompound("looming"));
            if (t.contains("breaking", Tag.TAG_COMPOUND)) f.breaking = loadBreaking(t.getCompound("breaking"));
            f.moves = t.getInt("moves");
            // Folk saved before ageing (#1898) arrive with a drawn age, as a newcomer does.
            f.age = t.contains("age") ? t.getInt("age")
                    : com.cybersicilian.exile.rules.folk.Ageing.arrivalAge(new Random(f.id.getLeastSignificantBits() ^ 0x5eed_a9e1L));
            f.agedOn = t.contains("agedOn") ? t.getLong("agedOn") : -1;
            if (t.contains("past", Tag.TAG_COMPOUND)) f.past = loadPast(t.getCompound("past"));
            if (t.contains("want", Tag.TAG_COMPOUND)) f.want = loadWant(t.getCompound("want"));
            f.wantMetOn = t.contains("wantMetOn") ? t.getLong("wantMetOn") : -1;
            f.words = WordHooks.load(t.getList("words", Tag.TAG_COMPOUND));
            d.folk.put(f.id, f);
        }
        for (Tag raw : tag.getList("letters", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            d.letters.add(new Breaks.Letter(t.getUUID("town"), t.getUUID("who"), t.getString("name"), t.getString("to"),
                    new FolkRules.Thought(t.getString("why"), t.getString("detail")), t.getLong("day")));
        }
        for (Tag raw : tag.getList("tales", Tag.TAG_COMPOUND)) {
            com.cybersicilian.exile_legends.tale.TaleCodec.load((CompoundTag) raw).ifPresent(d.tales::add);
        }
        return d;
    }
}
