package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.work.DayHire;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Hiring a townsperson for the day from their talk box (#2508): the offer shows its price in beads, and once hired the
 * same box extends the day, sets the stance of all your hands nearby, or lets them go. No hire screen of its own; the
 * rules are {@link DayHire}, the bookkeeping {@link Payroll} and {@link HiredHands}.
 */
public final class HireTalk implements TownTopics.Provider {
    static final String HIRE = "hire", EXTEND = "hire.extend", RELEASE = "hire.release",
            FIGHT = "hire.fight", HOLD = "hire.hold";
    private static final List<String> MINE = List.of(HIRE, EXTEND, RELEASE, FIGHT, HOLD);

    @Override
    public List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
        var options = new ArrayList<Talk.Option>();
        ManagementTalk.options(player, e, options);
        options.addAll(contract(player, e));
        return options;
    }

    private static List<Talk.Option> contract(ServerPlayer player, TownspersonEntity e) {
        Optional<DayHire.Contract> c = Payroll.contract(player.serverLevel(), e);
        if (c.isPresent() && !c.get().employer().equals(Characters.id(player))) return List.of();
        Optional<Payroll.DayWage> w = Payroll.dayWage(player, e);
        if (w.isEmpty()) return List.of();
        List<Talk.Option> out = new ArrayList<>();
        if (c.isEmpty()) {
            String kind = w.get().guard() ? "guard" : "companion";
            out.add(new Talk.Option(HIRE, Component.translatable("exile_commons.talk.hire." + kind),
                    Purse.asCoins(w.get().playerPays())));
            return out;
        }
        long now = HiredHands.now(player.getServer());
        out.add(new Talk.Option(EXTEND, Component.translatable("exile_commons.talk.hire.extend", c.get().hoursLeft(now)),
                Purse.asCoins(w.get().playerPays())));
        out.add(c.get().aggressive()
                ? new Talk.Option(HOLD, Component.translatable("exile_commons.talk.hire.hold"))
                : new Talk.Option(FIGHT, Component.translatable("exile_commons.talk.hire.fight")));
        out.add(new Talk.Option(RELEASE, Component.translatable("exile_commons.talk.hire.release")));
        return out;
    }

    @Override
    public boolean handles(String option) {
        return MINE.contains(option) || ManagementTalk.handles(option);
    }

    @Override
    public Optional<Component> answer(ServerPlayer player, TownspersonEntity e, String option) {
        if (ManagementTalk.handles(option)) return Optional.of(ManagementTalk.answer(player, e, option));
        return Optional.of(switch (option) {
            case HIRE, EXTEND -> Payroll.hireForDay(player, e).map(why -> {
                Cue.no(player, e, Why.TURNED);
                return Component.translatable("exile_commons.hire." + why);
            }).orElseGet(() -> Component.translatable(option.equals(HIRE) ? "exile_commons.hire.yes" : "exile_commons.hire.extended"));
            case RELEASE -> Component.translatable(Payroll.releaseHand(player, e) ? "exile_commons.hire.released"
                    : "exile_commons.hire.not_for_hire");
            case FIGHT -> Component.translatable("exile_commons.hire.fight", Payroll.stance(player, true));
            default -> Component.translatable("exile_commons.hire.hold", Payroll.stance(player, false));
        });
    }
}
