package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.ai.WrittenQuestlines;
import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.story.Bond;
import com.cybersicilian.exile.rules.story.Circle;
import com.cybersicilian.exile.rules.story.Diary;
import com.cybersicilian.exile.rules.story.Happening;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Renown;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile.rules.story.SeasonPass;
import com.cybersicilian.exile.rules.story.Variety;
import com.cybersicilian.exile_legends.ExileLegends;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The story ledger (docs/exile-ai.md § What a questline is, #1660), saved with the world: the questlines open now as
 * the director planned them, how far each has been played and by whom ({@link StoryRun}), what the last season left
 * the next ({@link SeasonPass.Memory}), and each character's own sheet, keyed by {@code Characters.id} so a character
 * switched at a Wake Hall pod carries its own: its ties and renown (#1716), what it has been told (#1732), its diary of
 * events (#1698), its titles and its standing with the houses. Kept as bytes of the rules' own tree, as
 * {@code RealmData} keeps its sites: an NBT string holds 64 KB.
 */
public final class StoryData extends SavedData {
    private static final String NAME = "exile_legends_story";
    /** Deeds a sheet remembers, newest last: what events and songs can still cite. */
    private static final int DONE = 48;
    /** Scenes a sheet remembers having met, so none is met twice. */
    private static final int SCENES = 64;

    /**
     * One character's part of the story.
     *
     * @param ties     their ties with figures of the ledger
     * @param renown   the tally of their deeds and the name it earned them
     * @param told     the questlines told to them, oldest first (the character half of {@link Variety.Memory})
     * @param diary    what the storyteller has brought them
     * @param done     their deeds, with the season of each
     * @param titles   the titles their endings gave them
     * @param standing their standing with each house, by its id
     * @param openings the openings they have heard since the bag was last shuffled (#1732, V8)
     * @param scenes   the road scenes they have met
     * @param picked   the events answered by a reply whose road is not yet done
     */
    public record Sheet(List<Bond> ties, Renown renown, List<Variety.Told> told, Diary diary, List<Circle.Done> done,
                        List<Reward.Title> titles, Map<Integer, Integer> standing, List<String> openings,
                        List<String> scenes, List<Picked> picked) {
        public Sheet {
            ties = List.copyOf(ties);
            told = List.copyOf(told);
            done = List.copyOf(done.subList(Math.max(0, done.size() - DONE), done.size()));
            titles = List.copyOf(titles);
            standing = Map.copyOf(standing);
            openings = List.copyOf(openings);
            scenes = List.copyOf(scenes.subList(Math.max(0, scenes.size() - SCENES), scenes.size()));
            picked = List.copyOf(picked);
        }

        static Sheet fresh(UUID character) {
            return new Sheet(List.of(), Renown.none(character), List.of(), Diary.fresh(), List.of(), List.of(), Map.of(),
                    List.of(), List.of(), List.of());
        }

        public Sheet ties(List<Bond> now) {
            return new Sheet(now, renown, told, diary, done, titles, standing, openings, scenes, picked);
        }

        public Sheet renown(Renown now) {
            return new Sheet(ties, now, told, diary, done, titles, standing, openings, scenes, picked);
        }

        public Sheet told(List<Variety.Told> now) {
            return new Sheet(ties, renown, now, diary, done, titles, standing, openings, scenes, picked);
        }

        public Sheet diary(Diary now) {
            return new Sheet(ties, renown, told, now, done, titles, standing, openings, scenes, picked);
        }

        public Sheet did(List<Circle.Done> more) {
            List<Circle.Done> all = new ArrayList<>(done);
            all.addAll(more);
            return new Sheet(ties, renown, told, diary, all, titles, standing, openings, scenes, picked);
        }

        public Sheet titled(Reward.Title t) {
            if (titles.contains(t)) return this;
            List<Reward.Title> all = new ArrayList<>(titles);
            all.add(t);
            return new Sheet(ties, renown, told, diary, done, all, standing, openings, scenes, picked);
        }

        public Sheet stood(int house, int by) {
            Map<Integer, Integer> all = new TreeMap<>(standing);
            all.merge(house, by, Integer::sum);
            return new Sheet(ties, renown, told, diary, done, titles, all, openings, scenes, picked);
        }

        public Sheet openings(List<String> now) {
            return new Sheet(ties, renown, told, diary, done, titles, standing, now, scenes, picked);
        }

        public Sheet met(String scene) {
            List<String> all = new ArrayList<>(scenes);
            all.add(scene);
            return new Sheet(ties, renown, told, diary, done, titles, standing, openings, all, picked);
        }

        /** A reply with a road was picked: the event waits on the sheet until the road is done or lapses. */
        public Sheet picking(Picked p) {
            List<Picked> all = new ArrayList<>(picked);
            all.removeIf(x -> x.event().id().equals(p.event().id()));
            all.add(p);
            return new Sheet(ties, renown, told, diary, done, titles, standing, openings, scenes, all);
        }

        public Sheet unpicked(String event) {
            List<Picked> all = new ArrayList<>(picked);
            if (!all.removeIf(x -> x.event().id().equals(event))) return this;
            return new Sheet(ties, renown, told, diary, done, titles, standing, openings, scenes, all);
        }

        public int standing(int house) { return standing.getOrDefault(house, 0); }
    }

    /** An event whose picked reply has a road still to be done (#1698): the event, the reply's key, the season picked. */
    public record Picked(Happening event, String reply, int turn) {
    }

    /**
     * Everything kept, as one tree.
     *
     * @param opened the season each open questline was opened in, by its id
     * @param world  the questlines told in the world, oldest first (the world half of {@link Variety.Memory})
     * @param deeds  deeds sent to the simulation so far, so each has its own id
     * @param turn   the last season the director's pass ran on
     * @param ended  the questlines an ending landed in: the director does not open one again
     * @param slain  the ledger's people killed in play, until a season's records show them dead
     * @param written the open questlines' hooks as the writer wrote them (#3466)
     */
    public record Kept(List<Questline> open, SeasonPass.Memory memory, List<StoryRun> runs, Map<UUID, Sheet> sheets,
                       Map<String, Integer> opened, List<Variety.Told> world, long deeds, int turn, List<String> ended,
                       List<Integer> slain, @Tree.Sparse List<WrittenQuestlines.Text> written) {
    }

    private final Map<String, Questline> open = new LinkedHashMap<>();
    // Load-time snapshot only. Newly opened and actively played hooks retain the immediate path.
    private final Map<String, Questline> restored = new TreeMap<>();
    final Map<String, StoryWriting.Ask> pendingHooks = new TreeMap<>();

    boolean catchUp(Questline q) {
        return q.equals(restored.get(q.id())) && run(q.id()).isEmpty();
    }
    private final Map<String, StoryRun> runs = new LinkedHashMap<>();
    private final Map<UUID, Sheet> sheets = new TreeMap<>();
    private final Map<String, Integer> opened = new TreeMap<>();
    private final List<Variety.Told> world = new ArrayList<>();
    private SeasonPass.Memory memory = SeasonPass.Memory.none();
    private final Set<String> ended = new TreeSet<>();
    private final Set<Integer> slain = new TreeSet<>();
    private final Map<String, WrittenQuestlines.Text> written = new TreeMap<>();
    private long deeds;
    private int turn = -1;

    public static StoryData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(StoryData::new, StoryData::load, null), NAME);
    }

    // ---- The questlines ----------------------------------------------------------------------------------------

    /** The questlines open now, in the order the director opened them. */
    public List<Questline> open() { return List.copyOf(open.values()); }

    public Optional<Questline> questline(String id) { return Optional.ofNullable(open.get(id)); }

    /** The season a questline was opened in; the last pass's for one kept from before seasons were. */
    public int opened(String id) { return opened.getOrDefault(id, turn); }

    public SeasonPass.Memory memory() { return memory; }

    public int turn() { return turn; }

    /** After a season's pass: what is open now, in order, and what it leaves the next. */
    public void passed(List<Questline> now, SeasonPass.Memory left, int season) {
        Map<String, StoryRun> kept = new LinkedHashMap<>();
        Map<String, Questline> was = new LinkedHashMap<>(open);
        open.clear();
        for (Questline q : now) {
            open.put(q.id(), q);
            opened.putIfAbsent(q.id(), season);
            StoryRun r = runs.get(q.id());
            if (r != null) kept.put(q.id(), was.containsKey(q.id()) ? r.fit(was.get(q.id()), q) : r);
        }
        restored.entrySet().removeIf(e -> !e.getValue().equals(open.get(e.getKey())));
        pendingHooks.keySet().retainAll(open.keySet());
        opened.keySet().retainAll(open.keySet());
        written.keySet().retainAll(open.keySet());
        runs.clear();
        runs.putAll(kept);
        memory = left;
        turn = season;
        setDirty();
    }

    /** A questline over (an ending landed, or the world closed it): it and its run leave the ledger. */
    public void close(String id) {
        open.remove(id);
        runs.remove(id);
        restored.remove(id);
        pendingHooks.remove(id);
        opened.remove(id);
        written.remove(id);
        setDirty();
    }

    /** An ending landed and the questline is over: it leaves the ledger and is not opened again. */
    public void end(String id) {
        ended.add(id);
        close(id);
    }

    public boolean ended(String id) { return ended.contains(id); }

    /** The questlines over, as a set of its own (the season's pass reads it off the server's tick). */
    public Set<String> endedIds() { return Set.copyOf(ended); }

    /** One of the ledger's people was killed in play. */
    public void slain(int person) {
        if (slain.add(person)) setDirty();
    }

    public boolean isSlain(int person) { return slain.contains(person); }

    /** The people killed in play whom the records now show dead need remembering no longer. */
    public void buried(java.util.function.IntPredicate dead) {
        if (slain.removeIf(dead::test)) setDirty();
    }

    /** Puts one questline in the ledger outside a season's pass (an event's reply opens it; a test). */
    public void open(Questline q, int season) {
        open.put(q.id(), q);
        opened.putIfAbsent(q.id(), season);
        setDirty();
    }

    // ---- The written hooks (#3466) -------------------------------------------------------------------------------

    /** What the writer wrote for a questline's hook, whatever template it was written from. */
    public Optional<WrittenQuestlines.Text> written(String questline) {
        return Optional.ofNullable(written.get(questline));
    }

    /** A hook the writer wrote and the check passed: kept with its questline while that is open. */
    public void written(WrittenQuestlines.Text text) {
        if (!open.containsKey(text.questline()) || text.equals(written.get(text.questline()))) return;
        written.put(text.questline(), text);
        setDirty();
    }

    // ---- The runs ----------------------------------------------------------------------------------------------

    public Optional<StoryRun> run(String questline) { return Optional.ofNullable(runs.get(questline)); }

    public List<StoryRun> runs() { return List.copyOf(runs.values()); }

    /** The runs a character shares. */
    public List<StoryRun> runsOf(UUID character) {
        return runs.values().stream().filter(r -> r.shares(character)).toList();
    }

    public void run(StoryRun r) {
        if (!open.containsKey(r.questline()) || r.equals(runs.get(r.questline()))) return;
        runs.put(r.questline(), r);
        setDirty();
    }

    // ---- The sheets --------------------------------------------------------------------------------------------

    public Sheet sheet(UUID character) {
        Sheet s = sheets.get(character);
        return s != null ? s : Sheet.fresh(character);
    }

    public void sheet(UUID character, UnaryOperator<Sheet> change) {
        Sheet was = sheet(character), now = change.apply(was);
        if (now.equals(was) && sheets.containsKey(character)) return;
        sheets.put(character, now);
        setDirty();
    }

    /** Every character with a sheet. */
    public List<UUID> characters() { return List.copyOf(sheets.keySet()); }

    /** What a character and the world have been told (#1732). */
    public Variety.Memory memory(UUID character) {
        return new Variety.Memory(sheet(character).told(), world);
    }

    /** A questline is told to these characters, and so in the world: each remembers it. */
    public void told(List<UUID> characters, Variety.Told told) {
        for (UUID c : characters) {
            sheet(c, s -> {
                if (s.told().stream().anyMatch(t -> t.questline().equals(told.questline()))) return s;
                List<Variety.Told> all = new ArrayList<>(s.told());
                all.add(told);
                return s.told(all.subList(Math.max(0, all.size() - Variety.Memory.CHARACTER), all.size()));
            });
        }
        if (world.stream().noneMatch(t -> t.questline().equals(told.questline()))) {
            world.add(told);
            while (world.size() > Variety.Memory.WORLD) world.remove(0);
            setDirty();
        }
    }

    /** The next id for a deed sent to the simulation: the same deed never counts twice there. */
    public long nextDeed() {
        setDirty();
        return ++deeds;
    }

    // ---- The save ----------------------------------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        Kept kept = new Kept(List.copyOf(open.values()), memory, List.copyOf(runs.values()), new TreeMap<>(sheets),
                new TreeMap<>(opened), List.copyOf(world), deeds, turn, List.copyOf(ended),
                List.copyOf(slain), List.copyOf(written.values()));
        tag.putByteArray("kept", Json.write(Tree.encode(kept)).getBytes(StandardCharsets.UTF_8));
        return tag;
    }

    private static StoryData load(CompoundTag tag, HolderLookup.Provider registries) {
        StoryData d = new StoryData();
        if (!tag.contains("kept", Tag.TAG_BYTE_ARRAY)) return d;
        try {
            Kept k = (Kept) Tree.decode(Json.parse(new String(tag.getByteArray("kept"), StandardCharsets.UTF_8)), Kept.class);
            k.open().forEach(q -> d.open.put(q.id(), q));
            d.restored.putAll(d.open);
            k.runs().forEach(r -> { if (d.open.containsKey(r.questline())) d.runs.put(r.questline(), r); });
            d.sheets.putAll(k.sheets());
            d.opened.putAll(k.opened());
            d.world.addAll(k.world());
            d.memory = k.memory();
            d.deeds = k.deeds();
            d.turn = k.turn();
            d.ended.addAll(k.ended());
            d.slain.addAll(k.slain());
            k.written().forEach(t -> { if (d.open.containsKey(t.questline())) d.written.put(t.questline(), t); });
        } catch (RuntimeException ex) {
            ExileLegends.LOG.error("Can't read the story ledger; it starts anew", ex);
        }
        return d;
    }
}
