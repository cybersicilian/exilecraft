package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.multiblock.form.StockLine;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** One lookup per distinct stone and finish per pass. No recipe or tag survives a reload. */
final class YardCuts {
    private final Level level;
    private record Row(ItemStack input,ItemStack[] products) {}
    private final List<Row> rows = new ArrayList<>();

    YardCuts(Level level) { this.level=level; }

    private ItemStack[] choices(ItemStack input) {
        for (var row:rows) if (ItemStack.isSameItemSameComponents(row.input(),input)) return row.products();
        var options=StoneDressing.Form.values();
        var products=new ItemStack[options.length];
        for (int i=0;i<options.length;i++) products[i]=StoneDressing.product(level,StoneYard.ID,input,options[i]);
        rows.add(new Row(input.copyWithCount(1),products));
        return products;
    }

    boolean accepts(ItemStack input) {
        if (input.isEmpty()) return false;
        for (var p:choices(input)) if (!p.isEmpty()) return true;
        return false;
    }

    StockLine.Cost quote(ItemStack input,int plan,int n) {
        var options=choices(input);
        if (plan<0 || plan>=options.length || options[plan].isEmpty() || n<=0 || n>StoneYard.BATCH) return null;
        return new StockLine.Cost(n,List.of(options[plan].copyWithCount(n)),0,0);
    }
}
