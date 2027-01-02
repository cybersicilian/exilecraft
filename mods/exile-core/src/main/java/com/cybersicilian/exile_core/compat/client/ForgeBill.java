package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.spellcraft.Weave;
import com.cybersicilian.exile.rules.spellcraft.Weave.Supply;
import com.cybersicilian.exile_core.compat.ars.ForgeStock;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A transaction preview. The same tagged choices and assignment as the server, without taking anything. */
record ForgeBill(List<ItemStack> stacks, String hint, boolean ready, List<ResourceLocation> shown) {
    static ItemStack example(Supply supply) {
        return ForgeStock.choices(supply).stream().findFirst().orElseGet(Items.BARRIER::getDefaultInstance);
    }

    static ForgeBill read(Player player, Weave draft, String original) {
        var due = ForgeStock.due(player, draft, original);
        if (due.isEmpty()) return new ForgeBill(List.of(), "No new materials.", true, List.of());
        var plan = ForgeStock.plan(player, due, NearbyPanel.supplies());
        var stacks = new ArrayList<ItemStack>();
        var lines = new ArrayList<String>();
        for (var supply : Supply.values()) {
            int count = Collections.frequency(due, supply);
            if (count == 0) continue;
            var choices = ForgeStock.choices(supply);
            var names = choices.stream().map(s -> s.getHoverName().getString()).collect(Collectors.joining(" or "));
            lines.add(count + " × " + (names.isEmpty() ? "Unavailable" : names));
            if (plan == null) stacks.add(example(supply).copyWithCount(count));
        }
        String summary = "Use plain supplies from your inventory or nearby storage.";
        if (plan != null) {
            for (var pick : plan) {
                var part = pick.item();
                var same = stacks.stream().filter(s -> s.is(part.getItem())).findFirst();
                if (same.isPresent()) same.get().grow(1);
                else stacks.add(part.copyWithCount(1));
            }
            summary = "Bind spends " + stacks.stream()
                    .map(s -> s.getCount() + " × " + s.getHoverName().getString()).collect(Collectors.joining(", ")) + ".";
        }
        if (due.contains(Supply.THREAD))
            lines.add("Spout 13 mB of Liquid Resonance onto Magebloom Fiber, infuse string in a Mana Pool or press canvas with 8 Arcane Essence.");
        return new ForgeBill(List.copyOf(stacks), summary + "\n" + String.join("\n", lines), plan != null,
                plan == null ? List.of() : plan.stream().map(ForgeStock.Pick::id).toList());
    }

    void draw(GuiGraphics g, Font font, int left, int top, int width) {
        String text = stacks.isEmpty() ? "No New Stock" : ready ? "Bind" : "Need";
        int room = width - font.width(text) - 3;
        int stride = Math.clamp(room / Math.max(1, stacks.size()), 18, 21);
        int x = left + width - stacks.size() * stride;
        if (x >= left + font.width(text))
            g.drawString(font, text, left, top + 4, ready ? Gilt.TEAL : Gilt.RUST, false);
        for (ItemStack stack : stacks) {
            g.renderItem(stack, x, top);
            g.renderItemDecorations(font, stack, x, top);
            x += stride;
        }
    }
}
