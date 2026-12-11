package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.TopicLines;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/**
 * What else there is to talk about in a townsperson's box (#1810): their trade, the neighbours, the weather and hour,
 * advice. Other mods add theirs with {@link #register}; one may hold the box for a while ({@link Provider#holds}), as a
 * witness does with what they saw (docs/crime/talk.md). Lines are lang keys {@code exile_commons.topic.<topic>.<n>}
 * (a trade's work line is {@code exile_commons.topic.work.<trade>.<n>}), counted in {@link TopicLines}.
 */
public final class TownTopics {
    /** Another mod's topics. An empty answer closes the box (it opened something else, or the moment has passed). */
    public interface Provider {
        List<Talk.Option> options(ServerPlayer player, TownspersonEntity e);

        boolean handles(String option);

        Optional<Component> answer(ServerPlayer player, TownspersonEntity e, String option);

        /**
         * A line that takes the whole box (a witness's accusation, a guard stopping you): while it is there the box
         * opens on it and shows only this provider's options, with Close. None by default.
         */
        default Optional<Component> holds(ServerPlayer player, TownspersonEntity e) {
            return Optional.empty();
        }

        /**
         * The buttons under {@link #answer}'s line when the answer asks something of its own (a pick from a list, a yes),
         * worked out after the answer. Empty, the default, shows the everyday buttons.
         */
        default Optional<List<Talk.Option>> follow(ServerPlayer player, TownspersonEntity e, String option) {
            return Optional.empty();
        }
    }

    /** The provider holding a box ({@link Provider#holds}) and the line it opens on. */
    record Held(Provider provider, Component line) {}

    /** Who a townsperson is in the town ledger, for providers outside this package. */
    public record Speaker(SettlementData.Town town, Townsperson person) {}

    static final String PREFIX = "topic.";
    static final List<String> TOPICS = List.of("trade", "neighbours", "weather", "advice");
    /** Replies only some characters can make come first ({@link TaggedTalk}); other mods' providers follow. */
    private static final List<Provider> PROVIDERS = new CopyOnWriteArrayList<>(List.of(TaggedTalk.PROVIDER));

    private TownTopics() {}

    public static void register(Provider provider) {
        PROVIDERS.add(provider);
    }

    /** {@code e}'s town and ledger entry; empty for someone who lives in no town. */
    public static Optional<Speaker> speaker(ServerLevel level, TownspersonEntity e) {
        return e.talkTown(level).flatMap(t -> t.settlement.person(e.getUUID()).map(p -> new Speaker(t, p)));
    }

    /** The first provider that holds {@code e}'s box for {@code player} now, if any. */
    static Optional<Held> held(ServerPlayer player, TownspersonEntity e) {
        for (Provider p : PROVIDERS) {
            Optional<Component> line = p.holds(player, e);
            if (line.isPresent()) return Optional.of(new Held(p, line.get()));
        }
        return Optional.empty();
    }

    static List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
        Map<String, Talk.Option> out = new LinkedHashMap<>();
        for (Provider p : PROVIDERS) p.options(player, e).forEach(o -> out.putIfAbsent(o.id(), o));
        // The conversation topics sit behind one button, so the everyday row keeps room for errands, verbs and other
        // mods' replies (the box shows at most 18); Talk a While opens them (TownChatter, 2026-12-11).
        if (e.talkPerson(player.serverLevel()).isPresent()) {
            out.put(TownChatter.TALK, new Talk.Option(TownChatter.TALK, Component.translatable("exile_commons.topic.talk")));
        }
        return new ArrayList<>(out.values());
    }

    /** Answers {@code option}, or leaves it when it is nobody's topic. */
    static void choose(ServerPlayer player, TownspersonEntity e, String option) {
        for (Provider p : PROVIDERS) {
            if (!p.handles(option)) continue;
            p.answer(player, e, option).ifPresentOrElse(line -> p.follow(player, e, option).ifPresentOrElse(
                    buttons -> TownTalk.say(player, e, line, buttons), () -> TownTalk.say(player, e, line)), () -> e.listenTo(null));
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!option.startsWith(PREFIX)) return;
        if (option.equals(TownChatter.BACK)) {
            TownTalk.say(player, e, Component.translatable("exile_commons.topic.back.line"));
            return;
        }
        if (option.equals(TownChatter.TALK)) {
            TownTalk.say(player, e, TownChatter.pick("talk.open", com.cybersicilian.exile_commons.town.ChatterLines.OPEN_LINES, e.getRandom()), TownChatter.menu(player, e));
            return;
        }
        // A topic's answer keeps the conversation row up, so the talk goes on until Back.
        String topic = option.substring(PREFIX.length());
        e.talkPerson(level).flatMap(p -> line(level, e, p, topic).or(() -> TownChatter.line(player, e, p, topic)))
                .ifPresent(l -> TownTalk.say(player, e, l, TownChatter.menu(player, e)));
    }

    private static Optional<Component> line(ServerLevel level, TownspersonEntity e, Townsperson p, String topic) {
        RandomSource random = e.getRandom();
        return switch (topic) {
            case "trade" -> Optional.of(trade(p, random));
            case "neighbours" -> Optional.of(neighbours(level, e, p));
            case "weather" -> Optional.of(pick("weather." + sky(level, e), TopicLines.WEATHER_LINES, random));
            case "advice" -> Optional.of(pick("advice", TopicLines.ADVICE_LINES, random));
            default -> Optional.empty();
        };
    }

    private static Component trade(Townsperson p, RandomSource random) {
        String key = p.likesKey();
        String trade = key == null ? "" : key.substring(key.indexOf(':') + 1);
        return pick(TopicLines.TRADES.contains(trade) ? "work." + trade : "work.other", TopicLines.WORK_LINES, random);
    }

    private static Component pick(String what, int lines, RandomSource random) {
        return Component.translatable("exile_commons.topic." + what + "." + (1 + random.nextInt(lines)));
    }

    /** "storm", "rain", "night" or "clear", as it is over them. */
    private static String sky(ServerLevel level, TownspersonEntity e) {
        if (level.isThundering()) return "storm";
        if (level.isRainingAt(e.blockPosition().above())) return "rain";
        return LocalSky.isNightAt(level, e.blockPosition()) ? "night" : "clear";
    }

    /** Two people of their town who are in the world now, by name and trade. */
    private static Component neighbours(ServerLevel level, TownspersonEntity e, Townsperson me) {
        List<Component> near = new ArrayList<>();
        e.talkTown(level).ifPresent(t -> {
            for (Townsperson p : t.settlement.people) {
                Entity body = p.id.equals(me.id) ? null : level.getEntity(p.id);
                if (body != null && near.size() < 2) near.add(body.getDisplayName());
            }
        });
        return switch (near.size()) {
            case 0 -> Component.translatable("exile_commons.topic.neighbours.none");
            case 1 -> Component.translatable("exile_commons.topic.neighbours.one", near.get(0));
            default -> Component.translatable("exile_commons.topic.neighbours.two", near.get(0), near.get(1));
        };
    }
}
