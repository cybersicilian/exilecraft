package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.cue.Talk;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Other mods' replies in a townsperson's box (#1810): a lesson, hiring, the law, Exile Legends' talk. Each registers
 * with {@link #register}; one may hold the box for a while ({@link Provider#holds}), as a witness does with what they
 * saw (docs/crime/talk.md). Small talk for its own sake was cut (Ian, 2026-12-11: "simplify NPC menus ... don't just
 * have dialogue for the sake of dialogue"): every button here does something or tells the player something they use.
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
    }
}
