package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.folk.Grapevine;
import com.cybersicilian.exile.rules.folk.Word;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * The Gossip skill in play (#1904; Core's {@code skills/gossip.json} names each):
 * <ul>
 *   <li><b>Name Drop</b> (perk): in talk, name the townsperson who likes you most (of the listener's town first, then
 *       anywhere); the listener hears it as a friend's word of how that one feels ({@link WordRules#nameDrop}), once a
 *       day each. A rival of the one named believes none of it.</li>
 *   <li><b>Spin Doctor</b> (perk): once a week, talk a town out of the worst word it holds about you
 *       ({@link Grapevine#worst}): the word is dropped from everyone in the town, and those who only heard it get back
 *       what hearing it cost you.</li>
 *   <li><b>Busybody</b> (Gossip {@value #BUSYBODY}): the Census Board shows who in town is tied to whom.</li>
 *   <li><b>Introductions</b> (Gossip {@value #INTRODUCTIONS}): a merchant leaving a town carries, for each character
 *       awake who has it, the word of the townsperson there who likes them most, and the next town hears it.</li>
 * </ul>
 * Eavesdrop lives with the talk it overhears ({@link Chats}).
 */
public final class Gossip {
    public static final String NAME_DROP = "gossip.name_drop", SPIN_DOCTOR = "gossip.spin_doctor";
    /** The Gossip levels that open Busybody and Introductions. */
    public static final int BUSYBODY = 45, INTRODUCTIONS = 70;
    /** Spin Doctor's rest, in game ticks: a week. */
    static final long WEEK = 7 * 24000L;

    private Gossip() {}

    static int level(ServerPlayer p) {
        return Skill.byId("gossip").map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    /** Whether the Census Board shows this player the town's ties. */
    public static boolean busybody(ServerPlayer p) {
        return level(p) >= BUSYBODY;
    }

    // --- Name Drop ---

    /** Name Drop said to {@code listener}: what they answer. */
    public static Component nameDrop(MinecraftServer server, ServerPlayer player, Entity listenerEntity, Settlement town,
                                     Townsperson listener, Folk listenerFolk) {
        UUID me = Characters.id(player);
        if (!ExileSkills.has(player, NAME_DROP)) return line("name_drop.none");
        Optional<Townsperson> friend = friend(server, town, listener.id, me);
        if (friend.isEmpty()) return line("name_drop.none");
        String name = FolkData.get(server).name(friend.get().id);
        if (listenerFolk.tie(friend.get().id).map(t -> t.kind() == Tie.Kind.RIVAL).orElse(false)) return line("name_drop.rival", name);
        if (!NicheActs.oncePerDay(listenerEntity, "name_drop:" + me)) return line("name_drop.enough", name);
        if (WordRules.hear(listener, me, WordRules.nameDrop(friend.get().relationship(me)))) SettlementData.get(server).setDirty();
        return line("name_drop.yes", name);
    }

    /** The townsperson who likes this character most, friendly or better: of {@code town} first, then of any town. */
    private static Optional<Townsperson> friend(MinecraftServer server, Settlement town, UUID listener, UUID me) {
        Optional<Townsperson> here = fondest(town.people, listener, me);
        if (here.isPresent()) return here;
        List<Townsperson> all = new ArrayList<>();
        for (SettlementData.Town t : SettlementData.get(server).towns()) all.addAll(t.settlement.people);
        return fondest(all, listener, me);
    }

    private static Optional<Townsperson> fondest(List<Townsperson> people, UUID listener, UUID me) {
        return people.stream().filter(p -> !p.id.equals(listener) && p.relationship(me) >= Relationship.Level.FRIENDLY.from)
                .max(Comparator.comparingInt(p -> p.relationship(me)));
    }

    // --- Spin Doctor ---

    static Optional<Word> hearsay(List<Folk> town, UUID who, long day) {
        return Grapevine.worst(town.stream().map(f -> f.words.stream().filter(w -> !w.firstHand()).toList()).toList(),who,day);
    }

    /** Spin Doctor said in {@code town}: the worst word about the player is dropped there. What the listener answers. */
    public static Component spin(MinecraftServer server, ServerPlayer player, Settlement town) {
        UUID me = Characters.id(player);
        if (!ExileSkills.has(player, SPIN_DOCTOR)) return line("spin.none");
        FolkData data = FolkData.get(server);
        long day = Towns.day(server);
        List<Folk> folk = town.people.stream().map(p -> data.folk.get(p.id)).filter(Objects::nonNull).toList();
        Optional<Word> worst = hearsay(folk,me,day);
        if (worst.isEmpty()) return line("spin.none");
        if (!com.cybersicilian.exile_core.skills.TownGossip.spin(player, WEEK)) return line("spin.enough");
        boolean moved = false;
        for (Folk f : folk) {
            Optional<Word> held = f.words.stream().filter(w -> w.sameDeed(worst.get())).findFirst();
            if (held.isEmpty()) continue;
            f.words = Grapevine.dropped(f.words, worst.get());
            if (held.get().firstHand()) continue;   // the one it was done to was there: they keep what they feel
            int back = -Grapevine.heardRegard(held.get().regard(), Grapevine.Closeness.FRIEND, held.get().hops());
            Optional<Townsperson> p = town.person(f.id);
            if (p.isPresent() && WordRules.hear(p.get(), me, back)) moved = true;
        }
        data.setDirty();
        if (moved) SettlementData.get(server).setDirty();
        return line("spin.done");
    }

    // --- Introductions ---

    /**
     * The words a merchant leaving {@code s} carries ahead: for each character awake with Gossip
     * {@value #INTRODUCTIONS}, the introduction of the one here who likes them most ({@link WordRules#introduction}).
     */
    static List<Word> introductions(MinecraftServer server, Settlement s, long day) {
        FolkData data = FolkData.get(server);
        List<Word> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!NicheActs.real(p) || level(p) < INTRODUCTIONS) continue;
            UUID me = Characters.id(p);
            s.people.stream().max(Comparator.comparingInt(t -> t.relationship(me)))
                    .flatMap(t -> WordRules.introduction(me, t.id, data.name(t.id), t.relationship(me), s.name, day))
                    .ifPresent(out::add);
        }
        return out;
    }

    // --- Busybody ---

    /** Who a resident is tied to, as the Census Board writes it after their line ("; friends with Ann"); empty with none. */
    static Optional<Component> ties(FolkData data, Folk f) {
        MutableComponent out = Component.empty();
        int n = 0;
        for (Tie t : f.ties.values()) {
            Folk other = data.folk.get(t.other());
            if (other == null) continue;
            out.append(Component.literal(n++ == 0 ? "; " : ", "))
                    .append(Component.translatable("exile_legends.census.tie." + t.kind().id(), other.name));
        }
        return n == 0 ? Optional.empty() : Optional.of(out);
    }

    private static Component line(String key, Object... args) {
        return Component.translatable("exile_legends.talk." + key, args);
    }
}
