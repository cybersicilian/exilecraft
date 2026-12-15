package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.story.delve.DelveChange;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile_legends.ExileLegends;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every delve of the world (docs/emergent-dungeons.md, #2344), saved with the overworld: the plans as they were made
 * at world creation ({@link DelvePlans}), in site order, whose index is each delve's plot in the interior dimension
 * ({@link DelvePlots}); which plots are built; where each site's mouth stands on the surface; and where each player
 * inside goes back to; and where each site's doorway arch stands ({@link DelveWindows}). The plans are kept as bytes, as {@code RealmData} keeps its sites.
 */
public final class DelveData extends SavedData {
    private static final String NAME = "exile_legends_delves";

    /** The plans as saved. */
    public record Kept(List<DelvePlanned> delves) {
        public Kept {
            delves = List.copyOf(delves);
        }
    }

    /** Where a player goes back to when they leave a delve, and the site they went into. */
    public record Return(String dimension, double x, double y, double z, float yaw, int site) {
    }

    /** A historical beast kept beside its lair delve (#1694): kind, name, raids, wronged houses, fallen heroes. */
    public record LairBeast(int id, String kind, String name, int raids, List<String> wronged, int heroes) {
        public LairBeast {
            wronged = List.copyOf(wronged);
        }
    }

    private List<DelvePlanned> delves = List.of();
    private boolean planned;
    private final Map<Integer, Integer> index = new HashMap<>();
    private final Set<Integer> built = new TreeSet<>();
    private final Map<Integer, BlockPos> mouths = new HashMap<>();
    private final Map<BlockPos, Integer> mouthAt = new HashMap<>();
    private final Map<UUID, Return> returns = new HashMap<>();
    /** The lower cell of each site's doorway arch on the surface, once raised. */
    private final Map<Integer, BlockPos> doors = new HashMap<>();
    /** Historical beasts kept for lairs, keyed by BeastId.v() (#1694). */
    private final Map<Integer, LairBeast> beasts = new HashMap<>();
    /** BeastIds slain in play so they never respawn in their lair or raid again (#1694). */
    private final Set<Integer> slainBeasts = new TreeSet<>();
    /** The plan each built plot was laid from, for sites whose plan changed since (#2328). */
    private final Map<Integer, DelvePlanned> behind = new HashMap<>();
    /**
     * Sites whose delve was raised under a standing town (#2328), with the town's chunks already brought to ruin
     * ({@code DelveRuins}): a site stays here until every chunk of the town's ground has been laid.
     */
    private final Map<Integer, Set<Long>> ruins = new HashMap<>();
    /** Layouts as laid this session, by site: not saved, as the same seed lays the same one again. */
    private final Map<Integer, DelveLayout> laid = new HashMap<>();

    public static DelveData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(DelveData::new, DelveData::load, null), NAME);
    }

    /** True once the world's delves were planned (a world made without a history has none, and stays unplanned). */
    public boolean planned() {
        return planned;
    }

    /** The delves in plot order. */
    public List<DelvePlanned> delves() {
        return delves;
    }

    public Optional<DelvePlanned> delve(int site) {
        Integer i = index.get(site);
        return i == null ? Optional.empty() : Optional.of(delves.get(i));
    }

    /** A delve's plot number: its place in the plans. */
    public OptionalInt plot(int site) {
        Integer i = index.get(site);
        return i == null ? OptionalInt.empty() : OptionalInt.of(i);
    }

    /** The delve whose plot this is. */
    public Optional<DelvePlanned> atPlot(int plot) {
        return plot >= 0 && plot < delves.size() ? Optional.of(delves.get(plot)) : Optional.empty();
    }

    /** Keeps the world's plans, once. */
    void keep(List<DelvePlanned> made) {
        if (planned) return;
        delves = List.copyOf(made);
        planned = true;
        reindex();
        setDirty();
    }

    /**
     * Takes a new plan for a site from the live world turn (#2328): a site that had a delve gets the new plan in its
     * old plot, a site that had none gets the next plot, so every other delve keeps its place. Where the old plot is
     * already built, the plan it was built from is kept ({@link #behind}) until the plot is brought up to the new one
     * ({@code DelvePlots.catchUp}); a second change before then still counts from the plan as built.
     *
     * @return what changed, by {@link DelveChange#between}
     */
    public DelveChange replan(DelvePlanned next) {
        int site = next.site();
        Integer at = index.get(site);
        Optional<DelvePlanned> old = at == null ? Optional.empty() : Optional.of(delves.get(at));
        DelveChange change = DelveChange.between(old.map(DelvePlanned::delve), next.delve());
        if (change.kind() == DelveChange.Kind.NONE && old.isPresent() && old.get().equals(next)) return change;
        List<DelvePlanned> all = new ArrayList<>(delves);
        if (at == null) all.add(next);
        else all.set(at, next);
        delves = List.copyOf(all);
        planned = true;
        reindex();
        laid.remove(site);
        if (old.isPresent() && built.contains(site) && change.kind() != DelveChange.Kind.NONE) behind.putIfAbsent(site, old.get());
        setDirty();
        return change;
    }

    /** The plan a built plot was laid from, when the site's plan has changed since (#2328). */
    Optional<DelvePlanned> behind(int site) {
        return Optional.ofNullable(behind.get(site));
    }

    /** The plot now shows the site's plan. */
    void caughtUp(int site) {
        if (behind.remove(site) != null) setDirty();
    }

    /** A site's town on the surface is to be brought to ruin ({@code DelveRuins}, #2328). */
    void ruin(int site) {
        if (ruins.putIfAbsent(site, new TreeSet<>()) == null) setDirty();
    }

    /** True while a site's town still has ground to bring to ruin: its mouth waits for the ruin to set it. */
    boolean ruining(int site) {
        return ruins.containsKey(site);
    }

    /** The sites whose towns are being brought to ruin. */
    List<Integer> ruining() {
        return List.copyOf(ruins.keySet());
    }

    /** The chunks of a ruining site's town already laid (chunk keys, {@code ChunkPos.asLong}). */
    Set<Long> ruined(int site) {
        Set<Long> done = ruins.get(site);
        return done == null ? Set.of() : Set.copyOf(done);
    }

    /** A chunk of a ruining site's town was laid. */
    void ruined(int site, long chunk) {
        Set<Long> done = ruins.get(site);
        if (done != null && done.add(chunk)) setDirty();
    }

    /** The whole town is ruin now. */
    void ruinDone(int site) {
        if (ruins.remove(site) != null) setDirty();
    }

    /** Marks a world with no plans as never planned again: for GameTests that kept a made-up plan in one. */
    void unplanned() {
        if (delves.isEmpty() && planned) {
            planned = false;
            setDirty();
        }
    }

    /**
     * Takes the last plot's plan away again: for GameTests, whose made-up site must not stay in the test world's
     * plans. Only the last plot can go, so no other delve's plot moves. Never called in play.
     */
    boolean forgetLast(int site) {
        Integer at = index.get(site);
        if (at == null || at != delves.size() - 1) return false;
        List<DelvePlanned> all = new ArrayList<>(delves);
        all.remove((int) at);
        delves = List.copyOf(all);
        reindex();
        built.remove(site);
        behind.remove(site);
        ruins.remove(site);
        laid.remove(site);
        BlockPos mouth = mouths.remove(site);
        if (mouth != null) mouthAt.remove(mouth);
        doors.remove(site);
        setDirty();
        return true;
    }

    /** Keeps historical beast metadata beside the planned delves (#1694). */
    public void keepBeasts(java.util.Collection<LairBeast> found) {
        for (LairBeast b : found) beasts.put(b.id(), b);
        if (!found.isEmpty()) setDirty();
    }

    public Optional<LairBeast> beast(int beastId) {
        return Optional.ofNullable(beasts.get(beastId));
    }

    public boolean isBeastSlain(int beastId) {
        return slainBeasts.contains(beastId);
    }

    public void markBeastSlain(int beastId) {
        if (slainBeasts.add(beastId)) setDirty();
    }

    /** Takes a beast off the slain list: for a GameTest's own beasts, since the test world is kept between runs (#1022). */
    void forgetSlain(int beastId) {
        if (slainBeasts.remove(beastId)) setDirty();
    }

    boolean built(int site) {
        return built.contains(site);
    }

    void build(int site) {
        if (built.add(site)) setDirty();
    }

    public Optional<BlockPos> mouth(int site) {
        return Optional.ofNullable(mouths.get(site));
    }

    /** Nearest delve site whose mouth lies within {@code radius} blocks of {@code pos}, if any (#3240). */
    public OptionalInt nearMouth(BlockPos pos, int radius) {
        int bestSite = -1;
        double bestDist = Double.MAX_VALUE;
        for (Map.Entry<Integer, BlockPos> e : mouths.entrySet()) {
            double d = Math.sqrt(e.getValue().distSqr(pos));
            if (d <= radius && d < bestDist) {
                bestDist = d;
                bestSite = e.getKey();
            }
        }
        return bestSite >= 0 ? OptionalInt.of(bestSite) : OptionalInt.empty();
    }

    OptionalInt mouthAt(BlockPos pos) {
        Integer site = mouthAt.get(pos);
        return site == null ? OptionalInt.empty() : OptionalInt.of(site);
    }

    void mouth(int site, BlockPos pos) {
        BlockPos at = pos.immutable();
        BlockPos was = mouths.put(site, at);
        if (was != null) mouthAt.remove(was);
        mouthAt.put(at, site);
        setDirty();
    }

    Optional<BlockPos> door(int site) {
        return Optional.ofNullable(doors.get(site));
    }

    void door(int site, BlockPos pos) {
        doors.put(site, pos.immutable());
        setDirty();
    }

    Optional<Return> returnOf(UUID player) {
        return Optional.ofNullable(returns.get(player));
    }

    void went(UUID player, Return r) {
        returns.put(player, r);
        setDirty();
    }

    Optional<Return> back(UUID player) {
        Return r = returns.remove(player);
        if (r != null) setDirty();
        return Optional.ofNullable(r);
    }

    /** A site's layout, laid once a session by {@code lay}. */
    DelveLayout layout(int site, IntFunction<DelveLayout> lay) {
        return laid.computeIfAbsent(site, lay::apply);
    }

    private void reindex() {
        index.clear();
        for (int i = 0; i < delves.size(); i++) index.put(delves.get(i).site(), i);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("planned", planned);
        if (planned) tag.putByteArray("delves", Json.write(Tree.encode(new Kept(delves))).getBytes(StandardCharsets.UTF_8));
        if (!behind.isEmpty()) {
            tag.putByteArray("behind", Json.write(Tree.encode(new Kept(List.copyOf(behind.values())))).getBytes(StandardCharsets.UTF_8));
        }
        tag.putIntArray("built", built.stream().mapToInt(Integer::intValue).toArray());
        ListTag ruinList = new ListTag();
        ruins.forEach((site, done) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("site", site);
            t.putLongArray("done", done.stream().mapToLong(Long::longValue).toArray());
            ruinList.add(t);
        });
        tag.put("ruins", ruinList);
        ListTag mouthList = new ListTag();
        mouths.forEach((site, p) -> mouthList.add(new IntArrayTag(new int[] {site, p.getX(), p.getY(), p.getZ()})));
        tag.put("mouths", mouthList);
        ListTag doorList = new ListTag();
        doors.forEach((site, p) -> doorList.add(new IntArrayTag(new int[] {site, p.getX(), p.getY(), p.getZ()})));
        tag.put("doors", doorList);
        ListTag back = new ListTag();
        returns.forEach((id, r) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putString("dim", r.dimension());
            t.putDouble("x", r.x());
            t.putDouble("y", r.y());
            t.putDouble("z", r.z());
            t.putFloat("yaw", r.yaw());
            t.putInt("site", r.site());
            back.add(t);
        });
        tag.put("returns", back);
        ListTag beastList = new ListTag();
        beasts.values().forEach(b -> {
            CompoundTag t = new CompoundTag();
            t.putInt("id", b.id());
            t.putString("kind", b.kind());
            t.putString("name", b.name());
            t.putInt("raids", b.raids());
            t.putString("wronged", String.join("|", b.wronged()));
            t.putInt("heroes", b.heroes());
            beastList.add(t);
        });
        tag.put("lair_beasts", beastList);
        tag.putIntArray("slain_beasts", slainBeasts.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }

    private static DelveData load(CompoundTag tag, HolderLookup.Provider registries) {
        DelveData d = new DelveData();
        d.planned = tag.getBoolean("planned");
        if (tag.contains("delves", Tag.TAG_BYTE_ARRAY)) {
            try {
                Kept k = (Kept) Tree.decode(Json.parse(new String(tag.getByteArray("delves"), StandardCharsets.UTF_8)), Kept.class);
                d.delves = new ArrayList<>(k.delves());
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Can't read the world's delves", ex);
            }
        }
        if (tag.contains("behind", Tag.TAG_BYTE_ARRAY)) {
            try {
                Kept k = (Kept) Tree.decode(Json.parse(new String(tag.getByteArray("behind"), StandardCharsets.UTF_8)), Kept.class);
                for (DelvePlanned p : k.delves()) d.behind.put(p.site(), p);
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Can't read the delves' plans as built", ex);
            }
        }
        d.reindex();
        for (int site : tag.getIntArray("built")) d.built.add(site);
        tag.getList("ruins", Tag.TAG_COMPOUND).forEach(t -> {
            CompoundTag c = (CompoundTag) t;
            Set<Long> done = new TreeSet<>();
            for (long chunk : c.getLongArray("done")) done.add(chunk);
            d.ruins.put(c.getInt("site"), done);
        });
        ListTag mouthList = tag.getList("mouths", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < mouthList.size(); i++) {
            int[] m = mouthList.getIntArray(i);
            if (m.length == 4) {
                BlockPos p = new BlockPos(m[1], m[2], m[3]);
                d.mouths.put(m[0], p);
                d.mouthAt.put(p, m[0]);
            }
        }
        ListTag doorList = tag.getList("doors", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < doorList.size(); i++) {
            int[] m = doorList.getIntArray(i);
            if (m.length == 4) d.doors.put(m[0], new BlockPos(m[1], m[2], m[3]));
        }
        tag.getList("returns", Tag.TAG_COMPOUND).forEach(t -> {
            CompoundTag c = (CompoundTag) t;
            d.returns.put(c.getUUID("id"), new Return(c.getString("dim"), c.getDouble("x"), c.getDouble("y"),
                    c.getDouble("z"), c.getFloat("yaw"), c.getInt("site")));
        });
        tag.getList("lair_beasts", Tag.TAG_COMPOUND).forEach(t -> {
            CompoundTag c = (CompoundTag) t;
            String rawWronged = c.getString("wronged");
            List<String> wronged = rawWronged.isEmpty() ? List.of() : List.of(rawWronged.split("\\|"));
            d.beasts.put(c.getInt("id"), new LairBeast(
                    c.getInt("id"), c.getString("kind"), c.getString("name"),
                    c.getInt("raids"), wronged, c.getInt("heroes")));
        });
        for (int id : tag.getIntArray("slain_beasts")) d.slainBeasts.add(id);
        return d;
    }
}
