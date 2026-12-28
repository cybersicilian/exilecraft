package com.cybersicilian.exile_legends.talk;

import static com.cybersicilian.exile_legends.talk.NeighbourTalk.text;

import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_commons.world.TownTongues;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Hear a word in a working sentence, answer in common, and hear it again with its meaning.
 * TownTongues still handles the listener, interpreter and ordinary lesson cooldown. No XP or skill bypass here. */
final class LocalSpeech extends SimpleJsonResourceReloadListener {
    static final LocalSpeech INSTANCE = new LocalSpeech();
    private static final ResourceLocation BOOK = ResourceLocation.fromNamespaceAndPath("exile_legends", "work");
    private volatile List<Phrase> phrases = List.of();

    record Phrase(String id, String word, Map<String, String> lines) {
        Phrase { lines = Map.copyOf(lines); }
        String line(Tongue t) { return lines.getOrDefault(t.id(), "~|" + word); }
    }

    enum Stage { HEAR, TRY, RIGHT, WRONG }
    record Lesson(String tongue, String id, Stage stage) implements NeighbourTalk.Choice {}

    private LocalSpeech() { super(new Gson(), "legends/speech"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Phrase> read = new ArrayList<>();
        try {
            if (files.containsKey(BOOK)) {
                for (var entry : files.get(BOOK).getAsJsonObject().entrySet()) {
                    var row = entry.getValue().getAsJsonObject();
                    String word = row.get("word").getAsString();
                    Map<String, String> lines = new LinkedHashMap<>();
                    row.getAsJsonObject("lines").entrySet().forEach(e -> lines.put(e.getKey(), e.getValue().getAsString()));
                    if (!word.matches("[a-z]+") || lines.values().stream().anyMatch(l -> !l.contains("~|" + word)))
                        throw new IllegalArgumentException(entry.getKey());
                    read.add(new Phrase(entry.getKey(), word, lines));
                }
            }
        } catch (RuntimeException ex) {
            com.mojang.logging.LogUtils.getLogger().warn("Bad working phrases in {}", BOOK, ex);
            read.clear();
        }
        phrases = List.copyOf(read);
    }

    static boolean available() { return INSTANCE.phrases.size() >= 3; }

    private static Optional<Tongue> speaker(NeighbourTalk n) {
        return TownTongues.speakerTongue(n.player.serverLevel(), n.home, n.ctx.person());
    }

    static Component begin(NeighbourTalk n) {
        if (!available()) return n.changed();
        var tongue = speaker(n);
        if (tongue.isEmpty()) return n.changed();
        Phrase first = INSTANCE.phrases.stream().filter(p -> p.id().equals(n.trade)).findFirst()
                .orElse(INSTANCE.phrases.getFirst());
        return reply(n, new Lesson(tongue.get().id(), first.id(), Stage.HEAR));
    }

    static Component reply(NeighbourTalk n, Lesson q) {
        var tongue = speaker(n).filter(t -> t.id().equals(q.tongue()));
        List<Phrase> book = INSTANCE.phrases;
        if (!available() || tongue.isEmpty()) return n.changed();
        Phrase p = book.stream().filter(row -> row.id().equals(q.id())).findFirst().orElse(null);
        if (p == null) return n.changed();
        Tongue t = tongue.get();
        int index = book.indexOf(p);
        Component word = Component.literal(t.word(p.word())).withStyle(ChatFormatting.ITALIC);
        Component meaning = text("word." + p.id());
        Lesson ask = new Lesson(t.id(), p.id(), Stage.TRY);
        Lesson next = new Lesson(t.id(), book.get((index + 1) % book.size()).id(), Stage.HEAR);
        if (q.stage() == Stage.TRY) {
            // A listener should be able to distinguish the three words even in a language with homophones.
            List<Phrase> answers = new ArrayList<>(List.of(p));
            for (int i = 1; i < book.size() && answers.size() < 3; i++) {
                Phrase other = book.get((index + i) % book.size());
                if (answers.stream().noneMatch(a -> t.word(a.word()).equals(t.word(other.word())))) answers.add(other);
            }
            if (answers.size() < 3) return n.changed();
            for (int i = answers.size() - 1; i > 0; i--)
                Collections.swap(answers, i, n.player.getRandom().nextInt(i + 1));
            for (var a : answers) n.add(new Lesson(t.id(), p.id(), a == p ? Stage.RIGHT : Stage.WRONG), text("word." + a.id()));
            n.add(new Lesson(t.id(), p.id(), Stage.HEAR), text("speech.again"));
            n.back();
            // Explicit practice is in the original language even for a native speaker. Italic spans are already spoken.
            return Component.literal(t.heard(p.line(t), 0)).withStyle(ChatFormatting.ITALIC);
        }
        boolean full = p.lines().containsKey(t.id());
        Component gloss = text(full ? "phrase." + p.id() : "word." + p.id());
        if (q.stage() == Stage.HEAR) {
            n.add(ask, text(full ? "speech.try" : "speech.test", meaning));
            n.add(next, text("speech.next"));
            n.back();
            return text("speech.hear", word, meaning);
        }
        n.add(ask, text("speech.repeat", gloss));
        int other = (index + 1 + n.player.getRandom().nextInt(book.size() - 1)) % book.size();
        n.add(new Lesson(t.id(), book.get(other).id(), Stage.TRY), text("speech.challenge"));
        n.add(next, text("speech.next"));
        n.back();
        return text(q.stage() == Stage.RIGHT ? "speech.right" : "speech.wrong", word, meaning, text("use." + p.id()));
    }
}
