package com.cybersicilian.exile_legends.record;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The Founding Record as this world has it, saved with the overworld: the cast, their relations, the site slots and
 * where each is bound, the authored lore books (JSON, the docs/worldgen.md format) and which Commons towns were
 * founded by whom. The events themselves live in the Chronicle (negative days).
 *
 * <p>Other mods read it through the static helpers: {@link #books(MinecraftServer)} for Exile Core's book item (#45),
 * {@link #founderOf(MinecraftServer, UUID)} for a town's founder, {@link #siteAt(MinecraftServer, String)} to resolve a
 * Chronicle entry's {@code site} arg ("survey_post:3") to a place once it is bound.
 */
public final class RecordData extends SavedData {
    private static final String NAME = "exile_legends_record";

    /** A site slot and, once a matching structure or town has generated, where it is. */
    public static final class Slot {
        public final FoundingRecord.Site site;
        public String dimension;
        public BlockPos pos;

        Slot(FoundingRecord.Site site) { this.site = site; }

        public boolean bound() { return pos != null; }

        public String key() { return site.kind().id() + ":" + site.id(); }
    }

    boolean written;
    long seed;
    final List<FoundingRecord.Figure> figures = new ArrayList<>();
    final List<FoundingRecord.Relation> relations = new ArrayList<>();
    final List<Slot> slots = new ArrayList<>();
    final List<String> books = new ArrayList<>();
    /** Ids of the books already put out at their home site ({@link RecordShelves}). */
    final Set<String> shelved = new HashSet<>();
    /** Commons town id to the Record figure who founded it. */
    final Map<UUID, Integer> townFounders = new LinkedHashMap<>();
    /** Commons towns already looked at, so each is checked once. */
    final Set<UUID> seenTowns = new HashSet<>();

    public static RecordData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(RecordData::new, RecordData::load, null), NAME);
    }

    public boolean written() { return written; }

    public List<FoundingRecord.Figure> figures() { return figures; }

    public List<FoundingRecord.Relation> relations() { return relations; }

    public List<Slot> slots() { return slots; }

    /** The authored lore books, one JSON object each (id, kind, title, author, act, text, home). */
    public static List<String> books(MinecraftServer server) { return List.copyOf(get(server).books); }

    /** The Record name of the founder of a Commons town, if it grew from a generated village the Record knows. */
    public static Optional<String> founderOf(MinecraftServer server, UUID townId) {
        RecordData d = get(server);
        Integer f = d.townFounders.get(townId);
        return f == null || f >= d.figures.size() ? Optional.empty() : Optional.of(d.figures.get(f).name());
    }

    /** Where a site slot ("survey_post:3", as in a Chronicle entry's site arg) is, once bound. */
    public static Optional<Slot> siteAt(MinecraftServer server, String key) {
        for (Slot s : get(server).slots) if (s.key().equals(key) && s.bound()) return Optional.of(s);
        return Optional.empty();
    }

    /** Takes in a freshly generated Record (main thread). */
    void accept(FoundingRecord.Result r, List<LoreBooks.Book> written) {
        this.written = true;
        this.seed = r.seed();
        figures.clear();
        figures.addAll(r.figures());
        relations.clear();
        relations.addAll(r.relations());
        slots.clear();
        for (FoundingRecord.Site s : r.sites()) slots.add(new Slot(s));
        books.clear();
        shelved.clear();
        for (LoreBooks.Book b : written) books.add(b.toJson());
        setDirty();
    }

    /** Binds the first unbound slot of a kind to a place; returns it, or empty when every slot of that kind is bound. */
    Optional<Slot> bind(FoundingRecord.SiteKind kind, String dimension, BlockPos pos) {
        for (Slot s : slots) {
            if (s.site.kind() == kind && !s.bound()) {
                s.dimension = dimension;
                s.pos = pos.immutable();
                setDirty();
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    FoundingRecord.Figure founderOfSite(int siteId) {
        for (FoundingRecord.Figure f : figures) if (f.site == siteId && f.role == FoundingRecord.Role.FOUNDER) return f;
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("written", written);
        tag.putLong("seed", seed);
        ListTag fs = new ListTag();
        for (FoundingRecord.Figure f : figures) {
            CompoundTag t = new CompoundTag();
            t.putString("given", f.given);
            t.putString("family", f.family);
            t.putString("role", f.role.name());
            t.putString("faction", f.faction.name());
            t.putInt("born", f.bornYear);
            t.putInt("died", f.diedYear);
            t.putBoolean("foundry", f.wentToFoundry);
            t.putInt("site", f.site);
            fs.add(t);
        }
        tag.put("figures", fs);
        ListTag rs = new ListTag();
        for (FoundingRecord.Relation r : relations) rs.add(new net.minecraft.nbt.IntArrayTag(new int[] {r.a(), r.b(), r.kind().ordinal()}));
        tag.put("relations", rs);
        ListTag ss = new ListTag();
        for (Slot s : slots) {
            CompoundTag t = new CompoundTag();
            t.putString("kind", s.site.kind().id());
            t.putString("name", s.site.name());
            if (s.bound()) {
                t.putString("dim", s.dimension);
                t.putIntArray("pos", new int[] {s.pos.getX(), s.pos.getY(), s.pos.getZ()});
            }
            ss.add(t);
        }
        tag.put("sites", ss);
        ListTag bs = new ListTag();
        for (String b : books) bs.add(StringTag.valueOf(b));
        tag.put("books", bs);
        ListTag sh = new ListTag();
        for (String b : shelved) sh.add(StringTag.valueOf(b));
        tag.put("shelved", sh);
        CompoundTag towns = new CompoundTag();
        townFounders.forEach((k, v) -> towns.putInt(k.toString(), v));
        tag.put("town_founders", towns);
        ListTag seen = new ListTag();
        for (UUID u : seenTowns) seen.add(StringTag.valueOf(u.toString()));
        tag.put("seen_towns", seen);
        return tag;
    }

    private static RecordData load(CompoundTag tag, HolderLookup.Provider registries) {
        RecordData d = new RecordData();
        d.written = tag.getBoolean("written");
        d.seed = tag.getLong("seed");
        int id = 0;
        for (Tag raw : tag.getList("figures", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            FoundingRecord.Figure f = new FoundingRecord.Figure(id++, t.getString("given"), t.getString("family"),
                    enumOr(FoundingRecord.Role.class, t.getString("role"), FoundingRecord.Role.WANDERER),
                    enumOr(FoundingRecord.Faction.class, t.getString("faction"), FoundingRecord.Faction.SURVIVOR),
                    t.getInt("born"));
            f.diedYear = t.getInt("died");
            f.wentToFoundry = t.getBoolean("foundry");
            f.site = t.getInt("site");
            d.figures.add(f);
        }
        FoundingRecord.RelationKind[] kinds = FoundingRecord.RelationKind.values();
        for (Tag raw : tag.getList("relations", Tag.TAG_INT_ARRAY)) {
            int[] a = ((net.minecraft.nbt.IntArrayTag) raw).getAsIntArray();
            if (a.length == 3 && a[2] >= 0 && a[2] < kinds.length) d.relations.add(new FoundingRecord.Relation(a[0], a[1], kinds[a[2]]));
        }
        int sid = 0;
        for (Tag raw : tag.getList("sites", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            FoundingRecord.SiteKind kind = FoundingRecord.SiteKind.byId(t.getString("kind"));
            Slot s = new Slot(new FoundingRecord.Site(sid++, kind == null ? FoundingRecord.SiteKind.VILLAGE : kind, t.getString("name")));
            if (t.contains("pos")) {
                int[] p = t.getIntArray("pos");
                if (p.length == 3) {
                    s.pos = new BlockPos(p[0], p[1], p[2]);
                    s.dimension = t.getString("dim");
                }
            }
            d.slots.add(s);
        }
        for (Tag raw : tag.getList("books", Tag.TAG_STRING)) d.books.add(raw.getAsString());
        for (Tag raw : tag.getList("shelved", Tag.TAG_STRING)) d.shelved.add(raw.getAsString());
        CompoundTag towns = tag.getCompound("town_founders");
        for (String k : towns.getAllKeys()) {
            try {
                d.townFounders.put(UUID.fromString(k), towns.getInt(k));
            } catch (IllegalArgumentException ignored) {
                // a damaged key; drop it
            }
        }
        for (Tag raw : tag.getList("seen_towns", Tag.TAG_STRING)) {
            try {
                d.seenTowns.add(UUID.fromString(raw.getAsString()));
            } catch (IllegalArgumentException ignored) {
                // a damaged key; drop it
            }
        }
        return d;
    }

    private static <E extends Enum<E>> E enumOr(Class<E> type, String name, E fallback) {
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
