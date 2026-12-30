package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile.rules.growth.VillageGrowth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What each town in a dimension has built from blueprints and is building now (#2508): its layout, its sites (a
 * blueprint, variant, stage, where it stands and which way it turns), the works under way (a site's next stage, how far
 * its steps have gone, and the spots planned in the {@code PlanBook} not yet raised), and the growth rules' memory.
 * Saved with the dimension. Economy is not here: what a town wants and pays lives in Commons and its database.
 */
public final class TownBuilds extends SavedData {
    private static final String NAME = "exile_command_town_builds";

    /** A building a town raised from a blueprint. */
    public static final class Site {
        public final String id;
        public final ResourceLocation blueprint;
        public final String variant;
        public final BlockPos origin;
        public final Rotation rotation;
        public int stage;
        public boolean complete;
        /** Its fittings' crates were in chunks not loaded when chalked; the town's work passes chalk them again (#2796). */
        public boolean unchalked;
        public final Set<String> tags = new HashSet<>();

        Site(String id, ResourceLocation blueprint, String variant, BlockPos origin, Rotation rotation, int stage, boolean complete) {
            this.id = id;
            this.blueprint = blueprint;
            this.variant = variant;
            this.origin = origin;
            this.rotation = rotation;
            this.stage = stage;
            this.complete = complete;
        }

        public VillageGrowth.Building growth() {
            return new VillageGrowth.Building(id, blueprint.toString(), variant, stage, complete, Set.copyOf(tags));
        }
    }

    /** A stage going up at a site: the step it has reached, and the spots handed to menders and not yet raised. */
    public static final class Work {
        public final String site;
        public final int stage;
        public int cursor;
        BuildQueue.Policy policy = BuildQueue.Policy.DEFAULT;

        boolean change(int stage, long seen, BuildQueue.Change change) {
            if (this.stage != stage) return false;
            var next = policy.change(seen, change);
            if (next.isEmpty()) return false;
            policy = next.get();
            return true;
        }
        public final Set<Long> outstanding = new HashSet<>();
        // Position and plan tick disambiguate a wait for somebody else's piece from a job issued here.
        final Map<Long, Long> issued = new HashMap<>();
        /** Steps that could not be planned (the spot taken by something the builder may not move). */
        public int skipped;
        /**
         * Whether its site's ground is ready: cleared, and for a new site levelled ({@code BuildWork.groundwork}, #2519).
         * For a cavern room ({@link CavernRooms#afford}, #2791): whether the stores could dress it, so its digging began.
         */
        public boolean grounded;
        /** Steps Annal laid for it while its town was out of sight and the world has not had yet ({@link AnnalGrowth}, #3353). */
        public int due;
        /** The scaffold poles standing round the work ({@link Scaffolds}), by position, struck when it stands. */
        public final List<Long> scaffold = new ArrayList<>();

        Work(String site, int stage) {
            this.site = site;
            this.stage = stage;
        }
    }

    /** One town's builds. */
    public static final class Town {
        @Nullable public ResourceLocation layout;
        /** The largest settlement founded into it at generation (#2699); null for a town that was never one. */
        @Nullable public Settlements.Size size;
        /** A cavern town's mouth, where its paths end, and its site's score ({@link SiteScore.Score#marks}); #2661. */
        @Nullable public BlockPos mouth;
        public int cavernSite;
        /** A sky town's dock, where its paths end and airships berth (#3589, {@link SkyIslePiece#gate}); null without. */
        @Nullable public BlockPos dock;
        /** A cavern town's lamps (their light blocks) and how many surface blocks one here stands under; #2662, {@link LampDay}. */
        public final List<BlockPos> lamps = new ArrayList<>();
        public int sunScale = 1;
        /** A hub's lift to the seam (#2757, {@link HubLift}): the spot outside its gate at the hall, and its drop; null without. */
        @Nullable public BlockPos lift;
        public int liftDrop;
        /**
         * A cavern town's kit as cut (#2759, #2784; {@link CavernRooms}): its wall rooms, farms and bridges, the walls new
         * rooms are dug from (null for a town without a kit), and the room its builders are cutting or reopening, by index.
         */
        final List<CavernKitPiece.Cut> kit = new ArrayList<>();
        @Nullable CavernRooms.Walls walls;
        @Nullable Work cutting;
        int cuttingAt = -1;
        public final VillageGrowth.State growth = new VillageGrowth.State();
        /**
         * Growth while nobody is near ({@link AwayGrowth}, Ian 2026-12-11): the game time the hall was last loaded,
         * the builder steps the town has worked since and not yet set in the world, what its stores held when last
         * seen (its tally, by item, drawn down by the away work), and the new building it chose while away, sited when
         * its ground loads.
         */
        public long seen = -1;
        public int owed;
        public final Map<ResourceLocation, Long> tally = new HashMap<>();
        final ConstructionSupply supply = new ConstructionSupply();
        @Nullable public VillageGrowth.Pending awayPick;
        /** With Annal deciding ({@link AnnalGrowth}): the steps it laid for {@link #awayPick}, given to its work when sited. */
        public int awayDue;
        /**
         * The town's own fittings ({@link TownFixtures}): its stockpile yard's first corner post and its notice board,
         * set once; null until laid. The yard's side is {@link TownFixtures#YARD_SIDE}.
         */
        @Nullable public BlockPos yard, board;
        /** Null in older saves until the first loaded census survey finds or sets a board. */
        @Nullable public BlockPos census;
        /** In-memory backoff when the hall has no free floor. */
        long retryCensus;
        /** Each successful post keeps its place even if a player later takes it down. */
        final List<BlockPos> hallSigns = new ArrayList<>();
        long retryHallSigns;
        /** More yards roped as its stores filled ({@link TownFixtures#MORE_YARDS} at most; #3340), first corners. */
        public final List<BlockPos> yards = new ArrayList<>();
        /** What the town is known for, from its ground ({@link Specialty}); null until read. */
        @Nullable public String specialty;
        public final Map<String, Site> sites = new LinkedHashMap<>();
        public final Map<String, Work> works = new LinkedHashMap<>();
        int nextId;

        /** Stable within each priority band, so two equal projects retain the order in which they were laid out. */
        List<Work> queue() {
            var result = new ArrayList<>(works.values());
            result.sort(java.util.Comparator.comparing(w -> w.policy.mode()));
            return result;
        }

        /** A draft holds its footprint. It contributes no workplace, claim on stores or active building slot. */
        boolean draft(Site site) {
            Work w = works.get(site.id);
            return w != null && w.policy.mode() == BuildQueue.Mode.DRAFT;
        }

        int activeWorks() {
            return (int) works.values().stream().filter(w -> !w.policy.paused()).count();
        }

        /** Never remove an order that has actually started. Keep nextId monotonic across cancellations and reloads. */
        boolean eraseDraft(Work w, int stage, long revision) {
            Site s = sites.get(w.site);
            if (s == null || s.complete || s.stage != 0 || stage != 0 || w.stage != 0 || !w.policy.erasable(revision)
                    || w.cursor != 0 || w.grounded || w.skipped != 0 || w.due != 0 || !w.scaffold.isEmpty()
                    || !w.issued.isEmpty() || !w.outstanding.isEmpty() || works.get(w.site) != w) return false;
            works.remove(w.site);
            sites.remove(w.site);
            return true;
        }

        public List<VillageGrowth.Building> buildings() {
            List<VillageGrowth.Building> out = new ArrayList<>();
            for (Site s : sites.values()) if (!draft(s)) out.add(s.growth());
            return out;
        }

        Site add(ResourceLocation blueprint, String variant, BlockPos origin, Rotation rotation) {
            Site s = new Site("s" + nextId++, blueprint, variant, origin, rotation, 0, false);
            sites.put(s.id, s);
            return s;
        }
    }

    private final Map<UUID, Town> towns = new HashMap<>();
    /** The settlement starts already founded as towns (their start chunks, {@code SettlementFounding}). */
    private final Set<Long> founded = new HashSet<>();
    /** The Annal book of this dimension's towns at the last round taken in ({@link AnnalGrowth}); 0 before the first. */
    public long annalCheckpoint;

    public static TownBuilds get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(TownBuilds::new, TownBuilds::load, null), NAME);
    }

    public Town town(UUID id) {
        return towns.computeIfAbsent(id, k -> new Town());
    }

    public Optional<Town> existing(UUID id) {
        return Optional.ofNullable(towns.get(id));
    }

    /** Starts a new building: a site at stage 0 and its first work. */
    public Site start(Town t, ResourceLocation blueprint, String variant, BlockPos origin, Rotation rotation) {
        Site s = t.add(blueprint, variant, origin, rotation);
        t.works.put(s.id, new Work(s.id, 0));
        setDirty();
        return s;
    }

    /**
     * A building that stands already (a settlement's first buildings, laid at generation): a finished site at stage 0,
     * tagged as {@code BuildWork.finish} tags a stage it raised.
     */
    public Site standing(Town t, Blueprint bp, Blueprint.Variant v, BlockPos origin, Rotation rotation) {
        Site s = t.add(bp.id(), v.name(), origin, rotation);
        s.complete = true;
        s.tags.addAll(bp.tags());
        s.tags.addAll(v.tags());
        v.stage(0).ifPresent(st -> {
            s.tags.addAll(st.tags());
            s.tags.removeAll(st.clearTags());
        });
        setDirty();
        return s;
    }

    /** Marks a settlement start founded; false when it was already. */
    public boolean found(long start) {
        boolean fresh = founded.add(start);
        if (fresh) setDirty();
        return fresh;
    }

    /** A refused sea founding can be tried again when its start chunk next loads. */
    public void retryFounding(long start) {
        if (founded.remove(start)) setDirty();
    }

    /** Starts the next stage of a finished site. */
    public void upgrade(Town t, Site s) {
        s.complete = false;
        t.works.put(s.id, new Work(s.id, s.stage + 1));
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        towns.forEach((id, t) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            if (t.layout != null) c.putString("layout", t.layout.toString());
            if (t.size != null) c.putString("size", t.size.getSerializedName());
            if (t.mouth != null) c.putLong("mouth", t.mouth.asLong());
            if (t.dock != null) c.putLong("dock", t.dock.asLong());
            if (t.cavernSite != 0) c.putInt("cavern_site", t.cavernSite);
            if (t.lift != null) {
                c.putLong("lift", t.lift.asLong());
                c.putInt("lift_drop", t.liftDrop);
            }
            if (!t.lamps.isEmpty()) {
                c.put("lamps", new LongArrayTag(t.lamps.stream().mapToLong(BlockPos::asLong).toArray()));
                c.putInt("sun_scale", t.sunScale);
            }
            if (!t.kit.isEmpty()) {
                ListTag kit = new ListTag();
                for (CavernKitPiece.Cut k : t.kit) kit.add(k.save());
                c.put("kit", kit);
            }
            if (t.walls != null) c.put("walls", t.walls.save());
            if (t.cutting != null) {
                c.put("cutting", saveWork(t.cutting));
                c.putInt("cutting_at", t.cuttingAt);
            }
            c.putInt("next", t.nextId);
            if (t.seen >= 0) c.putLong("seen", t.seen);
            if (t.owed > 0) c.putInt("owed", t.owed);
            c.put("building_goods", t.supply.save());
            if (!t.tally.isEmpty()) {
                CompoundTag tally = new CompoundTag();
                t.tally.forEach((item, n) -> tally.putLong(item.toString(), n));
                c.put("tally", tally);
            }
            if (t.awayPick != null) {
                CompoundTag ap = new CompoundTag();
                ap.putString("blueprint", t.awayPick.blueprint());
                ap.putString("variant", t.awayPick.variant());
                ap.putInt("stage", t.awayPick.stage());
                c.put("away_pick", ap);
                if (t.awayDue > 0) c.putInt("away_due", t.awayDue);
            }
            if (t.yard != null) c.putLong("yard", t.yard.asLong());
            if (t.board != null) c.putLong("board", t.board.asLong());
            if (t.census != null) c.putLong("census", t.census.asLong());
            if (!t.hallSigns.isEmpty()) c.putLongArray("hall_signs", t.hallSigns.stream().mapToLong(BlockPos::asLong).toArray());
            if (!t.yards.isEmpty()) c.put("yards", new LongArrayTag(t.yards.stream().mapToLong(BlockPos::asLong).toArray()));
            if (t.specialty != null) c.putString("specialty", t.specialty);
            c.put("growth", saveGrowth(t.growth));
            ListTag sites = new ListTag();
            for (Site s : t.sites.values()) {
                CompoundTag st = new CompoundTag();
                st.putString("id", s.id);
                st.putString("blueprint", s.blueprint.toString());
                st.putString("variant", s.variant);
                st.putLong("origin", s.origin.asLong());
                st.putString("rotation", s.rotation.name());
                st.putInt("stage", s.stage);
                st.putBoolean("complete", s.complete);
                if (s.unchalked) st.putBoolean("unchalked", true);
                st.put("tags", strings(s.tags));
                sites.add(st);
            }
            c.put("sites", sites);
            ListTag works = new ListTag();
            for (Work w : t.works.values()) works.add(saveWork(w));
            c.put("works", works);
            list.add(c);
        });
        tag.put("towns", list);
        tag.put("founded", new LongArrayTag(founded.stream().mapToLong(Long::longValue).toArray()));
        if (annalCheckpoint > 0) tag.putLong("annal_checkpoint", annalCheckpoint);
        return tag;
    }

    static TownBuilds load(CompoundTag tag, HolderLookup.Provider registries) {
        TownBuilds b = new TownBuilds();
        for (long f : tag.getLongArray("founded")) b.founded.add(f);
        b.annalCheckpoint = tag.getLong("annal_checkpoint");
        for (Tag tt : tag.getList("towns", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) tt;
            Town t = b.town(c.getUUID("id"));
            if (c.contains("layout")) t.layout = ResourceLocation.tryParse(c.getString("layout"));
            // Codec<Size> has no byName (it is typed as a plain Codec): match the serialized name (fixes #2699's load line).
            for (Settlements.Size sz : Settlements.Size.values()) if (sz.getSerializedName().equals(c.getString("size"))) t.size = sz;
            if (c.contains("mouth")) t.mouth = BlockPos.of(c.getLong("mouth"));
            if (c.contains("dock")) t.dock = BlockPos.of(c.getLong("dock"));
            t.cavernSite = c.getInt("cavern_site");
            if (c.contains("lift")) t.lift = BlockPos.of(c.getLong("lift"));
            t.liftDrop = c.getInt("lift_drop");
            for (long l : c.getLongArray("lamps")) t.lamps.add(BlockPos.of(l));
            t.sunScale = Math.max(1, c.getInt("sun_scale"));
            t.nextId = c.getInt("next");
            t.seen = c.contains("seen") ? c.getLong("seen") : -1;
            t.owed = c.getInt("owed");
            t.supply.read(c.getCompound("building_goods"));
            CompoundTag tally = c.getCompound("tally");
            for (String k : tally.getAllKeys()) {
                ResourceLocation item = ResourceLocation.tryParse(k);
                if (item != null) t.tally.put(item, tally.getLong(k));
            }
            if (c.contains("away_pick")) {
                CompoundTag ap = c.getCompound("away_pick");
                t.awayPick = new VillageGrowth.Pending(ap.getString("blueprint"), ap.getString("variant"), ap.getInt("stage"), null);
                t.awayDue = c.getInt("away_due");
            }
            if (c.contains("yard")) t.yard = BlockPos.of(c.getLong("yard"));
            if (c.contains("board")) t.board = BlockPos.of(c.getLong("board"));
            if (c.contains("census", Tag.TAG_LONG)) t.census = BlockPos.of(c.getLong("census"));
            for (long l : c.getLongArray("hall_signs")) t.hallSigns.add(BlockPos.of(l));
            for (long l : c.getLongArray("yards")) t.yards.add(BlockPos.of(l));
            if (c.contains("specialty")) t.specialty = c.getString("specialty");
            loadGrowth(t.growth, c.getCompound("growth"));
            for (Tag st : c.getList("sites", Tag.TAG_COMPOUND)) {
                CompoundTag s = (CompoundTag) st;
                ResourceLocation bp = ResourceLocation.tryParse(s.getString("blueprint"));
                if (bp == null) continue;
                Rotation r;
                try {
                    r = Rotation.valueOf(s.getString("rotation"));
                } catch (IllegalArgumentException e) {
                    r = Rotation.NONE;
                }
                Site site = new Site(s.getString("id"), bp, s.getString("variant"), BlockPos.of(s.getLong("origin")), r,
                        s.getInt("stage"), s.getBoolean("complete"));
                site.unchalked = s.getBoolean("unchalked");
                for (Tag x : s.getList("tags", Tag.TAG_STRING)) site.tags.add(x.getAsString());
                t.sites.put(site.id, site);
            }
            for (Tag wt : c.getList("works", Tag.TAG_COMPOUND)) {
                Work work = loadWork((CompoundTag) wt);
                if (t.sites.containsKey(work.site)) t.works.put(work.site, work);
            }
            var blocks = registries.lookupOrThrow(Registries.BLOCK);
            for (Tag k : c.getList("kit", Tag.TAG_COMPOUND)) t.kit.add(CavernKitPiece.Cut.load((CompoundTag) k, blocks));
            if (c.contains("walls")) t.walls = CavernRooms.Walls.load(c.getCompound("walls"));
            if (c.contains("cutting")) {
                t.cutting = loadWork(c.getCompound("cutting"));
                t.cuttingAt = c.getInt("cutting_at");
            }
        }
        return b;
    }

    static CompoundTag saveWork(Work w) {
        CompoundTag wt = new CompoundTag();
        wt.putString("site", w.site);
        wt.putInt("stage", w.stage);
        wt.putInt("cursor", w.cursor);
        if (!w.policy.equals(BuildQueue.Policy.DEFAULT)) {
            wt.putString("priority", w.policy.mode().name());
            wt.putString("resume", w.policy.resume().name());
            wt.putLong("revision", w.policy.revision());
        }
        if (w.due > 0) wt.putInt("due", w.due);
        wt.putInt("skipped", w.skipped);
        wt.putBoolean("grounded", w.grounded);
        wt.put("outstanding", new LongArrayTag(w.outstanding.stream().mapToLong(Long::longValue).toArray()));
        CompoundTag issued = new CompoundTag();
        w.issued.forEach((pos, tick) -> {
            if (w.outstanding.contains(pos)) issued.putLong(pos.toString(), tick);
        });
        if (!issued.isEmpty()) wt.put("issued", issued);
        if (!w.scaffold.isEmpty()) wt.put("scaffold", new LongArrayTag(w.scaffold.stream().mapToLong(Long::longValue).toArray()));
        return wt;
    }

    static Work loadWork(CompoundTag w) {
        Work work = new Work(w.getString("site"), w.getInt("stage"));
        work.cursor = w.getInt("cursor");
        var resume = BuildQueue.Mode.saved(w.getString("resume"));
        work.policy = new BuildQueue.Policy(BuildQueue.Mode.saved(w.getString("priority")),
                resume.held() ? BuildQueue.Mode.NORMAL : resume, w.getLong("revision"));
        work.due = w.getInt("due");
        work.skipped = w.getInt("skipped");
        // A work saved before ground work (#2519) that had begun its steps stands on its ground already.
        work.grounded = w.contains("grounded") ? w.getBoolean("grounded") : work.cursor > 0;
        for (long p : w.getLongArray("outstanding")) work.outstanding.add(p);
        CompoundTag issued = w.getCompound("issued");
        for (Long p : work.outstanding) {
            if (issued.contains(p.toString())) work.issued.put(p, issued.getLong(p.toString()));
        }
        for (long p : w.getLongArray("scaffold")) work.scaffold.add(p);
        return work;
    }

    private static CompoundTag saveGrowth(VillageGrowth.State g) {
        CompoundTag c = new CompoundTag();
        if (g.pending != null) {
            CompoundTag p = new CompoundTag();
            p.putString("blueprint", g.pending.blueprint());
            p.putString("variant", g.pending.variant());
            p.putInt("stage", g.pending.stage());
            if (g.pending.building() != null) p.putString("building", g.pending.building());
            c.put("pending", p);
        }
        CompoundTag strikes = new CompoundTag();
        g.strikes.forEach(strikes::putInt);
        c.put("strikes", strikes);
        CompoundTag cool = new CompoundTag();
        g.cooldowns.forEach(cool::putLong);
        c.put("cooldowns", cool);
        c.putLong("idle", g.idleTicks);
        c.putLong("idle_last", g.idleLast);
        c.putLong("none_until", g.noProjectsUntil);
        return c;
    }

    private static void loadGrowth(VillageGrowth.State g, CompoundTag c) {
        if (c.contains("pending")) {
            CompoundTag p = c.getCompound("pending");
            g.pending = new VillageGrowth.Pending(p.getString("blueprint"), p.getString("variant"), p.getInt("stage"),
                    p.contains("building") ? p.getString("building") : null);
        }
        CompoundTag strikes = c.getCompound("strikes");
        for (String k : strikes.getAllKeys()) g.strikes.put(k, strikes.getInt(k));
        CompoundTag cool = c.getCompound("cooldowns");
        for (String k : cool.getAllKeys()) g.cooldowns.put(k, cool.getLong(k));
        g.idleTicks = c.getLong("idle");
        g.idleLast = c.contains("idle_last") ? c.getLong("idle_last") : -1;
        g.noProjectsUntil = c.getLong("none_until");
    }

    private static ListTag strings(Set<String> s) {
        ListTag l = new ListTag();
        for (String x : s) l.add(StringTag.valueOf(x));
        return l;
    }

    /** Every town with builds here. */
    public Map<UUID, Town> towns() {
        return towns;
    }
}
