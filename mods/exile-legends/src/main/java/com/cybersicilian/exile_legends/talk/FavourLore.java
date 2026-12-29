package com.cybersicilian.exile_legends.talk;

import static com.cybersicilian.exile_legends.talk.FavourTalk.text;

import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_core.character.CharacterTable;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_legends.talk.FavourTalk.Action;
import net.minecraft.network.chat.Component;

/** The speaker's own custom, an outsider's question and what this particular town remembers. */
final class FavourLore {
    private FavourLore() {}

    private static Component line(Species species, String part) {
        var fallback = text("kin.local." + part);
        if (species == null) return fallback;
        return Component.translatableWithFallback("exile_legends.favours.kin." + species.id() + "." + part, "%s", fallback);
    }

    static Component custom(FavourTalk f) {
        return line(CharacterTable.species().get(f.ctx.person().species), "story");
    }

    static Component advice(FavourTalk f) {
        return line(Characters.species(f.player), "guest");
    }

    static void options(FavourTalk f) {
        Species speaker = CharacterTable.species().get(f.ctx.person().species);
        Species player = Characters.species(f.player);
        boolean same = player != null && speaker != null && player.id().equals(speaker.id());
        f.add(Action.ROOTS, speaker == null ? text("roots") : text(same ? "shared" : "other", speaker.name()));
        if (player != null) f.add(Action.GUEST, text(same ? "kin" : "guest", player.name()));
        f.add(Action.PLACE, text(f.book.helped(f.town, f.person) ? "place.remember" : "place.ask"));
    }

    static Component answer(FavourTalk f, Action action) {
        Species speaker = CharacterTable.species().get(f.ctx.person().species);
        Component line = switch (action) {
            case ROOTS -> {
                f.add(Action.MORE, line(speaker, "ask"));
                yield custom(f);
            }
            case MORE -> {
                SmallTalk.visit(f);
                yield line(speaker, "reply");
            }
            case GUEST -> {
                SmallTalk.supper(f);
                Species player = Characters.species(f.player);
                if (player != null && speaker != null && player.id().equals(speaker.id()))
                    yield text("among", line(speaker, "guest"));
                yield line(player, "guest");
            }
            case PLACE -> {
                f.add(Action.WEATHER, text("weather.ask"));
                if (f.book.helped(f.town, f.person)) f.add(Action.MEMORY, text("memory.ask"));
                var home = f.ctx.found().town();
                String where = home.capital ? "capital" : home.member(f.player) ? "charter" :
                        f.ctx.town().population() < 5 ? "small" : "busy";
                yield text("place." + where, FavourTalk.name(home), f.ctx.town().population());
            }
            case WEATHER -> {
                var level = f.player.serverLevel();
                String time = level.isThundering() ? "storm" : level.isRainingAt(f.speaker.blockPosition()) ? "rain" :
                        level.isNight() ? "night" : Acts.of(f.player) == 0 ? "landfall" : "day";
                SmallTalk.start(f);
                var lineNow = text("weather." + time);
                SeasonTalk.season(f.ctx.town(), DailyTick.goods).ifPresent(s -> lineNow.append(" ").append(s));
                yield lineNow;
            }
            default -> text("changed");
        };
        f.add(Action.MENU, text("menu"));
        return line;
    }
}
