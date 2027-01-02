package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.form.MachineFrame;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Single-click construction change. The icon shows the minimum, not the chosen stock or panel grade. */
record FrameChange(ItemStack icon, int count) {
    static FrameChange of(FrameGuide f) {
        if (f == null) return null;
        var symbols = new HashSet<Character>();
        ItemStack icon = ItemStack.EMPTY;
        for (var e : f.palette().entrySet()) {
            var options = e.getValue().options();
            if (options.isEmpty() || options.getFirst().kind() != BlockMatcher.Kind.EXACT) continue;
            var id = ResourceLocation.tryParse(options.getFirst().value());
            if (id == null || !(BuiltInRegistries.BLOCK.get(id) instanceof MachineFrame frame)) continue;
            icon = new ItemStack(frame);
            symbols.add(e.getKey());
        }
        int count = 0;
        for (var layer : f.layers()) for (String row : layer) for (int i = 0; i < row.length(); i++)
            if (symbols.contains(row.charAt(i))) count++;
        return count == 0 ? null : new FrameChange(icon, count);
    }

    void button(LedgerCtx c, int x, int y, boolean selected, Runnable click) {
        boolean hover = c.mouseX() >= x && c.mouseX() < x + 24 && c.mouseY() >= y && c.mouseY() < y + 15;
        c.g().fill(x,y,x+24,y+15,selected ? BRASS_DARK : hover ? PAPER_EDGE : PAPER_SHADE);
        LedgerInk.outline(c.g(),x,y,24,15,BRASS_DARK);
        FrameDiagram.icon(c.g(),icon,x+2,y+1,13);
        c.text(Component.literal(selected ? "✓" : "+"),x+15,y+3,selected ? PAPER : INK);
        var toggle = selected
                ? Component.translatableWithFallback("exile_core.ledger.frames.original", "Use Original Parts")
                : Component.translatableWithFallback("exile_core.ledger.frames.modular", "Use Machine Frames");
        var amount = Component.translatableWithFallback("exile_core.ledger.frames.minimum",
                "%s × %s or stronger", count, icon.getHoverName());
        var hint = Component.translatableWithFallback("exile_core.ledger.frames.mix",
                "Mix grades. Fit hatches and controls separately.");
        c.hot().add(x,y,24,15,click,List.of(toggle, amount, hint));
    }
}
