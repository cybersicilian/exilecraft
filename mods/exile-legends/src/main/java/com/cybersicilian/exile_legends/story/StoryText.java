package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.ai.WrittenQuestlines;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.story.Ending;
import com.cybersicilian.exile.rules.story.Mood;
import com.cybersicilian.exile.rules.story.Objective;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Role;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile_legends.realm.RealmStory;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;

/**
 * The story's words (docs/exile-ai.md § What a questline is, #1660): a questline's title, an objective as a line of
 * the Journal, a hook as townsfolk tell it, and the openings a telling's mood gives it (#1732). Names come from the
 * ledger as the Chronicle gives them; every line is a translation key with plain arguments, so the Ledger's Diary
 * can keep it.
 */
public final class StoryText {
    static final String BASE = "exile_legends.story.";
    /** Openings a mood has ({@code exile_legends.story.opening.<mood>.<n>}). */
    static final int OPENINGS = 3;

    private StoryText() {}

    /** A ref's name as the Chronicle gives it. */
    public static String name(MinecraftServer server, Ref r) {
        return RealmStory.names(server).map(n -> n.name(r)).orElse("");
    }

    public static Component named(MinecraftServer server, Ref r) {
        return Component.literal(name(server, r));
    }

    /** The person an objective or a role means: the person, or a house's ruler. */
    public static Optional<PersonId> person(StoryWorld w, Ref r) {
        return switch (r) {
            case Ref.PersonRef p -> Optional.of(p.id());
            case Ref.HouseRef h -> w.ruler(h.id()).map(Person::id);
            default -> Optional.empty();
        };
    }

    /** A questline's title: what its first step is called. */
    public static MutableComponent title(Questline q) {
        return Component.translatable(q.undertakings().isEmpty() ? q.key() : q.undertakings().get(0).key());
    }

    /** The patron's name, or "" for a questline no one asks for. */
    public static String patron(MinecraftServer server, Questline q) {
        return q.role(Role.PATRON).map(r -> name(server, r)).orElse("");
    }

    /** An ending as the road it is. */
    public static MutableComponent road(Ending e) {
        return Component.translatable(e.key());
    }

    /**
     * An objective as a line: its verb, and what it carries where that matters; %1$s the target, %2$s the place,
     * %3$s what or who is carried.
     */
    public static MutableComponent objective(MinecraftServer server, StoryWorld w, Objective o) {
        String verb = o.verb().name().toLowerCase(Locale.ROOT);
        String key = BASE + "do." + verb;
        if (o.carry() != Objective.Carry.NONE) key += "." + o.carry().name().toLowerCase(Locale.ROOT);
        String place = StoryPlaces.of(server, w, o.at().map(l -> (Ref) l).orElse(o.target()))
                .map(StoryPlaces.Place::name).filter(n -> !n.isBlank())
                .orElseGet(() -> o.at().map(l -> name(server, l)).orElse(name(server, o.target())));
        String with = o.with().map(r -> name(server, r)).orElse("");
        return Component.translatable(key, name(server, o.target()), place, with);
    }

    /**
     * A hook as it is told: the writer's text where one was kept from this very template (#3466), else the template,
     * %1$s the patron, %2$s where they are to be found.
     */
    public static MutableComponent hook(MinecraftServer server, StoryWorld w, Questline q) {
        MutableComponent template = hookTemplate(server, w, q);
        Optional<WrittenQuestlines.Text> kept = StoryData.get(server).written(q.id());
        if (kept.isEmpty()) return template;
        String told = template.getString();
        String shown = WrittenQuestlines.shown(kept, q.id(), told);
        return shown.equals(told) ? template : Component.literal(shown);
    }

    /** The hook as its templates tell it. */
    static MutableComponent hookTemplate(MinecraftServer server, StoryWorld w, Questline q) {
        return Component.translatable(BASE + "hook." + q.hook().kind().name().toLowerCase(Locale.ROOT),
                patron(server, q), hookPlace(server, w, q));
    }

    /** Where the patron is to be found, by the name the place goes by; "" for none. */
    static String hookPlace(MinecraftServer server, StoryWorld w, Questline q) {
        return q.role(Role.PATRON).flatMap(r -> StoryPlaces.of(server, w, r)).map(StoryPlaces.Place::name).orElse("");
    }

    /**
     * The opening a telling's mood gives a line for one character (#1732, V8): the next of the mood's openings they
     * have not heard since the bag was last shuffled, in an order of their own.
     */
    public static MutableComponent opening(StoryData data, UUID character, Mood mood) {
        String m = mood.name().toLowerCase(Locale.ROOT);
        List<String> heard = new ArrayList<>(data.sheet(character).openings());
        List<String> bag = new ArrayList<>();
        for (int i = 1; i <= OPENINGS; i++) bag.add(m + "." + i);
        java.util.Collections.shuffle(bag, new java.util.Random(character.getLeastSignificantBits() ^ m.hashCode()));
        Optional<String> next = bag.stream().filter(k -> !heard.contains(k)).findFirst();
        if (next.isEmpty()) {
            heard.removeIf(k -> k.startsWith(m + "."));
            next = Optional.of(bag.get(0));
        }
        heard.add(next.get());
        data.sheet(character, s -> s.openings(heard));
        return Component.translatable(BASE + "opening." + next.get());
    }
}
