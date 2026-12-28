package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile.rules.dialogue.DialogueTree;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.CharacterTags;
import com.cybersicilian.exile_core.character.Characters;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Dialogue trees ({@link DialogueTree}) in the {@link Talk} box: {@code data/<ns>/exile/dialogue/<id>.json}, id
 * {@code <ns>:<id>}. Any {@link Talker} can hold one: open it with {@link #open} when the player talks to it, and pass
 * every button press to {@link #choose}. The speaker answers through a {@link Host}: which facts hold, the values filled
 * into lines, the actions its nodes ask for. What each character has heard ({@code seen:<node>}) is kept on the player
 * across deaths, per character, so a speaker can tell a first meeting from a return. A {@code tag:<test>} fact asks the
 * character's dialogue tags ({@link CharacterTags}, docs/characters.md § Dialogue tags): an answer gated
 * {@code "if": ["tag:soldier"]} is offered to soldiers only and shows as {@code [Soldier] ...}.
 * <pre>{
 *   "keys": "exile_frontier.caretaker.talk.",      // prefixed to every key that starts with "."
 *   "start": "hello",
 *   "farewell": [{"line": ".bye.again", "if": ["returned"]}, ".bye"],   // said aloud as the box closes
 *   "nodes": {
 *     "hello": {"line": [{"line": ".hello.again", "args": ["iteration"], "if": ["returned"]}, ".hello"],
 *               "do": ["steam"],
 *               "answers": [{"label": ".ask.who", "to": "who", "once": true},
 *                           {"label": ".ask.bell", "to": "bell", "if": ["seen:who"], "unless": ["returned"]}]},
 *     "who":   {"line": ".who", "answers_from": "hello"}   // hello's answers too (bar the one leading here): no Back
 *   }
 * }</pre>
 */
public final class Dialogues {
    /** The speaker's side of a tree. */
    public interface Host {
        /** Whether a fact named in the tree holds for this player ({@code seen:} facts are answered here already). */
        default boolean fact(ServerPlayer player, String name) { return false; }

        /** The value filled into a line for {@code name}. */
        default Object arg(ServerPlayer player, String name) { return name; }

        /** Does what a node asks for on entering it. */
        default void act(ServerPlayer player, String action) {}

        /** Runs after the node's talk box is sent, for actions that replace it with another screen. */
        default void afterOpen(ServerPlayer player, String action) {}

        /** Items displayed on an answer leading to the given node, such as a service fee. */
        default List<ItemStack> answerIcons(ServerPlayer player, String destination) { return List.of(); }

        /** Fresh server offers at a node, evaluated after its actions, such as real objects held for a traveller. */
        default List<Talk.Option> offers(ServerPlayer player, String node) { return extra(player); }

        /** Stable choices such as returning to the town menu are available on every node. */
        default List<Talk.Option> extra(ServerPlayer player) { return List.of(); }

        /** The speaker's own voice for the box and its farewell; null murmurs. */
        @Nullable
        default SoundEvent voice() { return null; }
    }

    private static final String MEMORY = "exile_dialogue";
    private static final char SEP = '#';

    private Dialogues() {}

    /** Route only a node/index pair here. choose still checks the current offer and facts. */
    public static boolean isAnswer(String option) {
        int at = option.lastIndexOf(SEP);
        if (at < 1 || at == option.length() - 1) return false;
        for (int i = at + 1; i < option.length(); i++)
            if (option.charAt(i) < '0' || option.charAt(i) > '9') return false;
        return true;
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(Table.INSTANCE));
    }

    public static boolean exists(ResourceLocation tree) { return Table.INSTANCE.trees.containsKey(tree); }

    /** Opens {@code tree} at its start for {@code player}. False if there is no such tree (or it has nothing to say). */
    public static boolean open(ServerPlayer player, Entity speaker, ResourceLocation tree, Host host) {
        DialogueTree t = Table.INSTANCE.trees.get(tree);
        return t != null && show(player, speaker, tree, t, t.start(), host);
    }

    /**
     * A button of {@code tree} was pressed (the {@link Talker#choose} option): follows it if it is really on offer.
     * {@link Talk#CLOSE} is the goodbye: the speaker says its farewell aloud.
     */
    public static void choose(ServerPlayer player, Entity speaker, ResourceLocation tree, Host host, String option) {
        DialogueTree t = Table.INSTANCE.trees.get(tree);
        if (t == null) return;
        Predicate<String> facts = facts(player, tree, host);
        if (Talk.CLOSE.equals(option)) {
            t.farewell(facts).ifPresent(l -> {
                Component line = line(player, l, host);
                if (host.voice() == null) Words.say(speaker, line);
                else Words.say(speaker, line, host.voice());
            });
            return;
        }
        int at = option.lastIndexOf(SEP);
        if (at < 0) return;
        int index;
        try {
            index = Integer.parseInt(option.substring(at + 1));
        } catch (NumberFormatException ex) {
            return;
        }
        t.follow(option.substring(0, at), index, facts).ifPresent(to -> show(player, speaker, tree, t, to, host));
    }

    /**
     * The line {@code node} of {@code tree} would speak to this player now (its translation key), by the facts as they
     * stand, without opening the box or remembering the node as heard. Empty when there is no such tree or the node
     * has nothing to say. For GameTests, and for anything that must know what a speaker would say before it says it.
     */
    public static Optional<String> lineAt(ServerPlayer player, ResourceLocation tree, String node, Host host) {
        DialogueTree t = Table.INSTANCE.trees.get(tree);
        return t == null ? Optional.empty() : t.show(node, facts(player, tree, host)).map(s -> s.line().key());
    }

    /** Embed an action-free conversation in another menu. The host supplies its own Back and one-use answer ids.
     * A missing tree, gated node or node with side effects leaves the outer conversation and memory untouched. */
    public static Optional<DialogueTree.Shown> visit(ServerPlayer player, ResourceLocation id, String node, Host host) {
        DialogueTree t = Table.INSTANCE.trees.get(id);
        if (t == null) return Optional.empty();
        Optional<DialogueTree.Shown> shown = t.show(node, facts(player, id, host))
                .filter(s -> s.actions().isEmpty() && s.line().args().isEmpty());
        shown.ifPresent(s -> heard(player, id, node));
        return shown;
    }

    private static boolean show(ServerPlayer player, Entity speaker, ResourceLocation id, DialogueTree t, String node,
            Host host) {
        Optional<DialogueTree.Shown> shown = t.show(node, facts(player, id, host));
        if (shown.isEmpty()) return false;
        DialogueTree.Shown s = shown.get();
        heard(player, id, node);
        s.actions().forEach(a -> host.act(player, a));
        List<Talk.Option> options = s.offers().stream()
                .map(o -> new Talk.Option(node + SEP + o.index(), CharacterTags.labelByFacts(player,   // [Soldier] ...
                        o.choice().gate().all(), Component.translatable(o.choice().key())),
                        host.answerIcons(player, o.choice().to()))).toList();
        List<Talk.Option> extra = host.offers(player, node);
        if (!extra.isEmpty()) {
            options = new java.util.ArrayList<>(options);
            options.addAll(extra);
        }
        Talk.open(player, speaker, line(player, s.line(), host), options, host.voice());
        s.actions().forEach(a -> host.afterOpen(player, a));
        return true;
    }

    private static Component line(ServerPlayer player, DialogueTree.Line l, Host host) {
        return Component.translatable(l.key(), l.args().stream().map(a -> host.arg(player, a)).toArray());
    }

    // ---- What each character has heard ------------------------------------------------------------------------

    private static Predicate<String> facts(ServerPlayer player, ResourceLocation tree, Host host) {
        CompoundTag heard = memory(player, tree, false);
        return name -> name.startsWith(DialogueTree.SEEN)
                ? heard.getBoolean(name.substring(DialogueTree.SEEN.length()))
                : CharacterTags.fact(player, name).orElseGet(() -> host.fact(player, name));
    }

    private static void heard(ServerPlayer player, ResourceLocation tree, String node) {
        memory(player, tree, true).putBoolean(node, true);
    }

    /** The character's memory of {@code tree}: persisted data, so it outlives death; a fresh tag when not made. */
    private static CompoundTag memory(ServerPlayer player, ResourceLocation tree, boolean make) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag all = kept.getCompound(MEMORY);
        String who = Characters.id(player).toString();
        CompoundTag mine = all.getCompound(who);
        CompoundTag heard = mine.getCompound(tree.toString());
        if (make) {
            mine.put(tree.toString(), heard);
            all.put(who, mine);
            kept.put(MEMORY, all);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        }
        return heard;
    }

    // ---- Reading the trees ------------------------------------------------------------------------------------

    static DialogueTree parse(JsonObject o) {
        String keys = GsonHelper.getAsString(o, "keys", "");
        JsonObject raw = GsonHelper.getAsJsonObject(o, "nodes");
        Map<String, List<DialogueTree.Choice>> own = new HashMap<>();
        raw.entrySet().forEach(e -> own.put(e.getKey(), answers(keys, e.getValue().getAsJsonObject())));
        Map<String, DialogueTree.Node> nodes = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : raw.entrySet()) {
            JsonObject n = e.getValue().getAsJsonObject();
            List<DialogueTree.Choice> answers = new ArrayList<>(own.get(e.getKey()));
            if (n.has("answers_from")) {
                String from = GsonHelper.getAsString(n, "answers_from");
                List<DialogueTree.Choice> borrowed = own.get(from);
                if (borrowed == null) throw new IllegalArgumentException(e.getKey() + ": answers_from no node \"" + from + "\"");
                borrowed.stream().filter(c -> !c.to().equals(e.getKey()) && !answers.contains(c)).forEach(answers::add);
            }
            nodes.put(e.getKey(), new DialogueTree.Node(lines(keys, n.get("line")), answers,
                    strings(GsonHelper.getAsJsonArray(n, "do", new JsonArray()))));
        }
        return new DialogueTree(GsonHelper.getAsString(o, "start"), nodes, lines(keys, o.get("farewell")));
    }

    private static List<DialogueTree.Choice> answers(String keys, JsonObject n) {
        List<DialogueTree.Choice> out = new ArrayList<>();
        for (JsonElement a : GsonHelper.getAsJsonArray(n, "answers", new JsonArray())) {
            JsonObject c = a.getAsJsonObject();
            out.add(new DialogueTree.Choice(key(keys, GsonHelper.getAsString(c, "label")), GsonHelper.getAsString(c, "to"),
                    gate(c), GsonHelper.getAsBoolean(c, "once", false)));
        }
        return out;
    }

    private static List<DialogueTree.Line> lines(String keys, @Nullable JsonElement e) {
        if (e == null) return List.of();
        if (e.isJsonPrimitive()) return List.of(new DialogueTree.Line(key(keys, e.getAsString())));
        JsonArray all = e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
        if (e.isJsonObject()) all.add(e);
        List<DialogueTree.Line> out = new ArrayList<>();
        for (JsonElement l : all) {
            if (l.isJsonPrimitive()) {
                out.add(new DialogueTree.Line(key(keys, l.getAsString())));
                continue;
            }
            JsonObject lo = l.getAsJsonObject();
            out.add(new DialogueTree.Line(key(keys, GsonHelper.getAsString(lo, "line")),
                    strings(GsonHelper.getAsJsonArray(lo, "args", new JsonArray())), gate(lo)));
        }
        return out;
    }

    private static DialogueTree.Gate gate(JsonObject o) {
        return new DialogueTree.Gate(strings(GsonHelper.getAsJsonArray(o, "if", new JsonArray())),
                strings(GsonHelper.getAsJsonArray(o, "unless", new JsonArray())));
    }

    private static String key(String keys, String key) { return key.startsWith(".") ? keys + key.substring(1) : key; }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        a.forEach(s -> out.add(s.getAsString()));
        return out;
    }

    private static final class Table extends SimpleJsonResourceReloadListener {
        static final Table INSTANCE = new Table();
        private volatile Map<ResourceLocation, DialogueTree> trees = Map.of();

        private Table() { super(new Gson(), "exile/dialogue"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<ResourceLocation, DialogueTree> out = new HashMap<>();
            files.forEach((id, json) -> {
                try {
                    DialogueTree t = parse(json.getAsJsonObject());
                    List<String> problems = t.problems();
                    if (problems.isEmpty()) out.put(id, t);
                    else ExileCore.LOGGER.error("Bad dialogue {}: {}", id, String.join("; ", problems));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad dialogue {}: {}", id, ex.getMessage());
                }
            });
            trees = Map.copyOf(out);
        }
    }
}
