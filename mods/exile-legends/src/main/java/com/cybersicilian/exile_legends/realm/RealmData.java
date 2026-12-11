package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.artifact.ArtifactCard;
import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile_legends.ExileLegends;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What the overworld's save keeps of its history: whether it is owed one, the lands it ran on, and the sites it left, so
 * the ground can be built to it before the simulation is heard from (#1677), and the hamlets the world turn founded
 * that are not yet raised. The records themselves stay in the
 * simulation. While the history is still owed, the lands already read are kept too ({@link #surveyed}), so a start that
 * could not finish it (the simulation out of reach or refusing) does not read the whole map again. Kept as bytes: an
 * NBT string holds 64 KB.
 */
public final class RealmData extends SavedData {
    private static final String NAME = "exile_legends_realm";

    /**
     * The history as it stood when the world was made, and each site's account as it was told then (#1634): what its
     * books and stones say. A world made before accounts reads with none, and its books are told without the ledger.
     */
    public record Made(LandSurvey survey, List<Site> sites, @Tree.Sparse List<SiteAccount> accounts) {
        public Made {
            sites = List.copyOf(sites);
            accounts = List.copyOf(accounts);
        }
    }

    /** A hamlet the world turn founded, to be raised when its ground is loaded (#1423). */
    public record Hamlet(int site, int x, int z) {
    }

    private boolean owed;
    private Optional<Made> made = Optional.empty();
    /** The lands read for a history still owed, and the survey's version they were read by. */
    private Optional<LandSurvey> surveyed = Optional.empty();
    private int surveyedBy;
    private final List<Hamlet> hamlets = new ArrayList<>();
    /** The heirlooms' titles as the Chronicle has told them (Annals#titles), for the teller of the next season. */
    private final Map<Integer, String> titles = new HashMap<>();
    /** The heirlooms' cards (Annals#cards, #1425): trait, history and art, for what a found heirloom carries. */
    private final Map<Integer, ArtifactCard> cards = new HashMap<>();

    static RealmData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(RealmData::new, RealmData::load, null), NAME);
    }

    boolean owed() {
        return owed;
    }

    Optional<Made> made() {
        return made;
    }

    void owe() {
        owed = true;
        setDirty();
    }

    void make(Made m) {
        owed = false;
        made = Optional.of(m);
        surveyed = Optional.empty();
        setDirty();
    }

    /** The lands read earlier for the history still owed, if a survey of this version read them. */
    Optional<LandSurvey> surveyed(int version) {
        return surveyedBy == version ? surveyed : Optional.empty();
    }

    void surveyed(LandSurvey survey, int version) {
        surveyed = Optional.of(survey);
        surveyedBy = version;
        setDirty();
    }

    Map<Integer, String> titles() {
        return Map.copyOf(titles);
    }

    void titles(Map<Integer, String> told) {
        if (titles.equals(told)) return;
        titles.clear();
        titles.putAll(told);
        setDirty();
    }

    /** Learns the teller's cards; one told again replaces the one kept. */
    void cards(Map<Integer, ArtifactCard> told) {
        boolean changed = false;
        for (Map.Entry<Integer, ArtifactCard> e : told.entrySet())
            changed |= !e.getValue().equals(cards.put(e.getKey(), e.getValue()));
        if (changed) setDirty();
    }

    List<Hamlet> hamlets() {
        return List.copyOf(hamlets);
    }

    void plan(Hamlet h) {
        if (hamlets.stream().noneMatch(x -> x.site() == h.site())) hamlets.add(h);
        setDirty();
    }

    void raised(Hamlet h) {
        hamlets.remove(h);
        setDirty();
    }

    /** The sites the history left; empty in a world made without one. */
    public static List<Site> sites(MinecraftServer server) {
        return get(server).made.map(Made::sites).orElse(List.of());
    }

    public static Optional<LandSurvey.Spot> spot(MinecraftServer server, Site site) {
        return get(server).made.map(m -> m.survey().at(site));
    }

    /** An heirloom's title as the Chronicle told it ({@code Annals#titles}), by its artifact id; empty if untold. */
    public static Optional<String> heirloomTitle(MinecraftServer server, int artifact) {
        return Optional.ofNullable(get(server).titles.get(artifact)).filter(t -> !t.isBlank());
    }

    /** An heirloom's card (its title as told, trait, history and art), by its artifact id; empty if untold. */
    public static Optional<ArtifactCard> heirloomCard(MinecraftServer server, int artifact) {
        RealmData d = get(server);
        return Optional.ofNullable(d.cards.get(artifact)).map(c -> c.titled(d.titles.get(artifact)));
    }

    /** A ledger site's account (its name, dead, fall and Chronicle lines), by site id; empty when untold (#3278). */
    public static Optional<SiteAccount> siteAccount(MinecraftServer server, int site) {
        return get(server).made.flatMap(m -> m.accounts().stream().filter(a -> a.site() == site).findFirst());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("owed", owed);
        made.ifPresent(m -> tag.putByteArray("made", Json.write(Tree.encode(m)).getBytes(StandardCharsets.UTF_8)));
        surveyed.ifPresent(s -> {
            tag.putByteArray("surveyed", Json.write(Tree.encode(s)).getBytes(StandardCharsets.UTF_8));
            tag.putInt("surveyed_by", surveyedBy);
        });
        ListTag planned = new ListTag();
        hamlets.forEach(h -> planned.add(new IntArrayTag(new int[] {h.site(), h.x(), h.z()})));
        tag.put("hamlets", planned);
        CompoundTag named = new CompoundTag();
        titles.forEach((id, title) -> named.putString(Integer.toString(id), title));
        tag.put("titles", named);
        CompoundTag carded = new CompoundTag();
        cards.forEach((id, c) -> {
            CompoundTag t = new CompoundTag();
            t.putString("title", c.title());
            t.putString("trait", c.trait());
            t.put("history", tagOf(c.history()));
            t.put("art", tagOf(c.art()));
            carded.put(Integer.toString(id), t);
        });
        tag.put("cards", carded);
        return tag;
    }

    private static RealmData load(CompoundTag tag, HolderLookup.Provider registries) {
        RealmData d = new RealmData();
        d.owed = tag.getBoolean("owed");
        CompoundTag named = tag.getCompound("titles");
        for (String id : named.getAllKeys()) d.titles.put(Integer.parseInt(id), named.getString(id));
        CompoundTag carded = tag.getCompound("cards");
        for (String id : carded.getAllKeys()) {
            CompoundTag t = carded.getCompound(id);
            d.cards.put(Integer.parseInt(id), new ArtifactCard(t.getString("title"), t.getString("trait"),
                    linesOf(t.getList("history", Tag.TAG_STRING)), linesOf(t.getList("art", Tag.TAG_STRING))));
        }
        ListTag planned = tag.getList("hamlets", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < planned.size(); i++) {
            int[] h = planned.getIntArray(i);
            if (h.length == 3) d.hamlets.add(new Hamlet(h[0], h[1], h[2]));
        }
        if (tag.contains("made", Tag.TAG_BYTE_ARRAY)) {
            try {
                d.made = Optional.of((Made) Tree.decode(Json.parse(new String(tag.getByteArray("made"), StandardCharsets.UTF_8)), Made.class));
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Can't read the history's sites", ex);
            }
        }
        if (tag.contains("surveyed", Tag.TAG_BYTE_ARRAY)) {
            try {
                d.surveyed = Optional.of((LandSurvey) Tree.decode(Json.parse(new String(tag.getByteArray("surveyed"), StandardCharsets.UTF_8)), LandSurvey.class));
                d.surveyedBy = tag.getInt("surveyed_by");
            } catch (RuntimeException ex) {
                ExileLegends.LOG.warn("Can't read the lands read for the history; they are read again", ex);
            }
        }
        return d;
    }

    private static ListTag tagOf(List<String> lines) {
        ListTag out = new ListTag();
        lines.forEach(l -> out.add(StringTag.valueOf(l)));
        return out;
    }

    private static List<String> linesOf(ListTag tag) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < tag.size(); i++) out.add(tag.getString(i));
        return out;
    }
}
