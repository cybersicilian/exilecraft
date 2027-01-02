package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.WandLoad.*;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.*;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Shared admission for the editor, both ways to lay cards, the assembly bench and the live cast. */
public final class WandCheck {
    private WandCheck() {}
    public record Result(Report report,Problem problem) {
        public boolean fits() { return problem==Problem.NONE; }
        public boolean accept(Player player) {
            if (!fits() && player instanceof ServerPlayer server)
                Cue.no(server,switch(problem){
                    case CHARGES,RESONANCE -> Why.EMPTY;
                    case SLOTS,SOCKETS,POWER,COMPLEXITY,PARALLEL -> Why.FULL;
                    case LOCKED -> Why.UNSKILLED;
                    default -> Why.WRONG_TOOL;
                });
            return fits();
        }
    }
    private static final Result PASS=new Result(null,Problem.NONE);
    private static boolean perk(Player p,String name) {
        return p instanceof ServerPlayer sp?ExileSkills.has(sp,name):FightSync.clientHas(name);
    }
    private static Assists assists(Player p) {
        return new Assists(perk(p,"channeling.spell_fusion"), perk(p,DeckRuntime.REPRISE));
    }

    private static Problem equipment(Player player,CastCards cards) {
        var frame=cards.frame();
        if (frame==null || !frame.valid() || cards.size()!=cards.cards().size()) return Problem.INVALID;
        if (frame.broken()) return Problem.BROKEN;
        int act=player instanceof ServerPlayer sp && !sp.isCreative()?Acts.of(sp):Integer.MAX_VALUE;
        if (frame.build().act()>act) return Problem.LOCKED;
        for (Card card:cards.cards()) {
            if (card instanceof DeckCard d && d.openAct()>act || card instanceof LogicCard l && l.openAct()>act)
                return Problem.LOCKED;
            if (!(card instanceof Card.Payload p)) continue;
            if (cards.source(p)==null || cards.stack(p).getCount()!=1) return Problem.INVALID;
            var schools=frame.limits().schools();
            if (!schools.isEmpty() && !schools.containsAll(p.schools())) return Problem.SCHOOLS;
            if (player instanceof ServerPlayer sp && !cards.source(p).unlocked(sp,cards.stack(p)))
                return Problem.LOCKED;
        }
        return Problem.NONE;
    }
    private static Result result(CastCards cards,int slots,Demand demand,Problem prior) {
        var report=new Report(cards.frame().limits(),slots,cards.parts().sockets(),demand);
        return new Result(report,prior==Problem.NONE?report.problem():prior);
    }

    /** A virtual last slot, never a real item. Relay resets seed, cycle and any palmed card to TOP. */
    public static Result preview(Player player,ItemStack vessel,Card.Payload page,Demand load) {
        return plan(player,new CastCards(vessel,DeckRuntime.cards(vessel)),page,load,DeckItems.State.TOP,-1);
    }

    public static Result adding(Player player,ItemStack vessel,ItemStack next) {
        var stacks=DeckRuntime.cards(vessel);
        stacks.add(next.copyWithCount(1));
        var cards=new CastCards(vessel,stacks);
        // Validate the proposed addition even on a pristine tool. Old intact decks remain playable.
        if (cards.frame()==null) return PASS;
        return plan(player,cards,null,null,DeckItems.State.TOP,-1);
    }

    /** A swap keeps the cursor, charges, shuffle cycle and palmed slot. Check both the live tail and the next cycle. */
    public static Result refit(ServerPlayer player,ItemStack vessel) {
        var cards=CastCards.deck(vessel);
        if (cards.frame()==null) return new Result(null,Problem.INVALID);
        var st=vessel.getOrDefault(DeckItems.STATE.get(),DeckItems.State.TOP);
        var current=plan(player,cards,null,null,st,CastHandling.deferred(vessel,st));
        if (!current.fits()) return current;
        return plan(player,cards,null,null,new DeckItems.State(0,st.cycle()+1,st.seed()),-1);
    }
    private static Result plan(Player player,CastCards cards,Card.Payload extra,Demand load,DeckItems.State st,int deferred) {
        if (cards.frame()==null) return new Result(null,Problem.INVALID);
        var problem=equipment(player,cards);
        int slots=cards.size()+(extra==null?0:1);
        if (problem==Problem.INVALID) return result(cards,slots,Demand.NONE,problem);
        var layout=new ArrayList<>(cards.cards());
        if (extra!=null) layout.add(extra);
        var deck=Vessel.deck(cards.frame().stats(),layout,Optional.empty(),st.seed()).at(st.cursor(),st.cycle());
        Result attempt = null;
        for (var mode : assists(player).choices()) {
            var need = WandLoad.cycle(deck, deferred, mode.draw(), mode.reprise(),
                    p -> p == extra ? load : cards.demand(p));
            attempt = result(cards, slots, need, problem);
            if (attempt.fits() || problem != Problem.NONE) break;
        }
        return Objects.requireNonNull(attempt);
    }

    /** Test entire draws before arming. A perk cannot invalidate an otherwise usable deck.
     * Grand Deck fixes its choice for the whole cycle so each charge and bill matches its preview. */
    static Optional<Assists> admit(ServerPlayer p, CastCards cards, Deck deck, int deferred,
                                    boolean grand, Optional<Assists> fixed, DeckRuntime.Intent intent) {
        if (!cards.modern()) {
            var mode = fixed.orElseGet(() -> assists(p));
            if (intent == DeckRuntime.Intent.NORMAL || allowed(p, deck.cast(deferred, mode.draw()), intent))
                return Optional.of(mode);
            new Result(null, Problem.LOCKED).accept(p);
            return Optional.empty();
        }
        var problem = equipment(p, cards);
        if (problem == Problem.NONE) {
            var modes = fixed.map(List::of).orElseGet(() -> assists(p).choices());
            for (var mode : modes) {
                var cast = deck.cast(deferred, mode.draw());
                problem = allowed(p, cast, intent) ? check(p, cards, cast, deferred, mode, grand) : Problem.LOCKED;
                if (problem != Problem.NONE) continue;
                if (cards.arm(p)) return Optional.of(mode);
                problem = Problem.INVALID;
                break;
            }
        }
        new Result(null, problem).accept(p);
        return Optional.empty();
    }

    private static boolean allowed(ServerPlayer player, Deck.Cast cast, DeckRuntime.Intent intent) {
        return intent == DeckRuntime.Intent.NORMAL || cast.shot()
                .filter(shot -> Overcast.admits(ExileSkills.level(player, Skill.CHANNELING), shot)).isPresent();
    }

    private static Problem check(ServerPlayer p, CastCards cards, Deck.Cast cast,
                                 int deferred, Assists mode, boolean grand) {
        long total=0;
        var charges=new IdentityHashMap<Card.Payload,Integer>();
        var current=cast;
        for (int i=0;i<=cards.size();i++) {
            if (current.shot().isPresent()) {
                var shot=current.shot().get();
                var need=WandLoad.measure(shot,cards::demand);
                if (mode.reprise() && current.recharge()) need=need.reprise();
                var problem = result(cards, cards.size(), need, Problem.NONE).problem();
                if (problem != Problem.NONE) return problem;
                total+=need.resonance();
                // Echo, Divide and Repeat reuse a charge by identity only within this one draw.
                Set<Card.Payload> drawn=Collections.newSetFromMap(new IdentityHashMap<>());
                for (var payload:shot.payloads()) {
                    var item=cards.stack(payload);
                    if (!drawn.add(payload) || !cards.source(payload).found(p,item)) continue;
                    int left=item.getOrDefault(DeckItems.CHARGES.get(),Casting.foundCharges(payload.circle())).left();
                    if (charges.merge(payload,1,Integer::sum)>left) return Problem.CHARGES;
                }
            }
            if (!grand || current.recharge()) {
                if (!p.isCreative() && total>Spellcraft.body().mana(p)) return Problem.RESONANCE;
                return Problem.NONE;
            }
            current=current.after().cast(deferred,mode.draw());
        }
        return Problem.INVALID;
    }
}
