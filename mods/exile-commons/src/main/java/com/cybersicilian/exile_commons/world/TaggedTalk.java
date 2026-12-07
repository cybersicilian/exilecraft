package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.CharacterTags;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;

/**
 * Townsfolk answering a character's dialogue tags (docs/characters.md § Dialogue tags), as Baldur's Gate 3's people
 * answer your race and class. Two things, both data ({@code data/<ns>/exile/talk/*.json}, {@code greet} and
 * {@code asks}, each with {@code if}, a {@link com.cybersicilian.exile.rules.character.TagGate} line, and {@code who},
 * the trades it is for, none meaning anyone):
 * <ul>
 *   <li>a <b>greeting</b> for the character's kind, said on first meeting and now and then after;</li>
 *   <li>an <b>ask</b>, a reply only that kind can make, labelled with the tag that opened it ({@code [Soldier] Who
 *       drills the watch here?}). Each person answers each ask once per character; a {@code rapport} ask warms them
 *       to you ({@link Relationship.Event#RAPPORT}).</li>
 * </ul>
 * Lines are lang keys. A box shows at most {@link #MAX_ASKS} asks, the table's first.
 */
public final class TaggedTalk {
    static final String PREFIX = "tagged.";
    static final int MAX_ASKS = 2;
    /** How often a greeting for your kind comes again after the first meeting: one time in this many. */
    static final int AGAIN = 4;
    private static final String ASKED = "exile_tagged_asks";

    record Greet(String gate, Set<String> who, String line) {}

    record Ask(String id, String gate, Set<String> who, String label, String line, boolean rapport) {}

    private TaggedTalk() {}

    static final TownTopics.Provider PROVIDER = new TownTopics.Provider() {
        @Override
        public List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
            Optional<Townsperson> person = e.talkPerson(player.serverLevel());
            if (person.isEmpty()) return List.of();
            List<Talk.Option> out = new ArrayList<>();
            for (Ask a : Table.INSTANCE.asks.values()) {
                if (out.size() >= MAX_ASKS) break;
                if (open(player, person.get(), a.who(), a.gate()) && !asked(player, person.get().id, a.id(), false)) {
                    out.add(new Talk.Option(PREFIX + a.id(),
                            CharacterTags.label(player, a.gate(), Component.translatable(a.label()))));
                }
            }
            return out;
        }

        @Override
        public boolean handles(String option) { return option.startsWith(PREFIX); }

        @Override
        public Optional<Component> answer(ServerPlayer player, TownspersonEntity e, String option) {
            Ask a = Table.INSTANCE.asks.get(option.substring(PREFIX.length()));
            Optional<Townsperson> person = e.talkPerson(player.serverLevel());
            if (a == null || person.isEmpty() || !open(player, person.get(), a.who(), a.gate())) return Optional.empty();
            if (asked(player, person.get().id, a.id(), false)) return Optional.of(Component.translatable(a.line()));
            asked(player, person.get().id, a.id(), true);
            if (a.rapport()) {
                person.get().feel(Characters.id(player), Relationship.Event.RAPPORT);
                SettlementData.get(player.getServer()).setDirty();
            }
            return Optional.of(Component.translatable(a.line()));
        }
    };

    /**
     * A greeting for the player's kind from {@code e}, if one fits: always when they have never met (the person holds
     * no feeling of their own toward this character yet), else one time in {@link #AGAIN}.
     */
    static Optional<Component> greeting(ServerPlayer player, TownspersonEntity e) {
        Optional<Townsperson> person = e.talkPerson(player.serverLevel());
        if (person.isEmpty()) return Optional.empty();
        boolean met = person.get().relationships.containsKey(Characters.id(player));
        if (met && e.getRandom().nextInt(AGAIN) != 0) return Optional.empty();
        List<Greet> fit = Table.INSTANCE.greet.stream().filter(g -> open(player, person.get(), g.who(), g.gate())).toList();
        if (fit.isEmpty()) return Optional.empty();
        return Optional.of(Component.translatable(fit.get(e.getRandom().nextInt(fit.size())).line()));
    }

    /** Whether a line for {@code who} under {@code gate} is for this person and this player. */
    private static boolean open(ServerPlayer player, Townsperson person, Set<String> who, String gate) {
        return (who.isEmpty() || who.contains(trade(person))) && CharacterTags.test(player, gate);
    }

    /** Their trade as the topics name it: a specialist's id without its namespace, else the profession. */
    private static String trade(Townsperson p) {
        String key = p.likesKey();
        return key == null ? "" : key.substring(key.indexOf(':') + 1);
    }

    /** Whether this character has made {@code ask} of {@code person}; {@code mark} records that it has. */
    private static boolean asked(ServerPlayer player, UUID person, String ask, boolean mark) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag all = kept.getCompound(ASKED);
        String key = Characters.id(player) + "/" + person;
        CompoundTag mine = all.getCompound(key);
        if (!mark) return mine.getBoolean(ask);
        mine.putBoolean(ask, true);
        all.put(key, mine);
        kept.put(ASKED, all);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        return true;
    }

    /** The greetings and asks, from every pack: ours first, a pack's asks replacing ours by id. */
    public static final class Table extends SimpleJsonResourceReloadListener {
        public static final Table INSTANCE = new Table();
        private volatile List<Greet> greet = List.of();
        private volatile Map<String, Ask> asks = Map.of();

        private Table() { super(new Gson(), "exile/talk"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            List<Greet> g = new ArrayList<>();
            Map<String, Ask> a = new LinkedHashMap<>();
            files.entrySet().stream()
                    .sorted(Comparator.comparing((Map.Entry<ResourceLocation, JsonElement> e) -> !e.getKey().getNamespace().equals(ExileCommons.MOD_ID))
                            .thenComparing(e -> e.getKey().toString()))
                    .forEach(e -> {
                        try {
                            JsonObject root = e.getValue().getAsJsonObject();
                            for (JsonElement j : GsonHelper.getAsJsonArray(root, "greet", new JsonArray())) {
                                JsonObject o = j.getAsJsonObject();
                                g.add(new Greet(GsonHelper.getAsString(o, "if", ""), who(o), GsonHelper.getAsString(o, "line")));
                            }
                            for (JsonElement j : GsonHelper.getAsJsonArray(root, "asks", new JsonArray())) {
                                JsonObject o = j.getAsJsonObject();
                                Ask ask = new Ask(GsonHelper.getAsString(o, "id"), GsonHelper.getAsString(o, "if", ""), who(o),
                                        GsonHelper.getAsString(o, "label"), GsonHelper.getAsString(o, "line"),
                                        GsonHelper.getAsBoolean(o, "rapport", false));
                                a.put(ask.id(), ask);
                            }
                        } catch (RuntimeException ex) {
                            ExileCommons.LOG.error("Bad tagged talk {}: {}", e.getKey(), ex.getMessage());
                        }
                    });
            greet = List.copyOf(g);
            asks = java.util.Collections.unmodifiableMap(a);
        }

        private static Set<String> who(JsonObject o) {
            Set<String> out = new java.util.LinkedHashSet<>();
            GsonHelper.getAsJsonArray(o, "who", new JsonArray()).forEach(w -> out.add(w.getAsString()));
            return Set.copyOf(out);
        }
    }
}
