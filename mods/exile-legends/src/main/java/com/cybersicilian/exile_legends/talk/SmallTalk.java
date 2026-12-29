package com.cybersicilian.exile_legends.talk;

import static com.cybersicilian.exile_legends.talk.FavourTalk.text;

import com.cybersicilian.exile_core.character.CharacterTable;
import java.util.Set;
import net.minecraft.network.chat.Component;

/** A question and two distinct replies. Bind the story to the offer so rain stopping mid-answer can't change the subject. */
final class SmallTalk {
    private SmallTalk() {}
    private static final Set<String> CULTURES = Set.of("settler", "starwatch", "artificer", "holdfolk", "hollowed");
    record Beat(String topic, String reply) {}

    static void start(FavourTalk f) {
        var level = f.player.serverLevel();
        String scene = level.isThundering() ? "storm" : level.isRainingAt(f.speaker.blockPosition()) ? "rain"
                : level.isNight() ? "night" : f.book.helped(f.town, f.person) ? "helped" : f.friendly() ? "friend"
                : Math.floorMod(f.person.hashCode() + f.ctx.day(), 2) == 0 ? "day" : "quiet";
        f.chat(new Beat(scene, ""), text("chat.ask"));
    }

    static void visit(FavourTalk f) { custom(f, "visit"); }
    static void supper(FavourTalk f) { custom(f, "supper"); }

    private static void custom(FavourTalk f, String topic) {
        var species = CharacterTable.species().get(f.ctx.person().species);
        String culture = species != null && species.culture() != null && CULTURES.contains(species.culture())
                ? species.culture() : "settler";
        f.chat(new Beat(culture + "." + topic, ""), text("chat." + topic));
    }

    static Component answer(FavourTalk f, Beat beat) {
        String prefix = "chat." + beat.topic() + ".";
        if (beat.reply().isEmpty()) {
            f.chat(new Beat(beat.topic(), "a"), text(prefix + "ask_a"));
            f.chat(new Beat(beat.topic(), "b"), text(prefix + "ask_b"));
        }
        if (!beat.topic().endsWith(".supper")) supper(f);
        if (!beat.topic().endsWith(".visit")) visit(f);
        if (beat.topic().contains(".")) {
            f.add(FavourTalk.Action.ROOTS, text("roots"));
            f.add(FavourTalk.Action.PLACE, text("place.ask"));
        }
        f.add(FavourTalk.Action.MENU, text("menu"));
        f.add(FavourTalk.Action.BACK, text("back"));
        return text(prefix + (beat.reply().isEmpty() ? "line" : beat.reply()));
    }
}
