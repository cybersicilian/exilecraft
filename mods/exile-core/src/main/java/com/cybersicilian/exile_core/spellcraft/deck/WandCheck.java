package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile.rules.spellcraft.WandLoad.*;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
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
    private static int draw(Player p) { return perk(p,"channeling.spell_fusion")?2:1; }
    private static boolean within(ServerPlayer p,int circle) {
        if (Sentries.is(p)) return Sentries.within(circle);
        return p.isCreative() || CircleGate.reach(p,circle,Skill.CHANNELING)!=Circles.Reach.BEYOND;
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
        var need=WandLoad.cycle(deck,deferred,draw(player),perk(player,DeckRuntime.REPRISE),
                p -> p==extra?load:cards.demand(p));
        var answer=result(cards,slots,need,problem);
        if (answer.fits() && player instanceof ServerPlayer sp && !within(sp,need.power()))
            return new Result(answer.report,Problem.LOCKED);
        return answer;
    }

    /** Do all checks on the server before touching state, cooldown, mana, scroll charges or the first payload. */
    static boolean admit(ServerPlayer p,CastCards cards,Deck.Cast cast,boolean grand) {
        if (!cards.modern()) return true;
        var bad=equipment(p,cards);
        if (bad!=Problem.NONE) return new Result(null,bad).accept(p);
        long total=0;
        boolean reprise=perk(p,DeckRuntime.REPRISE);
        var charges=new IdentityHashMap<Card.Payload,Integer>();
        var current=cast;
        int deferred=CastHandling.deferred(cards.vessel(),cards.vessel().getOrDefault(DeckItems.STATE.get(),DeckItems.State.TOP));
        for (int i=0;i<=cards.size();i++) {
            if (current.shot().isPresent()) {
                var shot=current.shot().get();
                var need=WandLoad.measure(shot,cards::demand);
                if (reprise && current.recharge()) need=need.reprise();
                if (!result(cards,cards.size(),need,Problem.NONE).accept(p)) return false;
                if (!within(p,need.power())) return new Result(null,Problem.LOCKED).accept(p);
                total+=need.resonance();
                // Echo, Divide and Repeat reuse a charge by identity only within this one draw.
                Set<Card.Payload> drawn=Collections.newSetFromMap(new IdentityHashMap<>());
                for (var payload:shot.payloads()) {
                    var item=cards.stack(payload);
                    if (!drawn.add(payload) || !cards.source(payload).found(p,item)) continue;
                    int left=item.getOrDefault(DeckItems.CHARGES.get(),Casting.foundCharges(payload.circle())).left();
                    if (charges.merge(payload,1,Integer::sum)>left) return new Result(null,Problem.CHARGES).accept(p);
                }
            }
            if (!grand || current.recharge()) {
                if (!p.isCreative() && total>Spellcraft.body().mana(p)) return new Result(null,Problem.RESONANCE).accept(p);
                return cards.arm(p) || new Result(null,Problem.INVALID).accept(p);
            }
            current=current.after().cast(deferred,draw(p));
        }
        return new Result(null,Problem.INVALID).accept(p);
    }
}
