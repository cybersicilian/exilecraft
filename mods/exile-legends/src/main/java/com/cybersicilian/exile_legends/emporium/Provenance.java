package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.delve.DelveGoods;
import com.cybersicilian.exile_legends.heirloom.HeirloomInit;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** Rhev retains the stock. Use gallery impressions so no existing unique relic changes hands. */
final class Provenance {
    private Provenance() {}
    record Lot(String form, String name, String history, int estimate, List<String> art) {
        String label(boolean placed) { return placed ? name + " · " + estimate + " garnets" : form + " · 40 garnets"; }
        ItemStack display(boolean placed) {
            var stack = new ItemStack(HeirloomInit.HEIRLOOM.get());
            ListTag parts = new ListTag();
            art.forEach(part -> parts.add(StringTag.valueOf(part)));
            CustomData.update(DataComponents.CUSTOM_DATA,stack,tag -> tag.put(DelveGoods.ART,parts));
            stack.set(DataComponents.CUSTOM_NAME,Component.literal(label(placed)));
            if (placed) stack.set(DataComponents.LORE,new ItemLore(List.of(Component.literal(history))));
            return stack;
        }
    }
    static final List<Lot> LOTS = List.of(
        new Lot("Sword","Oda’s Early Riser","Dunwall, 12. Oda woke to a challenge and cut the challenger’s belt before her feet touched the floor.",8600,
                List.of("blade/head/cobalt","blade/handle/dragon_bone","blade/binding/leather","blade/gem/ruby")),
        new Lot("Crown","The Winter Crown","Winter Palace, 61. The king slept through his accession. Every bead made that year bears his closed eyes.",12700,
                List.of("crown/setting/gold","crown/gem/starglass","crown/engraving/house_mark_1")),
        new Lot("Ring","Pell’s Last Garnet","The ford, 104. A bolt struck the ring in Pell’s pocket. His regiment still marches with one hand in its coat.",4300,
                List.of("ring/setting/electrum","ring/gem/ruby","ring/engraving/battle_0")));
    static String catalogue(boolean placed) {
        return String.join("\n",LOTS.stream().map(lot -> lot.label(placed) + (placed ? "\n" + lot.history : "")).toList());
    }
}
