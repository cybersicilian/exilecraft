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
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.CharacterTags;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.delve.DelveQuestData;
import com.cybersicilian.exile_legends.delve.DelveRising;
import com.cybersicilian.exile_legends.realm.RealmBorders;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Skald in play (docs/quest-script.md P7, #1722): the pack's compiled packages and the packages and patches a
 * datapack carries ({@code data/<namespace>/skald/*.json}, the compiler's IR), with their triggers fired by the
 * game and their cues played. Two events fire: a season's turn fires {@code season.turn} once for each town, the
 * town's ledger answering the {@code town.*} facts; a player's first step into a delve fires
 * {@code delve.entered} for that player, their character answering {@code player.tag}. Limits (L9) are kept with
 * the world, so a {@code once} trigger stays fired across restarts.
 *
 * <p>Every cue kind plays, and none writes on the screen: a {@code rumour} becomes word the town's folk tell (the
 * talk hook asks {@link #rumour}); a {@code talk} line is said by its speaker when next spoken to (a town's folk
 * through {@link #said}, a delve's dead when the player turns to them); a {@code journal} cue is a line of the
 * reader's Diary; a {@code letter} a sealed letter; a {@code scene} a staged scene at the place; a {@code pin} a
 * mark on the reader's atlas; a {@code sound} a sound at the place. A scene's and a sound's key is its id
 * ({@code exile_legends:} unless the key names a namespace).
 *
 * <p>Patches are resolved where the trigger fires: for the world ({@code for world <level name>}), the kind of
 * server ({@code for server dedicated|local}), any datapack ({@code for datapack *}), and for the place's ring
 * ({@code for ring wake}), the culture of the land ({@code for culture frostmarch}), the house that holds it
 * ({@code for house <name>}) and the house whose realm it lies in ({@code for realm <name>}). A patch whose result
 * does not hold ({@link SkaldPatches#holds}) is refused and the package runs unpatched there.
 *
 * <p>Recovery questlines are told from {@code exile.recovery}, the script, unless the server runs with
 * {@code -Dexile.skald.recovery=false}; a script that fails to build a lead's questline leaves that lead to
 * {@code Arcs}' Java and says so in the log.
 */
public final class SkaldPlay extends SimpleJsonResourceReloadListener {
    public static final SkaldPlay INSTANCE = new SkaldPlay();
    /** How far a player may stand from a town's centre and still be near it. */
    private static final double NEAR = 2.0 * SettlementData.TOWN_RADIUS;
    /** Rumours a town holds at once; the oldest is forgotten first. */
    private static final int RUMOURS = 4;
    /** Diary lines a reader keeps from cues. */
    private static final int NOTES = 24;
    /** Lines a speaker holds at once for those who speak to them. */
    private static final int LINES = 4;
    /** How far a sound cue carries, in sixteens of blocks (a sound's volume past 1 is its reach). */
    private static final float SOUND_REACH = 4.0f;
    /** The namespace of a scene or sound key that names none. */
    private static final String NAMESPACE = "exile_legends";

    private final Map<String, SkaldIr.Package> loaded = new LinkedHashMap<>();
    private final List<SkaldPatches.Source> patches = new ArrayList<>();
    /** The packages as they run in each context asked about since the last reload. */
    private final Map<Map<String, String>, List<SkaldIr.Package>> resolved = new HashMap<>();

    private SkaldPlay() {
        super(new Gson(), "skald");
    }

    public static void init() {
        LedgerNotes.source(SkaldPlay::journal);
        // The dead of a delve say a script's talk line to whoever turns to them, before the rite that lays them.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, SkaldPlay::onSpokenTo);
        if (!"false".equals(System.getProperty("exile.skald.recovery"))) {
            SkaldArcs.onFault = why -> ExileLegends.LOG.warn("Skald: {}", why);
            SkaldArcs.scripted = Map.of(Archetype.RECOVERY, ExileRecovery.IR);
            ExileLegends.LOG.info("Skald: Recovery questlines are told from exile.recovery {}", ExileRecovery.HASH);
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        loaded.clear();
        patches.clear();
        synchronized (this) {
            resolved.clear();
        }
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

    /** The packages as they run in this world, where no place is named: world, server and datapack patches only. */
    public List<SkaldIr.Package> packages(MinecraftServer server) {
        return packages(server, Map.of());
    }

    /**
     * The packages as they run in one place of this world: each with the patches for it applied, or as it is when
     * they fail. {@code place} is what {@link #place} says of where the trigger fires.
     */
    public synchronized List<SkaldIr.Package> packages(MinecraftServer server, Map<String, String> place) {
        Map<String, String> context = new TreeMap<>(place);
        context.put("world", server.getWorldData().getLevelName());
        context.put("server", server.isDedicatedServer() ? "dedicated" : "local");
        context.put("datapack", "any");
        List<SkaldIr.Package> known = resolved.get(context);
        if (known != null) return known;
        List<SkaldIr.Package> out = new ArrayList<>();
        for (SkaldIr.Package base : loaded.values()) {
            SkaldPatches.Resolved r = SkaldPatches.resolve(base, patches, context);
            for (SkaldPatches.Problem p : r.problems()) {
                ExileLegends.LOG.warn("Skald patch {}:{}: {}", p.file(), p.line(), p.message());
            }
            List<String> bad = r.ir().map(SkaldPatches::holds).orElse(List.of("its patches conflict"));
            if (!bad.isEmpty()) {
                ExileLegends.LOG.warn("Skald: {} runs unpatched for {}: {}", base.name(), context, String.join("; ", bad));
            }
            out.add(bad.isEmpty() ? r.ir().orElse(base) : base);
        }
        List<SkaldIr.Package> kept = List.copyOf(out);
        resolved.put(context, kept);
        return kept;
    }

    /**
     * What a patch may be written for at a place: its {@code ring} (where the level has rings), and in the
     * overworld the {@code culture} of the land, the {@code house} that holds it and the {@code realm} it lies in
     * ({@link RealmBorders#contexts}). A kind the place cannot answer is left out, so no patch for it applies.
     */
    static Map<String, String> place(ServerLevel level, BlockPos at) {
        Map<String, String> out = new TreeMap<>();
        String ring = ExileServices.ring(level, at);
        if (ring != null) out.put("ring", ring);
        if (level.dimension() == Level.OVERWORLD) {
            RealmBorders.landAt(level, at).ifPresent(land -> out.putAll(RealmBorders.contexts(level.getServer(), land)));
        }
        return out;
    }

    /**
     * Where a trigger fires and whom its cues are for: the level and spot, the readers (who a journal, letter or
     * pin cue is for, and who watches a scene about them), the town when it is a town's, who holds a talk line
     * there ({@code town:<id>}, {@code delve:<site>}), and what the cue's words are called in its text.
     */
    private record Occasion(ServerLevel level, BlockPos at, List<ServerPlayer> readers,
                            @Nullable SettlementData.Town town, String speaker, String placeName, ServerLevel pinLevel,
                            BlockPos pinAt, Map<String, String> names) {
        /** A cue's words past its key as its text names them: what this place calls the word, else who the world casts. */
        List<String> text(SkaldRun.World world, List<String> args, int from) {
            List<String> out = new ArrayList<>();
            for (int i = from; i < args.size(); i++) {
                String word = args.get(i);
                String named = names.get(word);
                out.add(named != null ? named : SkaldRun.who(word, world));
            }
            return out;
        }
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
            ServerLevel level = server.overworld();
            List<ServerPlayer> near = new ArrayList<>();
            for (ServerPlayer p : level.players()) {
                if (p.blockPosition().closerThan(town.center, NEAR)) near.add(p);
            }
            String name = town.settlement.name;
            Occasion here = new Occasion(level, town.center, near, town, "town:" + town.settlement.id, name, level,
                    town.center, Map.of("town", name));
            for (SkaldIr.Package ir : INSTANCE.packages(server, place(level, town.center))) {
                List<String> log = SkaldRun.fire(ir, List.of("season.turn"), world, day, data.fired,
                        (trigger, cue) -> play(data, here, world, cue, day));
                for (String line : log) if (line.startsWith("fire ")) fired++;
            }
        }
        if (fired > 0) {
            data.setDirty();
            ExileLegends.LOG.info("Skald: season {} fired {} trigger(s)", turn, fired);
        }
    }

    /** A delve as a script's facts see it: the one who entered answers {@code player.tag}; its quest names the roles. */
    private record DelveWorld(ServerPlayer player, int site, Map<String, String> cast) implements SkaldRun.World {
        @Override
        public Tri fact(SkaldIr.FactRow fact) {
            List<String> words = fact.words();
            if (words.size() < 2 || !words.get(0).equals("player.tag") || fact.cmp().isPresent()) return Tri.DUNNO;
            try {
                return Tri.of(CharacterTags.test(player, String.join(" ", words.subList(1, words.size()))));
            } catch (RuntimeException e) {
                return Tri.DUNNO;   // a gate the tag table cannot read
            }
        }

        @Override
        public boolean names(String role) {
            return cast.containsKey(role);
        }

        @Override
        public String who(String role) {
            return cast.get(role);
        }

        @Override
        public Optional<String> tenor() {
            return Optional.empty();
        }

        @Override
        public String scope(String word) {
            return switch (word) {
                case "player" -> player.getUUID().toString();
                case "place", "site" -> "delve:" + site;
                default -> word;
            };
        }
    }

    /**
     * A player went into a delve (#2391): the first time that player enters that site, {@code delve.entered} fires
     * for them. {@code mouth} is where they stood before they went in, which is where a pin goes and what the
     * ring, culture, house and realm patches are read from.
     */
    public static void onDelve(ServerLevel interior, int site, ServerPlayer player, String mouthDimension, BlockPos mouth) {
        MinecraftServer server = interior.getServer();
        Data data = Data.get(server);
        if (!data.entered(player.getUUID(), site)) return;
        ServerLevel outside = null;
        for (ServerLevel l : server.getAllLevels()) {
            if (l.dimension().location().toString().equals(mouthDimension)) outside = l;
        }
        // The roles the delve's quest cast (DelveQuests), as the script's words: only names the ledger holds.
        Map<String, String> cast = new HashMap<>();
        DelveQuestData.get(server).of(site).ifPresent(q -> {
            cast.put("place", q.siteName);
            cast.put("keeper", q.keeper);
            cast.put("fallen", q.scarLine);
            cast.put("dead", q.deadName);
            if (!q.kinHouse.isBlank()) cast.put("kin", q.kinHouse);
        });
        String name = cast.getOrDefault("place", "");
        Map<String, String> names = new HashMap<>(cast);
        names.put("site", name);
        names.put("player", player.getGameProfile().getName());
        DelveWorld world = new DelveWorld(player, site, cast);
        Occasion here = new Occasion(interior, player.blockPosition(), List.of(player), null, "delve:" + site, name,
                outside == null ? interior : outside, mouth, names);
        int day = (int) WorldCalendar.today(server);
        Map<String, String> where = outside == null ? Map.of() : place(outside, mouth);
        for (SkaldIr.Package ir : INSTANCE.packages(server, where)) {
            SkaldRun.fire(ir, List.of("delve.entered"), world, day, data.fired, (trigger, cue) -> play(data, here, world, cue, day));
        }
    }

    /** A scene's or a sound's id from a cue's key: the key itself when it names a namespace, else ours. */
    @Nullable
    static ResourceLocation id(String key) {
        return key.indexOf(':') >= 0 ? ResourceLocation.tryParse(key) : ResourceLocation.tryBuild(NAMESPACE, key);
    }

    /** Plays one cue where its trigger fired. The cue's words past its text key are what its text names. */
    private static void play(Data data, Occasion o, SkaldRun.World world, SkaldIr.Step cue, int day) {
        List<String> args = cue.args();
        int to = SkaldRun.cueTo(args);
        String kind = args.isEmpty() ? "" : args.get(0);
        String key = to + 1 < args.size() ? args.get(to + 1) : "";
        List<String> text = o.text(world, args, to + 2);
        Line line = new Line(key, text, day);
        switch (kind) {
            case "rumour" -> {
                if (o.town() != null) data.rumour(o.town().settlement.id, line);
                else ExileLegends.LOG.warn("Skald: a rumour cue needs a town to go round ({})", cue.path());
            }
            // The speaker says it when next spoken to: a town's folk, a delve's dead.
            case "talk" -> data.say(o.speaker(), line);
            case "journal" -> {
                for (ServerPlayer p : o.readers()) data.note(p.getUUID(), line);
            }
            case "letter" -> {
                // A letter names who writes it before who reads it.
                String from = args.size() > 1 ? o.text(world, args.subList(1, 2), 0).get(0) : o.placeName();
                for (ServerPlayer p : o.readers()) Words.letter(p, o.placeName(), from, line.text());
            }
            case "scene" -> {
                ResourceLocation scene = id(key);
                if (scene == null || !Scenes.exists(scene)) {
                    ExileLegends.LOG.warn("Skald: no scene `{}` for the cue {}", key, cue.path());
                    break;
                }
                Scenes.Anchor anchor = Scenes.Anchor.at(Vec3.atBottomCenterOf(o.at()), 0f);
                // About its one reader when there is one; else whoever the scene's file says stands near.
                if (o.town() == null) for (ServerPlayer p : o.readers()) Scenes.play(scene, anchor, o.level(), p, null, null);
                else Scenes.play(scene, anchor, o.level(), null, null, null);
            }
            case "pin" -> {
                for (ServerPlayer p : o.readers()) pin(p, cue.path() + "|" + o.speaker(), o, day);
            }
            case "sound" -> {
                ResourceLocation sound = id(key);
                if (sound == null) {
                    ExileLegends.LOG.warn("Skald: `{}` is no sound id, for the cue {}", key, cue.path());
                    break;
                }
                o.level().playSound(null, o.at(), SoundEvent.createVariableRangeEvent(sound), SoundSource.AMBIENT, SOUND_REACH, 1f);
            }
            default -> ExileLegends.LOG.warn("Skald: `{}` is no cue the game plays ({})", kind, cue.path());
        }
    }

    /** A mark on a reader's atlas at the place, in the record the Ledger's places page reads ({@link LedgerPlaces}). */
    private static void pin(ServerPlayer player, String key, Occasion o, int day) {
        CompoundTag places = player.getPersistentData().getCompound(LedgerPlaces.KEY);
        CompoundTag pin = new CompoundTag();
        pin.putString("name", o.placeName());
        pin.putString("kind", Undertakings.PIN);
        pin.putInt("x", o.pinAt().getX());
        pin.putInt("y", o.pinAt().getY());
        pin.putInt("z", o.pinAt().getZ());
        pin.putLong("day", day);
        if (o.pinLevel().dimension() != Level.OVERWORLD) {
            pin.putString(LedgerPlaces.DIM, o.pinLevel().dimension().location().toString());
        }
        places.put("skald:" + key, pin);
        player.getPersistentData().put(LedgerPlaces.KEY, places);
    }

    /** A line a town's folk have from a script's talk cue: the newest this listener has not been told, said once. */
    public static Optional<Component> said(ServerPlayer player, SettlementData.Town town) {
        return said(player, "town:" + town.settlement.id);
    }

    private static Optional<Component> said(ServerPlayer player, String speaker) {
        Data data = Data.get(player.server);
        List<Line> lines = data.said.getOrDefault(speaker, List.of());
        for (int i = lines.size() - 1; i >= 0; i--) {
            Line l = lines.get(i);
            if (data.heard(player.getUUID(), speaker + "|" + l.key() + "|" + l.day())) return Optional.of(l.text());
        }
        return Optional.empty();
    }

    /** A player turns to one of a delve's dead: it says the line a script gave it, to that player alone. */
    private static void onSpokenTo(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag tag = event.getTarget().getPersistentData();
        if (!tag.contains(DelveRising.TAG, Tag.TAG_INT_ARRAY)) return;
        int[] at = tag.getIntArray(DelveRising.TAG);
        if (at.length != 2) return;
        said(player, "delve:" + at[0]).ifPresent(line -> Words.overheard(player, event.getTarget(), line));
    }

    /** Word a town's folk have from a script's rumour cue: the newest the listener has not heard there, told once. */
    public static Optional<Component> rumour(ServerPlayer player, SettlementData.Town town) {
        Data data = Data.get(player.server);
        List<Line> lines = data.rumours.getOrDefault(town.settlement.id, List.of());
        for (int i = lines.size() - 1; i >= 0; i--) {
            Line l = lines.get(i);
            if (data.heard(player.getUUID(), town.settlement.id + "|" + l.key() + "|" + l.day())) {
                return Optional.of(l.text());
            }
        }
        return Optional.empty();
    }

    private static List<LedgerNotes.Note> journal(ServerPlayer player) {
        List<LedgerNotes.Note> out = new ArrayList<>();
        for (Line l : Data.get(player.server).notes.getOrDefault(player.getUUID(), List.of())) {
            List<Component> names = new ArrayList<>();
            for (String name : l.names()) names.add(Component.literal(name));
            out.add(new LedgerNotes.Note(l.key(), l.day(), names));
        }
        return out;
    }

    /** A cue's text as it is kept: its key, what its words name, and the day it was played. */
    record Line(String key, List<String> names, long day) {
        Line {
            names = List.copyOf(names);
        }

        Component text() {
            return Component.translatable(key, names.toArray());
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("key", key);
            ListTag list = new ListTag();
            for (String name : names) list.add(net.minecraft.nbt.StringTag.valueOf(name));
            t.put("names", list);
            t.putLong("day", day);
            return t;
        }

        static Line load(CompoundTag t) {
            List<String> names = new ArrayList<>();
            // A line kept before cues named more than their town has the one name.
            if (t.contains("name", Tag.TAG_STRING)) names.add(t.getString("name"));
            ListTag list = t.getList("names", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) names.add(list.getString(i));
            return new Line(t.getString("key"), names, t.getLong("day"));
        }
    }

    /**
     * What Skald keeps with the world: which triggers fired when, each town's rumours, the lines each speaker holds,
     * what each reader was told, and which delves each player has entered.
     */
    static final class Data extends SavedData {
        private static final String NAME = "exile_legends_skald";
        final SkaldRun.Fired fired = new SkaldRun.Fired();
        final Map<UUID, List<Line>> rumours = new HashMap<>();
        final Map<UUID, List<Line>> notes = new HashMap<>();
        final Map<String, List<Line>> said = new HashMap<>();
        private final Set<String> entered = new HashSet<>();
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

        /** A line a speaker ({@code town:<id>}, {@code delve:<site>}) holds for whoever speaks to them next. */
        void say(String speaker, Line line) {
            List<Line> lines = said.computeIfAbsent(speaker, k -> new ArrayList<>());
            lines.add(line);
            while (lines.size() > LINES) lines.remove(0);
            setDirty();
        }

        /** Marks a delve entered by a player; true the first time. */
        boolean entered(UUID player, int site) {
            if (!entered.add(player + "|" + site)) return false;
            setDirty();
            return true;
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
            CompoundTag s = new CompoundTag();
            said.forEach((speaker, lines) -> s.put(speaker, lines(lines)));
            tag.put("said", s);
            ListTag e = new ListTag();
            for (String one : entered) e.add(net.minecraft.nbt.StringTag.valueOf(one));
            tag.put("entered", e);
            CompoundTag h = new CompoundTag();
            heard.forEach((listener, all) -> {
                ListTag list = new ListTag();
                for (String line : all) {
                    CompoundTag one = new CompoundTag();
                    one.putString("r", line);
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
            CompoundTag s = tag.getCompound("said");
            for (String speaker : s.getAllKeys()) d.said.put(speaker, lines(s, speaker));
            ListTag e = tag.getList("entered", Tag.TAG_STRING);
            for (int i = 0; i < e.size(); i++) d.entered.add(e.getString(i));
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
