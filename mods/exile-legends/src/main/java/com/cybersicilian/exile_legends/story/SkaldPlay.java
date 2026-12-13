package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.skald.SkaldEval.Tri;
import com.cybersicilian.exile.rules.skald.SkaldIr;
import com.cybersicilian.exile.rules.skald.SkaldPatches;
import com.cybersicilian.exile.rules.skald.SkaldRun;
import com.cybersicilian.exile.rules.skald.gen.ExileRecovery;
import com.cybersicilian.exile.rules.skald.gen.Packages;
import com.cybersicilian.exile.rules.story.Archetype;
import com.cybersicilian.exile.rules.story.SkaldArcs;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Skald in play (docs/quest-script.md P7, #1722): the pack's compiled packages and the packages and patches a
 * datapack carries ({@code data/<namespace>/skald/*.json}, the compiler's IR), with their triggers fired by the
 * game and their cues played. A season's turn fires {@code season.turn} once for each town, the town's ledger
 * answering the {@code town.*} facts; a rumour cue becomes word the town's folk tell (the talk hook asks
 * {@link #rumour}), a journal cue a line of the reader's Diary, a letter cue a sealed letter. Limits (L9) are kept
 * with the world, so a {@code once} trigger stays fired across restarts.
 *
 * <p>Patches are resolved for the world ({@code for world <level name>}), the kind of server
 * ({@code for server dedicated|local}) and any datapack ({@code for datapack *}); a patch whose result does not
 * hold ({@link SkaldPatches#holds}) is refused and the package runs unpatched. Ring, culture, realm and house
 * patches are for the pack's own builds, which the compiler resolves.
 */
public final class SkaldPlay extends SimpleJsonResourceReloadListener {
    public static final SkaldPlay INSTANCE = new SkaldPlay();
    /** How far a player may stand from a town's centre and still be near it. */
    private static final double NEAR = 2.0 * SettlementData.TOWN_RADIUS;
    /** Rumours a town holds at once; the oldest is forgotten first. */
    private static final int RUMOURS = 4;
    /** Diary lines a reader keeps from cues. */
    private static final int NOTES = 24;

    private final Map<String, SkaldIr.Package> loaded = new LinkedHashMap<>();
    private final List<SkaldPatches.Source> patches = new ArrayList<>();
    /** The packages as they run in the world last asked about, by the world's name. */
    private String resolvedFor = "";
    private List<SkaldIr.Package> resolved = List.of();

    private SkaldPlay() {
        super(new Gson(), "skald");
    }

    public static void init() {
        LedgerNotes.source(SkaldPlay::journal);
        if (Boolean.getBoolean("exile.skald.recovery")) {
            SkaldArcs.scripted = Map.of(Archetype.RECOVERY, ExileRecovery.IR);
            ExileLegends.LOG.info("Skald: Recovery questlines are told from exile.recovery {}", ExileRecovery.HASH);
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        loaded.clear();
        patches.clear();
        resolvedFor = "";
        for (Packages.Built b : Packages.ALL) loaded.put(b.ir().name(), b.ir());
        for (Map.Entry<ResourceLocation, JsonElement> file : new TreeMap<>(files).entrySet()) {
            try {
                SkaldIr.File ir = SkaldIr.fromJsonTree(Json.parse(file.getValue().toString()));
                if (ir instanceof SkaldIr.Package p) loaded.put(p.name(), p);   // a datapack's package replaces ours
                else if (ir instanceof SkaldIr.Patch p) patches.add(new SkaldPatches.Source(file.getKey().toString(), p));
            } catch (RuntimeException ex) {
                ExileLegends.LOG.warn("Ignoring the Skald file {}: {}", file.getKey(), ex.getMessage());
            }
        }
        ExileLegends.LOG.info("Skald: {} package(s), {} patch(es)", loaded.size(), patches.size());
    }

    /** The packages as they run in this world: each with the patches for it applied, or as it is when they fail. */
    public synchronized List<SkaldIr.Package> packages(MinecraftServer server) {
        String world = server.getWorldData().getLevelName();
        if (world.equals(resolvedFor)) return resolved;
        Map<String, String> context = Map.of("world", world, "server", server.isDedicatedServer() ? "dedicated" : "local",
                "datapack", "any");
        List<SkaldIr.Package> out = new ArrayList<>();
        for (SkaldIr.Package base : loaded.values()) {
            SkaldPatches.Resolved r = SkaldPatches.resolve(base, patches, context);
            for (SkaldPatches.Problem p : r.problems()) {
                ExileLegends.LOG.warn("Skald patch {}:{}: {}", p.file(), p.line(), p.message());
            }
            List<String> bad = r.ir().map(SkaldPatches::holds).orElse(List.of("its patches conflict"));
            if (!bad.isEmpty()) {
                ExileLegends.LOG.warn("Skald: {} runs unpatched: {}", base.name(), String.join("; ", bad));
            }
            out.add(bad.isEmpty() ? r.ir().orElse(base) : base);
        }
        resolved = List.copyOf(out);
        resolvedFor = world;
        return resolved;
    }

    /** A town as a script's facts see it: its own ledger, read now. A fact the town cannot answer is unknown. */
    private record TownWorld(MinecraftServer server, SettlementData.Town town) implements SkaldRun.World {
        @Override
        public Tri fact(SkaldIr.FactRow fact) {
            if (fact.words().size() != 2 || !fact.words().get(1).equals("town")) return Tri.DUNNO;
            Settlement s = town.settlement;
            return switch (fact.words().get(0)) {
                case "town.population" -> number(fact, s.population());
                // The town's ledger says whether its stores feed it, not what share of mouths: all, or none.
                case "town.fed" -> number(fact, s.fed(DailyTick.goods) ? 1000 : 0);
                case "town.mood" -> number(fact, (int) Math.round(s.averageMood() * 10));
                case "town.guards" -> number(fact, s.guards);
                case "town.player" -> yesNo(fact, !Settlement.SIMULATED.test(s));
                case "town.near_players" -> {
                    BlockPos c = town.center;
                    yield yesNo(fact, server.overworld().getNearestPlayer(c.getX(), c.getY(), c.getZ(), NEAR, false) != null);
                }
                default -> Tri.DUNNO;
            };
        }

        private static Tri number(SkaldIr.FactRow fact, int v) {
            if (fact.cmp().isEmpty() || fact.value().isEmpty()) return Tri.DUNNO;
            try {
                return Tri.of(SkaldRun.compare(v, fact.cmp().get(), Double.parseDouble(fact.value().get())));
            } catch (NumberFormatException e) {
                return Tri.DUNNO;
            }
        }

        private static Tri yesNo(SkaldIr.FactRow fact, boolean v) {
            return fact.cmp().isEmpty() ? Tri.of(v) : Tri.DUNNO;
        }

        @Override
        public boolean names(String role) {
            return false;
        }

        @Override
        public String who(String role) {
            return null;
        }

        @Override
        public Optional<String> tenor() {
            return Optional.empty();
        }

        @Override
        public String scope(String word) {
            return word.equals("town") ? town.settlement.id.toString() : word;
        }
    }

    /** A season turned: {@code season.turn} fires once for each overworld town. */
    public static void onSeason(MinecraftServer server, int turn) {
        Data data = Data.get(server);
        int day = (int) WorldCalendar.today(server);
        String overworld = Level.OVERWORLD.location().toString();
        int fired = 0;
        for (SettlementData.Town town : SettlementData.get(server).towns()) {
            if (!overworld.equals(town.dimension)) continue;
            TownWorld world = new TownWorld(server, town);
            for (SkaldIr.Package ir : INSTANCE.packages(server)) {
                List<String> log = SkaldRun.fire(ir, List.of("season.turn"), world, day, data.fired,
                        (trigger, cue) -> play(server, data, town, cue, day));
                for (String line : log) if (line.startsWith("fire ")) fired++;
            }
        }
        if (fired > 0) {
            data.setDirty();
            ExileLegends.LOG.info("Skald: season {} fired {} trigger(s)", turn, fired);
        }
    }

    /** Plays one cue of a town's trigger. The cue's words past its text key are what its text names. */
    private static void play(MinecraftServer server, Data data, SettlementData.Town town, SkaldIr.Step cue, int day) {
        List<String> args = cue.args();
        int to = SkaldRun.cueTo(args);
        String kind = args.isEmpty() ? "" : args.get(0);
        String key = to + 1 < args.size() ? args.get(to + 1) : "";
        String name = town.settlement.name;
        switch (kind) {
            case "rumour" -> data.rumour(town.settlement.id, new Line(key, name, day));
            case "journal" -> {
                // A town's news in the Diary of whoever stands near it.
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    if (p.level().dimension() == Level.OVERWORLD && p.blockPosition().closerThan(town.center, NEAR)) {
                        data.note(p.getUUID(), new Line(key, name, day));
                    }
                }
            }
            case "letter" -> {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    if (p.level().dimension() == Level.OVERWORLD && p.blockPosition().closerThan(town.center, NEAR)) {
                        Words.letter(p, name, name, Component.translatable(key, name));
                    }
                }
            }
            default -> ExileLegends.LOG.warn("Skald: a `{}` cue has no player of its own in a town's trigger ({})", kind,
                    cue.path());
        }
    }

    /** Word a town's folk have from a script's rumour cue: the newest the listener has not heard there, told once. */
    public static Optional<Component> rumour(ServerPlayer player, SettlementData.Town town) {
        Data data = Data.get(player.server);
        List<Line> lines = data.rumours.getOrDefault(town.settlement.id, List.of());
        for (int i = lines.size() - 1; i >= 0; i--) {
            Line l = lines.get(i);
            if (data.heard(player.getUUID(), town.settlement.id + "|" + l.key() + "|" + l.day())) {
                return Optional.of(Component.translatable(l.key(), l.name()));
            }
        }
        return Optional.empty();
    }

    private static List<LedgerNotes.Note> journal(ServerPlayer player) {
        List<LedgerNotes.Note> out = new ArrayList<>();
        for (Line l : Data.get(player.server).notes.getOrDefault(player.getUUID(), List.of())) {
            out.add(new LedgerNotes.Note(l.key(), l.day(), List.of(Component.literal(l.name()))));
        }
        return out;
    }

    /** A cue's text as it is kept: its key, the town it names, and the day it was played. */
    record Line(String key, String name, long day) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("key", key);
            t.putString("name", name);
            t.putLong("day", day);
            return t;
        }

        static Line load(CompoundTag t) {
            return new Line(t.getString("key"), t.getString("name"), t.getLong("day"));
        }
    }

    /** What Skald keeps with the world: which triggers fired when, each town's rumours, and what each reader was told. */
    static final class Data extends SavedData {
        private static final String NAME = "exile_legends_skald";
        final SkaldRun.Fired fired = new SkaldRun.Fired();
        final Map<UUID, List<Line>> rumours = new HashMap<>();
        final Map<UUID, List<Line>> notes = new HashMap<>();
        private final Map<UUID, List<String>> heard = new HashMap<>();

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null),
                    NAME);
        }

        void rumour(UUID town, Line line) {
            List<Line> lines = rumours.computeIfAbsent(town, k -> new ArrayList<>());
            lines.add(line);
            while (lines.size() > RUMOURS) lines.remove(0);
            setDirty();
        }

        void note(UUID reader, Line line) {
            List<Line> lines = notes.computeIfAbsent(reader, k -> new ArrayList<>());
            lines.add(line);
            while (lines.size() > NOTES) lines.remove(0);
            setDirty();
        }

        /** Marks a rumour heard by a listener; true the first time. */
        boolean heard(UUID listener, String rumour) {
            List<String> all = heard.computeIfAbsent(listener, k -> new ArrayList<>());
            if (all.contains(rumour)) return false;
            all.add(rumour);
            while (all.size() > 64) all.remove(0);
            setDirty();
            return true;
        }

        private static ListTag lines(List<Line> lines) {
            ListTag list = new ListTag();
            for (Line l : lines) list.add(l.save());
            return list;
        }

        private static List<Line> lines(CompoundTag t, String key) {
            List<Line> out = new ArrayList<>();
            ListTag list = t.getList(key, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) out.add(Line.load(list.getCompound(i)));
            return out;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag f = new CompoundTag();
            fired.days().forEach((key, days) -> f.putIntArray(key, days.stream().mapToInt(Integer::intValue).toArray()));
            tag.put("fired", f);
            CompoundTag r = new CompoundTag();
            rumours.forEach((town, lines) -> r.put(town.toString(), lines(lines)));
            tag.put("rumours", r);
            CompoundTag n = new CompoundTag();
            notes.forEach((reader, lines) -> n.put(reader.toString(), lines(lines)));
            tag.put("notes", n);
            CompoundTag h = new CompoundTag();
            heard.forEach((listener, all) -> {
                ListTag list = new ListTag();
                for (String s : all) {
                    CompoundTag one = new CompoundTag();
                    one.putString("r", s);
                    list.add(one);
                }
                h.put(listener.toString(), list);
            });
            tag.put("heard", h);
            return tag;
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            CompoundTag f = tag.getCompound("fired");
            for (String key : f.getAllKeys()) {
                List<Integer> days = new ArrayList<>();
                for (int day : f.getIntArray(key)) days.add(day);
                d.fired.days().put(key, days);
            }
            CompoundTag r = tag.getCompound("rumours");
            for (String town : r.getAllKeys()) d.rumours.put(UUID.fromString(town), lines(r, town));
            CompoundTag n = tag.getCompound("notes");
            for (String reader : n.getAllKeys()) d.notes.put(UUID.fromString(reader), lines(n, reader));
            CompoundTag h = tag.getCompound("heard");
            for (String listener : h.getAllKeys()) {
                List<String> all = new ArrayList<>();
                ListTag list = h.getList(listener, Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) all.add(list.getCompound(i).getString("r"));
                d.heard.put(UUID.fromString(listener), all);
            }
            return d;
        }
    }
}
