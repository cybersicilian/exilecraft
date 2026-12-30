package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile_commons.world.TownTopics;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.cue.Talk;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;

/**
 * Talking to townsfolk about the law, and the everyday asks that go with it (docs/crime/talk.md, #1810, #1427). One
 * provider in Commons' talk box ({@link TownTopics}), its buttons prefixed {@code talk.}:
 * <ul>
 *   <li>a witness who holds a report against you holds the box on what they saw ({@link Witness}): Bribe, Threaten,
 *       "You saw nothing", a trusted friend's favour, Give it back;</li>
 *   <li>everyone else offers The law here ({@link LawHere}), directions to shops, requests for supplies
 *       ({@link Trades}), Give it back and Make amends where they fit ({@link Amends}), and Fencing's asks of a
 *       tavern keeper and a fence ({@link Underworld}), Tall Tale and Bankruptcy ({@link WaysOut}), and settling an
 *       IOU, a bought guard's patrols and a friend's Good Cop ({@link Leverage}).</li>
 * </ul>
 * Gifts stay Exile Legends' (a plain use with a liked item); a gift's regard is what opens a witness's favour.
 */
public final class LawTalk {
    static final String PREFIX = "talk.";

    private LawTalk() {}

    public static String sizeUp(ServerPlayer p, TownspersonEntity resident) {
        return Ask.of(p, resident).map(Witness::sizeUp).orElse("");
    }

    public static void init(IEventBus modBus) {
        TownTopics.register(PROVIDER);
        Marks.register(Trades::mark);
    }

    /** A gesture neither earns the talk-before-business bonus nor calls for a spoken reply. */
    public static Optional<Component> gesture(ServerPlayer player, TownspersonEntity e, String option) {
        if (!Trades.TRADES.equals(option) && !Trades.NEEDS.equals(option)) return Optional.empty();
        return Ask.of(player, e).map(a -> Trades.NEEDS.equals(option) ? Trades.needs(a) : Trades.ask(a));
    }

    private static final TownTopics.Provider PROVIDER = new TownTopics.Provider() {
        @Override
        public Optional<Component> holds(ServerPlayer player, TownspersonEntity e) {
            return Ask.of(player, e).flatMap(a -> Witness.Case.of(a).map(c -> Witness.holdLine(a, c)));
        }

        @Override
        public List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
            Optional<Ask> ask = Ask.of(player, e);
            if (ask.isEmpty()) return List.of();
            Ask a = ask.get();
            Optional<Witness.Case> held = Witness.Case.of(a);
            if (held.isPresent()) return Witness.options(a, held.get());
            List<Talk.Option> out = new ArrayList<>();
            out.add(LawHere.option());
            out.add(Trades.option(a));
            out.add(new Talk.Option(Trades.NEEDS, Ask.line(TalkLines.NEEDS),
                    List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOWL))));
            Amends.returnOption(a).ifPresent(out::add);
            Amends.amendsOption(a).ifPresent(out::add);
            Underworld.options(a, out);
            WaysOut.options(a, out);
            Leverage.options(a, out);
            return out;
        }

        @Override
        public boolean handles(String option) {
            return option.startsWith(PREFIX);
        }

        @Override
        public Optional<Component> answer(ServerPlayer player, TownspersonEntity e, String option) {
            Optional<Ask> ask = Ask.of(player, e);
            if (ask.isEmpty()) return Optional.empty();
            Ask a = ask.get();
            Optional<Witness.Case> held = Witness.Case.of(a);
            Optional<Component> said = held.isPresent() ? Optional.of(Witness.press(a, held.get(), option)) : everyday(a, option);
            a.dirty();
            return said;
        }
    };

    /** The page closes the box (empty); every other answer is said in it. A witness's button pressed late is stale. */
    private static Optional<Component> everyday(Ask a, String option) {
        return switch (option) {
            case LawHere.LAW -> {
                LawHere.read(a);
                yield Optional.empty();
            }
            case Amends.RETURN -> Optional.of(Amends.giveBack(a, false));
            case Amends.AMENDS -> Optional.of(Amends.makeAmends(a));
            default -> Underworld.answer(a, option).or(() -> WaysOut.answer(a, option)).or(() -> Leverage.answer(a, option))
                    .or(() -> Optional.of(Ask.line(TalkLines.ANYTHING)));
        };
    }
}
