package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.folk.Grapevine;
import com.cybersicilian.exile.rules.folk.Word;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.family.FamilyData;
import com.cybersicilian.exile_legends.family.FamilyTree;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Word gets around (docs/townsfolk-and-merchants.md § Word gets around), the world side of {@link Grapevine}. A deed
 * a townsperson feels (Commons' {@link Relationship#witness}) is kept as a word of that character; each town's day
 * passes its people's words to their kin and friends wherever those live, moving their regard; and talking to someone
 * gets the word they hold about you that they haven't said yet.
 */
public final class WordHooks {
    private WordHooks() {}

    /** Commons' witness: a deed worth telling becomes a first-hand word for the one who felt it. */
    public static void felt(Townsperson p, UUID player, Relationship.Event e) {
        if (!Grapevine.worthTelling(e.delta)) return;
        Towns.server().ifPresent(server -> keep(server, p, player, e));
    }

    private static void keep(MinecraftServer server, Townsperson p, UUID player, Relationship.Event e) {
        FolkData data = FolkData.get(server);
        Folk f = data.folk.get(p.id);
        if (f == null) f = Towns.find(server, p.id).map(found -> FolkHooks.ensure(server, found.town().settlement, p)).orElse(null);
        if (f == null) return;
        long day = Towns.day(server);
        String place = f.town == null ? "" : Towns.town(server, f.town).map(t -> t.settlement.name).orElse("");
        f.words = Grapevine.remember(f.words, Word.firstHand(player, WordRules.deed(e), e.delta, p.id, f.name, place, day), day);
        data.setDirty();
    }

    /** One day of talk for a town's folk: their fresh words go to their kin and friends, wherever those live. */
    public static void spread(MinecraftServer server, Settlement s, FolkData data, long day) {
        FamilyTree tree = FamilyData.get(server).tree;
        Map<UUID, List<Grapevine.Link>> links = new HashMap<>();
        Map<UUID, List<Word>> known = new HashMap<>();
        for (Townsperson p : s.people) {
            Folk f = data.folk.get(p.id);
            if (f == null || f.words.isEmpty()) continue;
            f.words = Grapevine.forget(f.words, day);
            List<Grapevine.Link> theirs = links(f, tree, data);
            if (f.words.isEmpty() || theirs.isEmpty()) continue;
            links.put(f.id, theirs);
            known.put(f.id, f.words);
            for (Grapevine.Link l : theirs) known.putIfAbsent(l.other(), data.folk.get(l.other()).words);
        }
        if (links.isEmpty()) return;
        boolean moved = false;
        for (Grapevine.Heard h : Grapevine.spread(known, links, day)) {
            Folk hearer = data.folk.get(h.hearer());
            hearer.words = Grapevine.remember(hearer.words, h.word(), day);
            Optional<Townsperson> person = s.person(h.hearer()).or(() -> Towns.find(server, h.hearer()).map(Towns.Found::person));
            if (person.isPresent() && WordRules.hear(person.get(), h.word().player(), h.regard())) moved = true;
        }
        data.setDirty();
        if (moved) SettlementData.get(server).setDirty();
    }

    /** Who a person tells: their ties, then their kin in the family tree, kin the closer; only folk Legends knows. */
    static List<Grapevine.Link> links(Folk f, FamilyTree tree, FolkData data) {
        Map<UUID, Grapevine.Closeness> by = new LinkedHashMap<>();
        for (Tie t : f.ties.values()) by.merge(t.other(), WordRules.closeness(t.kind()), Grapevine.Closeness::of);
        List<UUID> kin = new ArrayList<>(tree.parents(f.id));
        tree.spouse(f.id).ifPresent(kin::add);
        kin.addAll(tree.children(f.id));
        kin.addAll(tree.siblings(f.id));
        for (UUID k : kin) by.merge(k, Grapevine.Closeness.KIN, Grapevine.Closeness::of);
        List<Grapevine.Link> out = new ArrayList<>();
        by.forEach((id, c) -> {
            if (!id.equals(f.id) && data.folk.containsKey(id)) out.add(new Grapevine.Link(id, c));
        });
        return out;
    }

    // --- word by road (#1901) ---

    /**
     * What a merchant takes out of a town as they leave: its people's fresh words ({@link Grapevine#carried}), and the
     * introductions sent ahead for characters with Gossip's Introductions ({@link Gossip#introductions}, #1904).
     */
    public static List<Word> gather(MinecraftServer server, Settlement s) {
        FolkData data = FolkData.get(server);
        List<List<Word>> held = new ArrayList<>();
        for (Townsperson p : s.people) {
            Folk f = data.folk.get(p.id);
            if (f != null && !f.words.isEmpty()) held.add(f.words);
        }
        long day = Towns.day(server);
        List<Word> out = new ArrayList<>(Grapevine.carried(held, day));
        out.addAll(Gossip.introductions(server, s, day));
        return List.copyOf(out);
    }

    /**
     * A merchant reached a town's square: its people who don't know what they carry hear it as a friend's word
     * ({@link Grapevine#handOver}), and it moves their regard like any word.
     */
    public static void handOver(MinecraftServer server, Settlement s, UUID merchant, List<Word> carried) {
        if (carried.isEmpty()) return;
        FolkData data = FolkData.get(server);
        long day = Towns.day(server);
        Map<UUID, List<Word>> known = new HashMap<>();
        for (Townsperson p : s.people) {
            Folk f = data.folk.get(p.id);
            if (f != null) known.put(f.id, f.words);
        }
        List<Grapevine.Heard> heard = Grapevine.handOver(carried, known, merchant, day);
        if (heard.isEmpty()) return;
        boolean moved = false;
        for (Grapevine.Heard h : heard) {
            Folk hearer = data.folk.get(h.hearer());
            hearer.words = Grapevine.remember(hearer.words, h.word(), day);
            Optional<Townsperson> person = s.person(h.hearer());
            if (person.isPresent() && WordRules.hear(person.get(), h.word().player(), h.regard())) moved = true;
        }
        data.setDirty();
        if (moved) SettlementData.get(server).setDirty();
    }

    // --- what they say ---

    /** The word they hold about this character and haven't said to them yet, as they say it; it is then said. */
    public static Optional<Component> say(MinecraftServer server, Folk f, UUID player, long day) {
        Optional<Word> w = Grapevine.toSay(f.words, player, day);
        w.ifPresent(said -> {
            f.words = Grapevine.said(f.words, said);
            FolkData.get(server).setDirty();
        });
        return w.map(WordHooks::line);
    }

    /** {@code exile_legends.word.<deed>.done} first-hand, {@code .heard} otherwise; %1$s who it was done to, %2$s where. */
    public static Component line(Word w) {
        return Component.translatable(WordRules.key(w.deed(), w.firstHand()), w.subjectName(), w.place());
    }

    // --- saved with the folk, and with a merchant's pack of news ---

    public static ListTag save(List<Word> words) {
        ListTag list = new ListTag();
        for (Word w : words) {
            CompoundTag t = new CompoundTag();
            t.putUUID("player", w.player());
            t.putString("deed", w.deed());
            t.putInt("regard", w.regard());
            t.putUUID("subject", w.subject());
            t.putString("name", w.subjectName());
            t.putString("place", w.place());
            t.putLong("day", w.day());
            t.putInt("hops", w.hops());
            if (w.teller() != null) t.putUUID("teller", w.teller());
            if (w.told()) t.putBoolean("told", true);
            list.add(t);
        }
        return list;
    }

    public static List<Word> load(ListTag list) {
        List<Word> out = new ArrayList<>();
        for (Tag raw : list) {
            if (!(raw instanceof CompoundTag t) || !t.hasUUID("player") || !t.hasUUID("subject")) continue;
            out.add(new Word(t.getUUID("player"), t.getString("deed"), t.getInt("regard"), t.getUUID("subject"),
                    t.getString("name"), t.getString("place"), t.getLong("day"), t.getInt("hops"),
                    t.hasUUID("teller") ? t.getUUID("teller") : null, t.getBoolean("told")));
        }
        return List.copyOf(out);
    }
}
