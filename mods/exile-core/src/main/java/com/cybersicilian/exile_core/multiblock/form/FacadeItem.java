package com.cybersicilian.exile_core.multiblock.form;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The same paid part in a rack or in the world. No separate item conversion or saved grade. */
public sealed interface FacadeItem permits FacadeItem.Part, FacadeItem.Operator, FrameTool {
    Role role();
    PanelGrade grade();
    default boolean wooden() { return false; }
    Component getDescription();

    default String model() {
        return "exile_core:formed/facades/"+(wooden()?"wooden_"+role().id:grade().item(role()));
    }

    final class Part extends Item implements FacadeItem {
        private final Role role;
        private final PanelGrade grade;
        private final boolean wooden;
        private Part(Role role, PanelGrade grade, boolean wooden) {
            super(new Item.Properties().stacksTo(16));
            this.role=role;
            this.wooden=wooden;
            this.grade=grade;
        }
        @Override public Role role() { return role; }
        @Override public boolean wooden() { return wooden; }
        @Override public PanelGrade grade() { return grade; }
    }

    final class Operator extends BlockItem implements FacadeItem {
        private final PanelGrade grade;
        private Operator(PanelGrade grade) {
            super(FormRegistry.info(grade).get(),new Item.Properties().stacksTo(16));
            this.grade=grade;
        }
        @Override public Role role() { return Role.PANEL; }
        @Override public PanelGrade grade() { return grade; }
        @Override public String getDescriptionId() { return "item.exile_core."+grade.item(Role.PANEL); }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tip, TooltipFlag flag) {
            super.appendHoverText(stack,context,tip,flag);
            tip.add(Component.translatable("tooltip.exile_core.operator_panel."+grade.id()).withStyle(ChatFormatting.GOLD));
            tip.add(Component.translatable("tooltip.exile_core.operator_panel.request").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("tooltip.exile_core.operator_panel.mount").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("tooltip.exile_core.operator_panel.link").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("tooltip.exile_core.operator_panel.adjust").withStyle(ChatFormatting.GRAY));
        }

        @Override public InteractionResult useOn(UseOnContext ctx) {
            // Shift-use and a failed fitting must never fall through into a loose placement.
            var state = ctx.getLevel().getBlockState(ctx.getClickedPos());
            if (state.getBlock() instanceof FrameSocket || FormedParts.isFormed(state))
                return InteractionResult.PASS;
            return super.useOn(ctx);
        }
    }

    final class Parts {
        private Parts() {}
        private static final List<Supplier<? extends Item>> TYPES=new ArrayList<>();
    }

    /** Preserve fitted legacy circuits until a player deliberately recovers or refits them. */
    static ItemStack recovered(ItemStack old) {
        return old.getItem() instanceof FacadeItem item && item.role().legacy()
                ? stack(Role.PANEL, item.grade()) : old;
    }

    static ItemStack stack(Role role, PanelGrade grade) {
        if (role==Role.FRAME) return ItemStack.EMPTY;
        for (var type:Parts.TYPES) {
            var item=type.get();
            if (item instanceof FacadeItem p && !p.wooden() && p.role()==role && p.grade()==grade) return new ItemStack(item);
        }
        throw new IllegalArgumentException("No such interface "+role+" "+grade);
    }

    static void register(DeferredRegister.Items items,IEventBus bus) {
        FrameTool.register(items,bus);
        for (var role:Role.values()) if (role!=Role.FRAME && role!=Role.UPGRADE) {
            for (var grade:PanelGrade.values())
                Parts.TYPES.add(items.register(grade.item(role),
                        () -> role==Role.PANEL ? new Operator(grade) : new Part(role,grade,false)));
        }
        for (var role:List.of(Role.INPUT,Role.OUTPUT,Role.PANEL))
            Parts.TYPES.add(items.register("wooden_"+role.id,()->new Part(role,PanelGrade.PRIMITIVE,true)));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS) Parts.TYPES.forEach(type->{
                if (!((FacadeItem)type.get()).role().legacy()) e.accept(type.get());
            });
        });
    }
}
