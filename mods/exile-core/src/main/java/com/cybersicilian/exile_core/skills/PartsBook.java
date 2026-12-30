package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Record discoveries on the active character, including parts found before learning to read the catalogue. */
public final class PartsBook {
    private static final String CATALOGUE="partsCatalogue", SORT="scrapMetal";
    private PartsBook() {}

    static String id(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }

    private static void learn(ServerPlayer p,ItemStack part,String fits) {
        if (part.isEmpty()) return;
        var d=state(p);
        if (!d.contains(CATALOGUE)) d.put(CATALOGUE,new net.minecraft.nbt.CompoundTag());
        d.getCompound(CATALOGUE).putBoolean(id(part)+"|"+fits,true);
    }

    static List<LedgerNotes.Note> notes(ServerPlayer p) {
        if (!has(p,OddJobsWaveNinePerks.PARTS_CATALOGUE)) return List.of();
        var keys=state(p).getCompound(CATALOGUE).getAllKeys();
        var lines=new ArrayList<LedgerNotes.Note>();
        for (var pair:new TreeSet<>(keys)) {
            int split=pair.indexOf('|');
            if (split<1) continue;
            var part=FieldLab.item(pair.substring(0,split));
            var product=FieldLab.item(pair.substring(split+1));
            if (part.isEmpty() || product.isEmpty()) continue;
            lines.add(new LedgerNotes.Note("exile_core.salvage.fit",LedgerNotes.UNDATED,
                    List.of(part.getHoverName(),product.getHoverName())));
        }
        return lines;
    }

    static void receive(ServerPlayer p,ItemStack part,String fits) {
        if (part.isEmpty()) return;
        learn(p,part,fits);
        var metal=MakeupData.of(part).elements().stream().sorted().findFirst().orElse(id(part));
        deliver(p,part,metal);
    }

    /** Called once after a successful bench teardown, never by the recipe preview. */
    public static boolean bench(ServerPlayer player,ItemStack original,List<ItemStack> parts,
                                java.util.function.Function<ItemStack,String> material) {
        boolean sort=has(player,OddJobsWaveNinePerks.SORT_THE_SCRAP);
        for (var part:parts) {
            learn(player,part,id(original));
            if (sort && !part.isEmpty()) deliver(player,part.copy(),material.apply(part));
        }
        return sort;
    }

    /** Group only salvage in the pack. Leave the hotbar, equipment and unrelated slots alone. */
    private static void deliver(ServerPlayer p,ItemStack part,String metal) {
        TradePerks.reclaimed(part);
        mark(part,SORT,metal);
        if (!has(p,OddJobsWaveNinePerks.SORT_THE_SCRAP)) { give(p,part); return; }
        var inv=p.getInventory();
        var slots=new ArrayList<Integer>();
        var items=new ArrayList<ItemStack>();
        for (int i=9;i<36;i++) {
            var held=inv.getItem(i);
            if (held.isEmpty()) slots.add(i);
            else if (marked(held,SORT)) {
                slots.add(i);
                if (ItemStack.isSameItemSameComponents(part,held)) {
                    int take=Math.min(part.getCount(),Math.max(0,held.getMaxStackSize()-held.getCount()));
                    held.grow(take);
                    part.shrink(take);
                }
                items.add(held);
            }
        }
        if (!part.isEmpty() && items.size()<slots.size()) items.add(part);
        else if (!part.isEmpty()) give(p,part);
        items.sort(Comparator.comparing((ItemStack s)->read(s,SORT)).thenComparing(PartsBook::id));
        for (int i=0;i<slots.size();i++) inv.setItem(slots.get(i),i<items.size()?items.get(i):ItemStack.EMPTY);
        inv.setChanged();
    }
}
