package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** The paid, recoverable part. A module's rating never comes from the frame supporting it. */
public final class FacadeItem extends Item {
    private static final List<Supplier<FacadeItem>> TYPES=new ArrayList<>();
    private static final String[] RATINGS={"brass","bronze","cobalt"};
    public final Role role;
    public final int units;

    private FacadeItem(Role role, int units) {
        super(new Item.Properties().stacksTo(16));
        this.role=role;
        this.units=units;
    }

    public String model() {
        return "exile_core:formed/facades/"+(role.rated()?RATINGS[units-1]+"_":"")+role.id;
    }

    static ItemStack stack(Role role, int units) {
        if (role==Role.FRAME) return ItemStack.EMPTY;
        for (var type:TYPES) {
            var item=type.get();
            if (item.role==role && item.units==units) return new ItemStack(item);
        }
        throw new IllegalArgumentException("No such interface "+role+" "+units);
    }

    static void register(DeferredRegister.Items items,IEventBus bus) {
        for (var role:Role.values()) if (role!=Role.FRAME) {
            for (int i=1;i<=(role.rated()?3:1);i++) {
                int units=i;
                String prefix=role.rated()?RATINGS[i-1]+"_":"";
                TYPES.add(items.register(prefix+role.id,()->new FacadeItem(role,units)));
            }
        }
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS) TYPES.forEach(type->e.accept(type.get()));
        });
    }
}
