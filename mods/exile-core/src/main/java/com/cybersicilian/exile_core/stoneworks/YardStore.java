package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** The yard predates FormedStock. Keep its original plural tables key and its exact stacks,
 * including components. Only a queued bed accepts reserves. Removing the desk never loses them. */
record YardStore(FormedStock stock) {
    static final String TAG = "yard";
    static final int BED = 256;
    static final int TABLE_SLOTS = 9;

    YardStore() { this(FormedStock.empty(TABLE_SLOTS)); }

    static YardStore read(CompoundTag data, HolderLookup.Provider registries) {
        var original = data.getCompound(TAG);
        var copy = new CompoundTag();
        var body = new CompoundTag();
        for (String key : List.of("kind","count","reserves")) if (original.contains(key)) body.put(key,original.get(key));
        body.put("table",original.getList("tables", Tag.TAG_COMPOUND));
        copy.put(TAG,body);
        return new YardStore(FormedStock.read(copy,TAG,TABLE_SLOTS,registries)
                .mixed(OrderBook.enabled(data)));
    }

    void write(CompoundTag data, HolderLookup.Provider registries) {
        stock.write(data,TAG,registries);
        var body=data.getCompound(TAG);
        body.put("tables",body.getList("table", Tag.TAG_COMPOUND));
        body.remove("table");
    }

    ItemStack kind() { return stock.kind(); }
    int count() { return stock.count(); }
    int total() { return stock.total(); }
    List<ItemStack> tables() { return stock.table(); }
    int dressed() { return stock.made(); }
    boolean bedTakes(ItemStack stack) { return stock.bedTakes(stack); }
    int load(ItemStack stack, int cap) { return stock.load(stack,cap); }
    void use(int n) { stock.use(n); }
    List<ItemStack> clearBed() { return stock.clearBed(); }
    List<ItemStack> lift(int index) { return stock.lift(index); }

    int room(ItemStack product) {
        int free = (TABLE_SLOTS - tables().size()) * product.getMaxStackSize();
        for (var s : tables()) if (ItemStack.isSameItemSameComponents(s, product))
            free += s.getMaxStackSize() - s.getCount();
        return free;
    }

    void lay(ItemStack product, int n) {
        if (stock.lay(product.copyWithCount(n))!=0) throw new IllegalStateException("Stone left the work table");
    }
}
