package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile.rules.spellcraft.WandLoad.Demand;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A view of one selected, paid book page. No second book, loose card, or copy of the player's unlocks is created. */
record BoundSpell(FlightProgram program,Spell source,Map<Integer,Spell> seals,int appraisal) {
    static Optional<BoundSpell> read(ItemStack book) {
        if (book.has(DataComponents.CONTAINER)) return Optional.empty();
        var caster=FlightPages.open(book).orElse(null);
        if (caster==null) return Optional.empty();
        return FlightPages.read(book,caster.getCurrentSlot())
                .flatMap(program -> inspect(program,Spellforge.data(book).getInt("price")));
    }
    static Optional<BoundSpell> inspect(FlightProgram program,int price) {
        var spell=FlightPages.spell(program.page()).orElse(null);
        if (spell==null || !FlightPages.compatible(program,spell)) return Optional.empty();
        Map<Integer,Spell> seals=new TreeMap<>();
        for (var entry:program.seals().entrySet()) {
            var seal=FlightPages.spell(entry.getValue()).orElse(null);
            if (seal==null || !Spellforge.fits(seal,false)) return Optional.empty();
            seals.put(entry.getKey(),seal);
        }
        return Optional.of(new BoundSpell(program,spell,Map.copyOf(seals),price));
    }
    boolean learned(ServerPlayer player,ItemStack book) {
        if (!known(player,book,source)) return false;
        for (Spell seal:seals.values()) if (!known(player,book,seal)) return false;
        return true;
    }
    private static boolean known(ServerPlayer p,ItemStack book,Spell spell) {
        return Spellforge.learned(p,book,spell) && (p.isCreative()
                || ArsSpellcraft.schools(spell).stream().allMatch(s -> s.openAct()<=Acts.of(p)));
    }
    Demand demand(float burn) {
        var flight=program.flight();
        int nativeCost=source.getCost();
        int cost=Spellforge.carrier(source,flight).cost(burn);
        var first=WandLoad.flight(ArsCards.card(source),flight,FlightPages.traits(source).split(),cost);
        if (seals.isEmpty()) return first;
        var weave=Weave.decode(program.weave()).orElseThrow();
        return WandLoad.woven(first,weave,index -> {
            var spell=seals.get(weave.strands().get(index).seal());
            int fee=weave.fee(index,appraisal,nativeCost,spell.getCost(),
                    Math.max(ArsCards.circle(source),ArsCards.circle(spell)));
            return WandLoad.nativeCard(ArsCards.card(spell),Math.clamp((long)spell.getCost()+fee,0,Integer.MAX_VALUE));
        });
    }
    /** Never accept another book in inventory, or a mismatched spell supplied by another caster. */
    static ItemStack tool(ServerPlayer player,SpellContext context) {
        ItemStack tool=context.getCasterTool();
        if (tool==null || tool.isEmpty()) return ItemStack.EMPTY;
        if (ArsLens.launching(player, context)) return tool;
        var active=DeckRuntime.active(player);
        if (active==null) return ItemStack.isSameItemSameComponents(player.getMainHandItem(),tool)
                ? player.getMainHandItem():ItemStack.EMPTY;
        if (!active.seated(player,tool)) return ItemStack.EMPTY;
        return active.item();
    }
    static boolean matches(ServerPlayer player,Spell written,SpellContext context) {
        int extra=DeckRuntime.active(player)==null?0:DeckRuntime.empowered();
        return ArsCards.empowered(written,extra).unsafeList().equals(context.getSpell().unsafeList());
    }
}
