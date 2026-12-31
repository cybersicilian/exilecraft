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
    public final Role role;
    final PanelGrade grade;

    private FacadeItem(Role role, PanelGrade grade) {
        super(new Item.Properties().stacksTo(16));
        this.role=role;
        this.grade=grade;
    }

    public String model() {
        return "exile_core:formed/facades/"+grade.item(role);
    }

    static ItemStack stack(Role role, PanelGrade grade) {
        if (role==Role.FRAME) return ItemStack.EMPTY;
        for (var type:TYPES) {
            var item=type.get();
            if (item.role==role && item.grade==grade) return new ItemStack(item);
        }
        throw new IllegalArgumentException("No such interface "+role+" "+grade);
    }

    static void register(DeferredRegister.Items items,IEventBus bus) {
        for (var role:Role.values()) if (role!=Role.FRAME) {
            for (var grade:PanelGrade.values())
                TYPES.add(items.register(grade.item(role),()->new FacadeItem(role,grade)));
        }
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS) TYPES.forEach(type->e.accept(type.get()));
        });
    }
}
